package com.iran.memory;

import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.common.DomainRuleException;
import com.iran.common.ForbiddenException;
import com.iran.common.NotFoundException;
import com.iran.family.FamilyGraphService;
import com.iran.kinship.FamilyGraph;
import com.iran.jobs.MediaDeleteJob;
import com.iran.jobs.Outbox;
import com.iran.media.CloudinaryService;
import com.iran.media.CloudinaryService.MediaRef;
import com.iran.media.CloudinaryService.UploadSignature;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.Role;
import com.iran.memory.MemoryDtos.*;
import com.iran.person.Person;
import com.iran.person.PersonRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MemoryService {

    private static final int DEFAULT_PAGE = 20;
    private static final int MAX_PAGE = 50;

    /** create() returns whether a new memory was made (201) or a retry was recognised (200). */
    public record Created(MemoryResponse memory, boolean isNew) {}

    private final MemoryRepository memories;
    private final MemoryMediaRepository media;
    private final MemorySearch search;
    private final IdempotencyKeyRepository idempotencyKeys;
    private final PersonRepository persons;
    private final UserRepository users;
    private final FamilyGraphService graphService;
    private final CloudinaryService cloudinary;
    private final FamilyAccess access;
    private final Outbox outbox;

    public MemoryService(MemoryRepository memories, MemoryMediaRepository media, MemorySearch search,
                         IdempotencyKeyRepository idempotencyKeys, PersonRepository persons, UserRepository users,
                         FamilyGraphService graphService, CloudinaryService cloudinary, FamilyAccess access,
                         Outbox outbox) {
        this.outbox = outbox;
        this.memories = memories;
        this.media = media;
        this.search = search;
        this.idempotencyKeys = idempotencyKeys;
        this.persons = persons;
        this.users = users;
        this.graphService = graphService;
        this.cloudinary = cloudinary;
        this.access = access;
    }

    // ---------- uploads ----------

    public UploadSignature uploadSignature(UUID familyId) {
        access.require(familyId, Role.CONTRIBUTOR);
        return cloudinary.signUpload(familyId);
    }

    // ---------- create / update / delete ----------

    /**
     * Idempotency: phones lose signal mid-request all the time. The app sends a random
     * Idempotency-Key header (one per "Save" tap) and may safely retry with the same key.
     * The first request creates the memory and records (user, key) → memory id; a retry finds
     * that record and returns the same memory instead of a duplicate. Two retries at the very
     * same moment hit the UNIQUE(user_id, idem_key) constraint, and the loser gets 409.
     */
    @Transactional
    public Created create(UUID familyId, MemoryRequest req, String idempotencyKey) {
        FamilyMember me = access.require(familyId, Role.CONTRIBUTOR);

        if (idempotencyKey != null) {
            if (idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
                throw new DomainRuleException("Idempotency-Key must be 1 to 100 characters");
            }
            Optional<IdempotencyKey> seen = idempotencyKeys.findByUserIdAndIdemKey(me.getUserId(), idempotencyKey);
            if (seen.isPresent()) {
                Optional<Memory> earlier = memories.findByIdAndFamilyId(seen.get().getResourceId(), familyId);
                if (earlier.isPresent()) return new Created(toResponses(List.of(earlier.get()), me).get(0), false);
                idempotencyKeys.delete(seen.get());   // the earlier memory was deleted: treat as new
                idempotencyKeys.flush();
            }
        }

        Memory memory = new Memory();
        memory.setFamilyId(familyId);
        memory.setCreatedBy(me.getUserId());
        apply(memory, familyId, req);
        memories.save(memory);
        saveMedia(memory.getId(), familyId, req.media());

        if (idempotencyKey != null) {
            idempotencyKeys.save(new IdempotencyKey(me.getUserId(), idempotencyKey, memory.getId()));
        }
        return new Created(toResponses(List.of(memory), me).get(0), true);
    }

    @Transactional
    public MemoryResponse update(UUID familyId, UUID memoryId, MemoryRequest req) {
        FamilyMember me = access.require(familyId, Role.CONTRIBUTOR);
        Memory memory = find(familyId, memoryId);
        requireEdit(me, memory);
        if (req.version() != null && req.version() != memory.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(Memory.class, memoryId);
        }
        apply(memory, familyId, req);
        List<MemoryMedia> before = media.findByMemoryIdInOrderByPositionAsc(List.of(memoryId));
        media.deleteByMemoryId(memoryId);
        media.flush();
        saveMedia(memoryId, familyId, req.media());
        // Files taken out of the memory are deleted from Cloudinary in the background.
        Set<String> kept = media.findByMemoryIdInOrderByPositionAsc(List.of(memoryId)).stream()
                .map(MemoryMedia::getPublicId).collect(Collectors.toSet());
        MediaDeleteJob.enqueue(outbox, before.stream().filter(m -> !kept.contains(m.getPublicId()))
                .map(m -> new MediaRef(m.getPublicId(), MediaDeleteJob.resourceType(m.getKind().name()))).toList());
        return toResponses(List.of(memory), me).get(0);
    }

    /**
     * Deletes the memory; tags and media rows go with it (ON DELETE CASCADE). The files are
     * deleted from Cloudinary by a background job queued in this same transaction: the user
     * doesn't wait for a slow network call, and the files go only if the delete commits.
     */
    @Transactional
    public void delete(UUID familyId, UUID memoryId) {
        FamilyMember me = access.require(familyId, Role.CONTRIBUTOR);
        Memory memory = find(familyId, memoryId);
        requireEdit(me, memory);
        MediaDeleteJob.enqueue(outbox, media.findByMemoryIdInOrderByPositionAsc(List.of(memoryId)).stream()
                .map(m -> new MediaRef(m.getPublicId(), MediaDeleteJob.resourceType(m.getKind().name()))).toList());
        memories.delete(memory);
    }

    // ---------- read ----------

    @Transactional(readOnly = true)
    public MemoryResponse get(UUID familyId, UUID memoryId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        return toResponses(List.of(find(familyId, memoryId)), me).get(0);
    }

    /** Ask for one more row than needed: if it exists, there is a next page. */
    @Transactional(readOnly = true)
    public MemoryPage list(UUID familyId, MemorySearch.Filter filter, String cursor, Integer size) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        int pageSize = size == null ? DEFAULT_PAGE : Math.max(1, Math.min(MAX_PAGE, size));

        MemoryCursor.Position after = null;
        if (cursor != null && !cursor.isBlank()) {
            try {
                after = MemoryCursor.decode(cursor);
            } catch (IllegalArgumentException e) {
                throw new DomainRuleException("Invalid cursor");
            }
        }

        List<Memory> rows = search.find(familyId, filter, after, pageSize + 1);
        boolean hasMore = rows.size() > pageSize;
        List<Memory> page = hasMore ? rows.subList(0, pageSize) : rows;

        String next = null;
        if (hasMore) {
            Memory last = page.get(page.size() - 1);
            next = MemoryCursor.encode(last.getCreatedAt().toInstant(), last.getId());
        }
        return new MemoryPage(toResponses(page, me), next);
    }

    /** One card per generation on the tree, with how many people and generation memories it has. */
    @Transactional(readOnly = true)
    public List<GenerationAlbum> generationAlbums(UUID familyId) {
        access.require(familyId, Role.VIEWER);
        Map<UUID, Integer> generations = graphService.loadGraph(familyId).generations();
        Map<Integer, Long> people = generations.values().stream()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        Map<Integer, Long> counts = new HashMap<>();
        for (Object[] row : memories.countByGeneration(familyId)) {
            counts.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
        }
        return people.keySet().stream().sorted()
                .map(g -> new GenerationAlbum(g, people.get(g), counts.getOrDefault(g, 0L)))
                .toList();
    }

    // ---------- helpers ----------

    private void apply(Memory memory, UUID familyId, MemoryRequest req) {
        Set<UUID> tagged = req.personIds() == null ? Set.of() : new LinkedHashSet<>(req.personIds());

        if (!tagged.isEmpty()) {
            List<Person> found = persons.findAllById(tagged);
            boolean allInFamily = found.size() == tagged.size()
                    && found.stream().allMatch(p -> p.getFamilyId().equals(familyId));
            if (!allInFamily) throw new NotFoundException("Some tagged people are not in this family");
        }

        int maxGeneration = 0;
        if (req.scope() == MemoryScope.GENERATION) {
            FamilyGraph graph = graphService.loadGraph(familyId);
            maxGeneration = graph.generations().values().stream().max(Integer::compare).orElse(0);
        }
        String problem = MemoryRules.validate(req.scope(), req.generation(), tagged.size(), maxGeneration);
        if (problem != null) throw new DomainRuleException(problem);

        memory.setScope(req.scope());
        memory.setGeneration(req.scope() == MemoryScope.GENERATION ? req.generation() : null);
        memory.setTitle(req.title().trim());
        memory.setStory(blankToNull(req.story()));
        memory.setMemoryDate(req.memoryDate());
        memory.setPlace(blankToNull(req.place()));
        memory.getPersonIds().clear();
        memory.getPersonIds().addAll(tagged);
    }

    private void saveMedia(UUID memoryId, UUID familyId, List<MediaInput> inputs) {
        if (inputs == null || inputs.isEmpty()) return;
        List<MemoryMedia> rows = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            MediaInput in = inputs.get(i);
            if (!cloudinary.belongsToFamily(in.publicId(), familyId)) {
                throw new ForbiddenException("Media " + in.publicId() + " was not uploaded for this family");
            }
            MemoryMedia row = new MemoryMedia();
            row.setMemoryId(memoryId);
            row.setKind(in.kind());
            row.setPublicId(in.publicId());
            row.setUrl(cloudinary.url(in.kind(), in.publicId()));
            row.setThumbnailUrl(cloudinary.thumbnailUrl(in.kind(), in.publicId()));
            row.setPosition(i);
            rows.add(row);
        }
        media.saveAll(rows);
    }

    private Memory find(UUID familyId, UUID memoryId) {
        return memories.findByIdAndFamilyId(memoryId, familyId)
                .orElseThrow(() -> new NotFoundException("Memory " + memoryId + " not found"));
    }

    private void requireEdit(FamilyMember me, Memory memory) {
        if (!MemoryRules.canEdit(me.getRole(), memory.getCreatedBy().equals(me.getUserId()))) {
            throw new ForbiddenException("Only the person who added this memory, or an editor, can change it");
        }
    }

    /** Builds responses for a whole page with a fixed number of queries: media (1), users (1), tags (batched). */
    private List<MemoryResponse> toResponses(List<Memory> page, FamilyMember me) {
        if (page.isEmpty()) return List.of();
        List<UUID> ids = page.stream().map(Memory::getId).toList();

        Map<UUID, List<MediaResponse>> mediaByMemory = media.findByMemoryIdInOrderByPositionAsc(ids).stream()
                .collect(Collectors.groupingBy(MemoryMedia::getMemoryId, LinkedHashMap::new,
                        Collectors.mapping(x -> new MediaResponse(x.getId(), x.getKind(), x.getUrl(), x.getThumbnailUrl()),
                                Collectors.toList())));

        Set<UUID> creatorIds = page.stream().map(Memory::getCreatedBy).collect(Collectors.toSet());
        Map<UUID, String> names = users.findAllById(creatorIds).stream()
                .collect(Collectors.toMap(User::getId, User::getDisplayName));

        return page.stream().map(m -> new MemoryResponse(
                m.getId(), m.getScope(), m.getGeneration(), m.getTitle(), m.getStory(), m.getMemoryDate(),
                m.getPlace(), List.copyOf(m.getPersonIds()), mediaByMemory.getOrDefault(m.getId(), List.of()),
                m.getCreatedBy(), names.get(m.getCreatedBy()),
                MemoryRules.canEdit(me.getRole(), m.getCreatedBy().equals(me.getUserId())),
                m.getCreatedAt(), m.getVersion())).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

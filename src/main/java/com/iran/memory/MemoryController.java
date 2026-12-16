package com.iran.memory;

import com.iran.media.CloudinaryService.UploadSignature;
import com.iran.memory.MemoryDtos.GenerationAlbum;
import com.iran.memory.MemoryDtos.MemoryPage;
import com.iran.memory.MemoryDtos.MemoryRequest;
import com.iran.memory.MemoryDtos.MemoryResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/families/{familyId}")
public class MemoryController {

    private final MemoryService service;

    public MemoryController(MemoryService service) {
        this.service = service;
    }

    /**
     * The feed, newest first. All filters optional and combinable:
     *   ?scope=GENERATION&generation=2   one generation's album
     *   ?personId=...                    memories that tag a person (their profile tab)
     *   ?year=2014                       memories that happened in a year
     *   ?cursor=...&size=20              next page (cursor comes from the previous response)
     */
    @GetMapping("/memories")
    public MemoryPage list(@PathVariable UUID familyId,
                           @RequestParam(required = false) MemoryScope scope,
                           @RequestParam(required = false) Integer generation,
                           @RequestParam(required = false) UUID personId,
                           @RequestParam(required = false) Integer year,
                           @RequestParam(required = false) String cursor,
                           @RequestParam(required = false) Integer size) {
        return service.list(familyId, new MemorySearch.Filter(scope, generation, personId, year), cursor, size);
    }

    @GetMapping("/memories/{memoryId}")
    public MemoryResponse get(@PathVariable UUID familyId, @PathVariable UUID memoryId) {
        return service.get(familyId, memoryId);
    }

    /** 201 when created; 200 when the Idempotency-Key was already used (returns the same memory). */
    @PostMapping("/memories")
    public ResponseEntity<MemoryResponse> create(@PathVariable UUID familyId,
                                                 @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                                 @Valid @RequestBody MemoryRequest request) {
        MemoryService.Created result = service.create(familyId, request, idempotencyKey);
        return ResponseEntity.status(result.isNew() ? HttpStatus.CREATED : HttpStatus.OK).body(result.memory());
    }

    @PutMapping("/memories/{memoryId}")
    public MemoryResponse update(@PathVariable UUID familyId, @PathVariable UUID memoryId,
                                 @Valid @RequestBody MemoryRequest request) {
        return service.update(familyId, memoryId, request);
    }

    /** Change who may see a memory (the writer only). Body: {audience, audienceAnchorId?, viewerPersonIds?} */
    @PutMapping("/memories/{memoryId}/audience")
    public MemoryResponse setAudience(@PathVariable UUID familyId, @PathVariable UUID memoryId,
                                      @Valid @RequestBody MemoryDtos.AudienceRequest request) {
        return service.setAudience(familyId, memoryId, request);
    }

    @DeleteMapping("/memories/{memoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID familyId, @PathVariable UUID memoryId) {
        service.delete(familyId, memoryId);
    }

    /**
     * Step 1 of any upload (memory photos, profile photos, family logo): get a signature,
     * then upload straight to Cloudinary. Both paths do the same thing.
     */
    @PostMapping({"/uploads/signature", "/memories/upload-signature"})
    public UploadSignature uploadSignature(@PathVariable UUID familyId,
                                           @RequestParam(name = "protected", defaultValue = "false") boolean protect) {
        // ?protected=true for memory photos, videos and voice notes; profile photos and logos stay public.
        return service.uploadSignature(familyId, protect);
    }

    /**
     * "Who will see this?" before saving: ?audience=NUCLEAR&anchorPersonId=...
     * (no anchor = your own profile). Lists names and whether each person has an account yet.
     */
    @GetMapping("/memories/audience-preview")
    public MemoryDtos.AudiencePreview audiencePreview(@PathVariable UUID familyId,
                                                      @RequestParam Audience audience,
                                                      @RequestParam(required = false) UUID anchorPersonId) {
        return service.previewAudience(familyId, audience, anchorPersonId);
    }

    /** Album cards for the "Generations" tab. */
    @GetMapping("/generations")
    public List<GenerationAlbum> generations(@PathVariable UUID familyId) {
        return service.generationAlbums(familyId);
    }
}

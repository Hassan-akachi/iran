package com.iran.person;

import com.iran.common.DomainRuleException;
import com.iran.common.NotFoundException;
import com.iran.common.ForbiddenException;
import com.iran.family.FamilyRepository;
import com.iran.jobs.MediaDeleteJob;
import com.iran.jobs.Outbox;
import com.iran.media.CloudinaryService;
import com.iran.media.CloudinaryService.MediaRef;
import com.iran.person.PersonDtos.PersonRequest;
import com.iran.person.PersonDtos.SocialLinkInput;
import com.iran.geo.PlaceRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PersonService {

    private final PersonRepository persons;
    private final FamilyRepository families;
    private final CloudinaryService cloudinary;
    private final Outbox outbox;

    private final PlaceRepository places;

    public PersonService(PersonRepository persons, FamilyRepository families, CloudinaryService cloudinary,
                         PlaceRepository places, Outbox outbox) {
        this.outbox = outbox;
        this.persons = persons;
        this.families = families;
        this.cloudinary = cloudinary;
        this.places = places;
    }

    @Transactional
    public Person create(UUID familyId, PersonRequest req) {
        if (!families.existsById(familyId)) throw new NotFoundException("Family " + familyId + " not found");
        Person p = new Person();
        p.setFamilyId(familyId);
        apply(p, req);
        return persons.save(p);
    }

    @Transactional(readOnly = true)
    public List<Person> list(UUID familyId) {
        if (!families.existsById(familyId)) throw new NotFoundException("Family " + familyId + " not found");
        return persons.findByFamilyIdOrderByBirthDateAsc(familyId);
    }

    @Transactional(readOnly = true)
    public Person get(UUID familyId, UUID personId) {
        return persons.findByIdAndFamilyId(personId, familyId)
                .orElseThrow(() -> new NotFoundException("Person " + personId + " not found in this family"));
    }

    /**
     * Inside a @Transactional method, changes to a loaded entity are saved automatically
     * when the method returns ("dirty checking"), so no explicit save() is needed.
     */
    @Transactional
    public Person update(UUID familyId, UUID personId, PersonRequest req) {
        Person p = get(familyId, personId);
        if (req.version() != null && req.version() != p.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(Person.class, personId);
        }
        apply(p, req);
        return p;
    }

    /** Relationships are removed by the database (ON DELETE CASCADE). */
    @Transactional
    public void delete(UUID familyId, UUID personId) {
        Person p = get(familyId, personId);
        if (p.getProfilePhotoPublicId() != null) {
            MediaDeleteJob.enqueue(outbox, List.of(new MediaRef(p.getProfilePhotoPublicId(), "image")));
        }
        persons.delete(p);
    }

    private void apply(Person p, PersonRequest req) {
        if (req.birthDate() != null && req.deathDate() != null && req.deathDate().isBefore(req.birthDate())) {
            throw new DomainRuleException("Death date cannot be before birth date");
        }
        p.setFirstName(req.firstName().trim());
        p.setMiddleName(blankToNull(req.middleName()));
        p.setLastName(blankToNull(req.lastName()));
        p.setMaidenName(blankToNull(req.maidenName()));
        p.setPreferredName(blankToNull(req.preferredName()));
        p.setGender(req.gender() == null ? Gender.UNKNOWN : req.gender());
        p.setBirthDate(req.birthDate());
        p.setDeathDate(req.deathDate());
        // A death date always means not living; otherwise use what was sent (default: living).
        p.setLiving(req.deathDate() == null && (req.living() == null || req.living()));
        p.setPlaceOfBirth(blankToNull(req.placeOfBirth()));
        p.setHometown(blankToNull(req.hometown()));
        p.setResidence(blankToNull(req.residence()));
        // New town names are queued now, so they're located before anyone opens the family map.
        places.remember(p.getHometown(), p.getPlaceOfBirth(), p.getResidence());
        p.setOccupation(blankToNull(req.occupation()));
        p.setEducation(blankToNull(req.education()));
        p.setBiography(blankToNull(req.biography()));
        p.setNameMeaning(blankToNull(req.nameMeaning()));
        p.setOriki(blankToNull(req.oriki()));
        p.setCurrentAddress(blankToNull(req.currentAddress()));
        p.setPhone(blankToNull(req.phone()));

        p.getSocialLinks().clear();
        if (req.socialLinks() != null) {
            for (SocialLinkInput in : req.socialLinks()) {
                try {
                    p.getSocialLinks().add(new SocialLink(in.platform(), SocialLinks.normalize(in.platform(), in.value())));
                } catch (IllegalArgumentException e) {
                    throw new DomainRuleException(e.getMessage());
                }
            }
        }

        String photo = blankToNull(req.profilePhotoPublicId());
        String oldPhoto = p.getProfilePhotoPublicId();
        if (oldPhoto != null && !oldPhoto.equals(photo)) {
            MediaDeleteJob.enqueue(outbox, List.of(new MediaRef(oldPhoto, "image"))); // replaced or removed
        }
        if (photo == null) {
            p.setProfilePhotoPublicId(null);
            p.setProfilePhotoUrl(null);
        } else if (!photo.equals(p.getProfilePhotoPublicId())) {
            if (!cloudinary.belongsToFamily(photo, p.getFamilyId())) {
                throw new ForbiddenException("That photo was not uploaded for this family");
            }
            p.setProfilePhotoPublicId(photo);
            p.setProfilePhotoUrl(cloudinary.avatarUrl(photo));
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

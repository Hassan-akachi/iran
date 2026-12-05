package com.iran.person;

import com.iran.common.DomainRuleException;
import com.iran.common.NotFoundException;
import com.iran.family.FamilyRepository;
import com.iran.person.PersonDtos.PersonRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PersonService {

    private final PersonRepository persons;
    private final FamilyRepository families;

    public PersonService(PersonRepository persons, FamilyRepository families) {
        this.persons = persons;
        this.families = families;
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
        persons.delete(get(familyId, personId));
    }

    private void apply(Person p, PersonRequest req) {
        if (req.birthDate() != null && req.deathDate() != null && req.deathDate().isBefore(req.birthDate())) {
            throw new DomainRuleException("Death date cannot be before birth date");
        }
        p.setFirstName(req.firstName().trim());
        p.setLastName(blankToNull(req.lastName()));
        p.setMaidenName(blankToNull(req.maidenName()));
        p.setPreferredName(blankToNull(req.preferredName()));
        p.setGender(req.gender() == null ? Gender.UNKNOWN : req.gender());
        p.setBirthDate(req.birthDate());
        p.setDeathDate(req.deathDate());
        p.setHometown(blankToNull(req.hometown()));
        p.setOccupation(blankToNull(req.occupation()));
        p.setNameMeaning(blankToNull(req.nameMeaning()));
    }

    @Transactional(readOnly = true)
    public List<Person> list(UUID familyId) {
        if (!families.existsById(familyId)) throw new NotFoundException("Family " + familyId + " not found");
        return persons.findByFamilyIdOrderByBirthDateAsc(familyId);
    }


    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

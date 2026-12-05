package com.iran.person;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public final class PersonDtos {

    private PersonDtos() {}

    /** Body for creating or updating a person. Validation runs before the controller method. */
    public record PersonRequest(
            @NotBlank @Size(max = 80) String firstName,
            @Size(max = 80) String lastName,
            @Size(max = 80) String maidenName,
            @Size(max = 80) String preferredName,
            Gender gender,
            @PastOrPresent LocalDate birthDate,
            @PastOrPresent LocalDate deathDate,
            @Size(max = 120) String hometown,
            @Size(max = 120) String occupation,
            @Size(max = 200) String nameMeaning,
            /** Send back the version you loaded when updating; ignored on create. */
            Integer version) {}

    public record PersonResponse(
            UUID id,
            String displayName,
            String firstName,
            String lastName,
            String maidenName,
            String preferredName,
            Gender gender,
            LocalDate birthDate,
            LocalDate deathDate,
            boolean living,
            String hometown,
            String occupation,
            String nameMeaning,
            Integer generation,
            int version) {

        public static PersonResponse from(Person p, Integer generation) {
            return new PersonResponse(p.getId(), p.displayName(), p.getFirstName(), p.getLastName(),
                    p.getMaidenName(), p.getPreferredName(), p.getGender(), p.getBirthDate(), p.getDeathDate(),
                    p.isLiving(), p.getHometown(), p.getOccupation(), p.getNameMeaning(), generation, p.getVersion());
        }
    }
}

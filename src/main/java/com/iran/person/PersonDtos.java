package com.iran.person;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class PersonDtos {

    private PersonDtos() {}

    /** value = a username ("@tolu"), a phone number (WhatsApp) or a full https link. */
    public record SocialLinkInput(@NotNull SocialPlatform platform, @NotBlank @Size(max = 500) String value) {}

    public record SocialLinkResponse(SocialPlatform platform, String url) {}

    /**
     * Body for creating or updating a person. PUT replaces the whole profile, so send every
     * field you want to keep. Validation runs before the controller method.
     */
    public record PersonRequest(
            @NotBlank @Size(max = 80) String firstName,
            @Size(max = 80) String middleName,
            @Size(max = 80) String lastName,
            @Size(max = 80) String maidenName,
            @Size(max = 80) String preferredName,
            Gender gender,
            @PastOrPresent LocalDate birthDate,
            @PastOrPresent LocalDate deathDate,
            /** Defaults to true; forced to false when deathDate is set. */
            Boolean living,
            @Size(max = 120) String placeOfBirth,
            @Size(max = 120) String hometown,
            /** "Lives in": a town or city, shown on the migration map. */
            @Size(max = 120) String residence,
            @Size(max = 120) String occupation,
            @Size(max = 200) String education,
            @Size(max = 5000) String biography,
            @Size(max = 200) String nameMeaning,
            /** Oríkì: praise poetry of the person or their lineage. Line breaks are kept. */
            @Size(max = 3000) String oriki,
            @Size(max = 250) String currentAddress,
            @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "must be a phone number, e.g. +234 803 123 4567")
            String phone,
            @Valid @Size(max = 10) List<SocialLinkInput> socialLinks,
            /** Cloudinary public_id from an upload; null removes the photo. */
            @Size(max = 255) String profilePhotoPublicId,
            /** Send back the version you loaded when updating; ignored on create. */
            Integer version) {}

    public record PersonResponse(
            UUID id,
            String displayName,
            String firstName,
            String middleName,
            String lastName,
            String maidenName,
            String preferredName,
            Gender gender,
            LocalDate birthDate,
            LocalDate deathDate,
            boolean living,
            String placeOfBirth,
            String hometown,
            String residence,
            String occupation,
            String education,
            String biography,
            String nameMeaning,
            String oriki,
            String currentAddress,
            String phone,
            List<SocialLinkResponse> socialLinks,
            String profilePhotoPublicId,
            String profilePhotoUrl,
            Integer generation,
            OffsetDateTime createdAt,
            int version) {

        public static PersonResponse from(Person p, Integer generation) {
            return new PersonResponse(p.getId(), p.displayName(), p.getFirstName(), p.getMiddleName(), p.getLastName(),
                    p.getMaidenName(), p.getPreferredName(), p.getGender(), p.getBirthDate(), p.getDeathDate(),
                    p.isLiving(), p.getPlaceOfBirth(), p.getHometown(), p.getResidence(), p.getOccupation(), p.getEducation(),
                    p.getBiography(), p.getNameMeaning(), p.getOriki(), p.getCurrentAddress(), p.getPhone(),
                    p.getSocialLinks().stream().map(s -> new SocialLinkResponse(s.getPlatform(), s.getUrl())).toList(),
                    p.getProfilePhotoPublicId(), p.getProfilePhotoUrl(), generation, p.getCreatedAt(), p.getVersion());
        }
    }
}

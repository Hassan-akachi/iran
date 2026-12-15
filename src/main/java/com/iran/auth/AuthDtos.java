package com.iran.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72, message = "must be 8 to 72 characters") String password,
            @NotBlank @Size(max = 120) String displayName,
            /** The "I agree to the Terms and Privacy Policy" box. Must be ticked. */
            @AssertTrue(message = "Please accept the Terms and Privacy Policy to create an account") Boolean acceptTerms) {}

    public record LoginRequest(
            @NotBlank String email,
            @NotBlank String password) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    /** What the app stores after login. expiresIn = seconds until the access token expires. */
    public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn) {}

    /**
     * needsTerms: the user hasn't accepted the current Terms & Privacy Policy (a new version, or an
     * account made before V11); the app shows the acceptance screen before anything else.
     */
    public record UserResponse(UUID id, String email, String displayName, String termsVersion,
                               String currentTermsVersion, boolean needsTerms, boolean healthConsent) {
        public static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getEmail(), u.getDisplayName(), u.getTermsVersion(),
                    com.iran.legal.LegalDocs.VERSION, !com.iran.legal.LegalDocs.VERSION.equals(u.getTermsVersion()),
                    u.getHealthConsentAt() != null);
        }
    }
}

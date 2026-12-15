package com.iran.auth;

import com.iran.auth.AuthDtos.LoginRequest;
import com.iran.auth.AuthDtos.RegisterRequest;
import com.iran.auth.AuthDtos.TokenResponse;
import com.iran.common.ConflictException;
import com.iran.common.UnauthorizedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthService {

    private static final String BAD_LOGIN = "Email or password is incorrect";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;

    /** Used to spend the same time on unknown emails as on wrong passwords (see login). */
    private final String dummyHash;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens,
                       PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) throw new ConflictException("An account with this email already exists");

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setDisplayName(req.displayName().trim());
        // The box was ticked (validated by @AssertTrue): record which version they agreed to, and when.
        user.setTermsVersion(com.iran.legal.LegalDocs.VERSION);
        user.setTermsAcceptedAt(OffsetDateTime.now());
        users.save(user);
        return tokens.issue(user);
    }

    /**
     * Same error message for "no such email" and "wrong password", and the same amount of
     * BCrypt work, so attackers can't find out which emails have accounts.
     */
    @Transactional
    public TokenResponse login(LoginRequest req) {
        Optional<User> user = users.findByEmail(normalize(req.email()));
        if (user.isEmpty()) {
            passwordEncoder.matches(req.password(), dummyHash);
            throw new UnauthorizedException(BAD_LOGIN);
        }
        if (!passwordEncoder.matches(req.password(), user.get().getPasswordHash())) {
            throw new UnauthorizedException(BAD_LOGIN);
        }
        return tokens.issue(user.get());
    }

    /**
     * Refresh token ROTATION: each refresh token works once and is swapped for a new pair.
     * If an already-used token shows up again, someone may have stolen it, so we log that
     * user out everywhere ("reuse detection").
     *
     * noRollbackFor: we throw after revoking, and the revocation must still be saved.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenResponse refresh(String refreshToken) {
        OffsetDateTime now = OffsetDateTime.now();
        RefreshToken stored = refreshTokens.findByTokenHash(TokenHasher.sha256(refreshToken))
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (stored.isRevoked()) {
            refreshTokens.revokeAllForUser(stored.getUserId(), now);
            throw new UnauthorizedException("This session has ended. Please log in again.");
        }
        if (stored.isExpired(now)) throw new UnauthorizedException("Session expired. Please log in again.");

        stored.setRevokedAt(now);
        User user = users.findById(stored.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
        return tokens.issue(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.findByTokenHash(TokenHasher.sha256(refreshToken))
                .filter(t -> !t.isRevoked())
                .ifPresent(t -> t.setRevokedAt(OffsetDateTime.now()));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

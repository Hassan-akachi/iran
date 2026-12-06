package com.iran.auth;

import com.iran.auth.AuthDtos.TokenResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Creates an access token (JWT) and a refresh token for a user. */
@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final JwtProperties props;
    private final RefreshTokenRepository refreshTokens;

    public TokenService(JwtEncoder encoder, JwtProperties props, RefreshTokenRepository refreshTokens) {
        this.encoder = encoder;
        this.props = props;
        this.refreshTokens = refreshTokens;
    }

    /** Call inside a transaction: it saves the new refresh token. */
    public TokenResponse issue(User user) {
        Instant now = Instant.now();

        // The JWT is signed, not encrypted: anyone can read the claims, so never put secrets in it.
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("iran")
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(props.accessTtl()))
                .claim("name", user.getDisplayName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String accessToken = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        String refreshToken = TokenHasher.newToken();
        RefreshToken stored = new RefreshToken();
        stored.setUserId(user.getId());
        stored.setTokenHash(TokenHasher.sha256(refreshToken));
        stored.setExpiresAt(OffsetDateTime.ofInstant(now.plus(props.refreshTtl()), ZoneOffset.UTC));
        refreshTokens.save(stored);

        return new TokenResponse(accessToken, refreshToken, "Bearer", props.accessTtl().toSeconds());
    }
}

package com.iran.notify;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class FcmClientTest {

    @Test
    void assertionIsASignedJwtGoogleCanVerify() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair keys = gen.generateKeyPair();

        String jwt = FcmClient.buildAssertion("svc@demo.iam.gserviceaccount.com", "https://oauth2.googleapis.com/token",
                keys.getPrivate(), Instant.parse("2027-01-14T07:00:00Z"));

        SignedJWT parsed = SignedJWT.parse(jwt);
        assertThat(parsed.verify(new RSASSAVerifier((RSAPublicKey) keys.getPublic()))).isTrue();
        assertThat(parsed.getJWTClaimsSet().getIssuer()).isEqualTo("svc@demo.iam.gserviceaccount.com");
        assertThat(parsed.getJWTClaimsSet().getAudience()).containsExactly("https://oauth2.googleapis.com/token");
        assertThat(parsed.getJWTClaimsSet().getStringClaim("scope")).isEqualTo(FcmClient.SCOPE);
    }

    @Test
    void readsAPkcs8PemKeyLikeTheOneInTheServiceAccountJson() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        byte[] der = gen.generateKeyPair().getPrivate().getEncoded();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der)
                + "\n-----END PRIVATE KEY-----\n";
        assertThat(FcmClient.parsePrivateKey(pem).getAlgorithm()).isEqualTo("RSA");
    }
}

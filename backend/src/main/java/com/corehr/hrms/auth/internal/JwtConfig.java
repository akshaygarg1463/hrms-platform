package com.corehr.hrms.auth.internal;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

/**
 * Signing and checking tokens with one shared secret (HMAC-SHA256).
 *
 * <p>That is fine while this one application both issues and checks tokens. When the auth
 * server moves out (Keycloak or Spring Authorization Server, an open decision in the spec),
 * we switch to RS256: the auth server signs with a private key and this app only needs the
 * public key. The rest of the code does not change.
 */
@Configuration
class JwtConfig {

    private final SecretKey key;
    private final String issuer;

    JwtConfig(JwtProperties props) {
        byte[] bytes = Base64.getDecoder().decode(props.secret());
        if (bytes.length < 32) {
            throw new IllegalStateException("hrms.security.jwt.secret must be at least 32 bytes (256 bits), base64-encoded");
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
        this.issuer = props.issuer();
    }

    @Bean
    JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    /** Checks signature, expiry and issuer on every request. Defining it switches off Boot's default. */
    @Bean
    JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }
}

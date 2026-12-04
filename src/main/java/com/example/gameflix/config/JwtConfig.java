// [AI-Assisted] JWT key decoding, signing configuration, and claim validation. See the AI Usage and
// Change Log in README.md.

package com.example.gameflix.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

/**
 * Creates the shared HS256 signing key, encoder, and decoder used by GameFlix. Token
 * issuance and bearer-token validation both use the same configured key, issuer, and
 * audience.
 */
@Configuration
public class JwtConfig {
    /**
     * Decodes the Base64 configuration value once at startup. Rejects malformed input and
     * keys shorter than 32 bytes before the encoder or decoder can use them.
     */
    @Bean
    public SecretKey jwtSecretKey(@Value("${gameflix.jwt.secret}") String secret) {
        byte[] keyBytes;

        try {
            keyBytes = Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "gameflix.jwt.secret must be valid Base64.",
                    exception
            );
        }

        // The length requirement applies to the decoded key bytes.
        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "gameflix.jwt.secret must decode to at least 32 bytes."
            );
        }

        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    /**
     * Builds the encoder used by the login service to sign the claims it issues with the
     * configured symmetric key.
     */
    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    /**
     * Verifies the HS256 signature and applies Spring's issuer and timestamp checks. The
     * additional validators require the configured audience, an expiration claim, and a
     * nonblank subject identifying the account.
     */
    @Bean
    public JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            @Value("${gameflix.jwt.issuer}") String issuer,
            @Value("${gameflix.jwt.audience}") String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        JwtClaimValidator<List<String>> audienceValidator =
                new JwtClaimValidator<>(
                        JwtClaimNames.AUD,
                        audiences -> audiences.contains(audience)
                );

        // Require an explicit expiry in addition to Spring's timestamp validation.
        JwtClaimValidator<Instant> expirationValidator =
                new JwtClaimValidator<>(
                        JwtClaimNames.EXP,
                        expiration -> expiration != null
                );

        JwtClaimValidator<String> subjectValidator =
                new JwtClaimValidator<>(
                        JwtClaimNames.SUB,
                        subject -> !subject.isBlank()
                );

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        JwtValidators.createDefaultWithIssuer(issuer),
                        audienceValidator,
                        expirationValidator,
                        subjectValidator
                )
        );

        return decoder;
    }
}
// [AI-Assisted] JWT creation and signing, documented in the README AI Usage and Change Log.

package com.example.gameflix.service;

import com.example.gameflix.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.List;

/**
 * Issues the short-lived HS256 token returned by the login endpoint. Uses the configured
 * issuer, audience, and lifetime so JwtConfig can validate the token on later API requests.
 */
@Service
public class JwtServiceImpl implements JwtService {
    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final String audience;
    private final long expirationSeconds;

    public JwtServiceImpl(
            JwtEncoder jwtEncoder,
            @Value("${gameflix.jwt.issuer}") String issuer,
            @Value("${gameflix.jwt.audience}") String audience,
            @Value("${gameflix.jwt.expiration-seconds}") long expirationSeconds
    ) {
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
        this.audience = audience;
        this.expirationSeconds = expirationSeconds;
    }

    /**
     * Requires a saved user ID and a role, then signs the subject, role, issuer, audience,
     * issuance time, and expiration using the injected encoder.
     */
    @Override
    public String generateToken(User user) {
        if (user == null || user.getAccountId() == null) {
            throw new IllegalArgumentException(
                    "A saved user is required to create a token."
            );
        }

        if (user.getRole() == null) {
            throw new IllegalArgumentException(
                    "A user role is required to create a token."
            );
        }

        // Use one instant so the configured lifetime runs exactly from issuance.
        Instant now = Instant.now();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .type("JWT")
                .build();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user.getAccountId().toString())
                .audience(List.of(audience))
                // The role comes from the account authenticated by UserService.
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(expirationSeconds))
                .build();

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
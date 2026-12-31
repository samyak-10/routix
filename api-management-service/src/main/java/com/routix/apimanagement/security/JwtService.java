
package com.routix.apimanagement.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.routix.apimanagement.entity.ManagementUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;

@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final String keyAlias;
    private final long expiration;

    public JwtService(
            ResourceLoader resourceLoader,
            @Value("${routix.jwt.keystore-location}") String keystoreLocation,
            @Value("${routix.jwt.keystore-password}") String keystorePassword,
            @Value("${routix.jwt.key-alias}") String keyAlias,
            @Value("${routix.jwt.key-password}") String keyPassword,
            @Value("${routix.jwt.issuer}") String issuer,
            @Value("${routix.jwt.expiration}") long expiration
    ) {

        this.keyAlias = keyAlias;
        this.issuer = issuer;
        this.expiration = expiration;

        try {
            Resource resource =
                    resourceLoader.getResource(keystoreLocation);

            KeyStore keyStore = KeyStore.getInstance("PKCS12");

            try (InputStream inputStream = resource.getInputStream()) {
                keyStore.load(
                        inputStream,
                        keystorePassword.toCharArray()
                );
            }

            PrivateKey privateKey =
                    (PrivateKey) keyStore.getKey(
                            keyAlias,
                            keyPassword.toCharArray()
                    );

            RSAPublicKey publicKey =
                    (RSAPublicKey) keyStore
                            .getCertificate(keyAlias)
                            .getPublicKey();

            RSAKey rsaKey = new RSAKey.Builder(publicKey)
                    .privateKey((RSAPrivateKey) privateKey)
                    .keyID(keyAlias)
                    .build();

            JWKSource<SecurityContext> jwkSource =
                    new ImmutableJWKSet<>(
                            new JWKSet(rsaKey)
                    );

            this.jwtEncoder = new NimbusJwtEncoder(jwkSource);

        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Failed to load JWT signing keys",
                    ex
            );
        }
    }

    public String generateToken(ManagementUser user) {

        Instant issuedAt = Instant.now();

        JwtClaimsSet.Builder claimsBuilder =
                JwtClaimsSet.builder()
                        .issuer(issuer)
                        .issuedAt(issuedAt)
                        .expiresAt(
                                issuedAt.plusMillis(expiration)
                        )
                        .subject(user.getUsername())
                        .claim("role", user.getRole().getName());

        if (user.getOrganization() != null) {
            claimsBuilder.claim(
                    "organizationId",
                    user.getOrganization().getId()
            );
        }

        JwtClaimsSet claims = claimsBuilder.build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(
                        org.springframework.security.oauth2.jwt.JwsHeader
                                .with(SignatureAlgorithm.RS256)
                                .keyId(keyAlias)
                                .build(),
                        claims
                )
        ).getTokenValue();
    }
}

package io.github.jaouadioussama.pixora.post.config;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/** Signs test access tokens with a throwaway RSA key and decodes them like the service does. */
public final class TestTokens {

  static final String ISSUER = "http://keycloak.test/realms/pixora";
  static final String AUDIENCE = "pixora-api";

  private final RSAKey key;

  TestTokens() {
    try {
      this.key = new RSAKeyGenerator(2048).generate();
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }

  /** The service's validation rules applied to tokens signed by this key. */
  JwtDecoder decoder() {
    try {
      NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).build();
      decoder.setJwtValidator(PixoraJwtValidator.create(ISSUER, AUDIENCE));
      return decoder;
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }

  /** The public key, as Keycloak publishes it. */
  String jwks() {
    return new JWKSet(key.toPublicJWK()).toString();
  }

  String valid() {
    return token(ISSUER, AUDIENCE, Instant.now().plus(Duration.ofMinutes(5)));
  }

  /** A valid token of this user. */
  public String validFor(UUID subject) {
    Instant expiresAt = Instant.now().plus(Duration.ofMinutes(5));
    return sign(base(ISSUER, AUDIENCE, expiresAt).subject(subject.toString()).build());
  }

  String token(String issuer, String audience, @Nullable Instant expiresAt) {
    return sign(base(issuer, audience, expiresAt).build());
  }

  private static JWTClaimsSet.Builder base(
      String issuer, String audience, @Nullable Instant expiresAt) {
    return new JWTClaimsSet.Builder()
        .issuer(issuer)
        .audience(audience)
        .subject("4d6f6e61-0000-7000-8000-000000000001")
        .expirationTime(expiresAt == null ? null : Date.from(expiresAt));
  }

  private String sign(JWTClaimsSet claims) {
    try {
      SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
      jwt.sign(new RSASSASigner(key));
      return jwt.serialize();
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }
}

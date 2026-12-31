package io.github.jaouadioussama.pixora.post.config;

import static io.github.jaouadioussama.pixora.post.config.TestTokens.AUDIENCE;
import static io.github.jaouadioussama.pixora.post.config.TestTokens.ISSUER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;

/** The decoder the service really runs, with its keys fetched over HTTP. */
class JwtDecoderConfigTest {

  private final TestTokens tokens = new TestTokens();
  private HttpServer keycloak;
  private JwtDecoder decoder;

  @BeforeEach
  void startKeycloak() throws IOException {
    byte[] jwks = tokens.jwks().getBytes(StandardCharsets.UTF_8);
    keycloak = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    keycloak.createContext(
        "/certs",
        exchange -> {
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, jwks.length);
          exchange.getResponseBody().write(jwks);
          exchange.close();
        });
    keycloak.start();
    String jwksUri =
        "http://"
            + keycloak.getAddress().getHostString()
            + ":"
            + keycloak.getAddress().getPort()
            + "/certs";
    decoder =
        new JwtDecoderConfig().jwtDecoder(new PixoraSecurityProperties(ISSUER, jwksUri, AUDIENCE));
  }

  @AfterEach
  void stopKeycloak() {
    keycloak.stop(0);
  }

  @Test
  void shouldAcceptATokenSignedByAKeyOfTheJwksUri() {
    assertThat(decoder.decode(tokens.valid()).getSubject()).isNotBlank();
  }

  @Test
  void shouldApplyTheTokenRulesToTheKeysOfTheJwksUri() {
    String token = tokens.token(ISSUER, "another-api", Instant.now().plus(Duration.ofMinutes(5)));

    assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtValidationException.class);
  }
}

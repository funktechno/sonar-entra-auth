package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Talks to a real HTTP server on loopback, so the form encoding and status handling are the ones used live. */
class TokenClientTest {

  private HttpServer server;
  private final AtomicReference<String> receivedBody = new AtomicReference<>();
  private final AtomicReference<String> receivedType = new AtomicReference<>();
  private int status = 200;
  private String answer = "{}";

  @BeforeEach
  void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/token", exchange -> {
      receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
      receivedType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
      byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(status, bytes.length);
      exchange.getResponseBody().write(bytes);
      exchange.close();
    });
    server.start();
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  private String url() {
    return "http://127.0.0.1:" + server.getAddress().getPort() + "/token";
  }

  private String exchange() {
    return new TokenClient().exchange(url(), "client", "se&cret", "co de", "verifier", "http://localhost:9100/cb");
  }

  @Test
  void sendsTheCodeAndVerifierAsAnEncodedFormAndReturnsTheIdToken() {
    answer = "{\"id_token\":\"a.b.c\",\"access_token\":\"x\"}";

    String idToken = exchange();

    assertAll(
        () -> assertEquals("a.b.c", idToken),
        () -> assertEquals("application/x-www-form-urlencoded", receivedType.get()),
        () -> assertTrue(receivedBody.get().contains("grant_type=authorization_code")),
        () -> assertTrue(receivedBody.get().contains("client_secret=se%26cret")),
        () -> assertTrue(receivedBody.get().contains("code=co+de")),
        () -> assertTrue(receivedBody.get().contains("code_verifier=verifier")),
        () -> assertTrue(receivedBody.get().contains("redirect_uri=http%3A%2F%2Flocalhost%3A9100%2Fcb")));
  }

  @Test
  void anErrorAnswerPassesOnTheCodeButNotTheDescription() {
    status = 400;
    answer = "{\"error\":\"invalid_grant\",\"error_description\":\"AADSTS70008 trace id 1234\"}";

    EntraSignInException e = assertThrows(EntraSignInException.class, this::exchange);

    assertAll(
        () -> assertTrue(e.getMessage().contains("invalid_grant")),
        () -> assertTrue(!e.getMessage().contains("1234")));
  }

  @Test
  void aMissingIdTokenIsRefused() {
    answer = "{\"access_token\":\"x\"}";

    assertThrows(EntraSignInException.class, this::exchange);
  }

  @Test
  void aBodyThatIsNotJsonIsRefused() {
    answer = "<html>oops</html>";

    assertThrows(EntraSignInException.class, this::exchange);
  }
}

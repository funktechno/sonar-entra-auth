package com.funktechno.sonar.entra;

import com.nimbusds.jose.util.JSONObjectUtils;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Trades the authorization code for tokens at the Entra token endpoint, proving possession with the PKCE verifier. */
class TokenClient {

  private static final Duration TIMEOUT = Duration.ofSeconds(15);

  private final HttpClient http;

  TokenClient() {
    this(HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
  }

  TokenClient(HttpClient http) {
    this.http = http;
  }

  /** Returns the raw id_token. Its signature and claims are checked by the caller. */
  String exchange(String tokenUrl, String clientId, String clientSecret, String code, String verifier,
      String redirectUri) {
    Map<String, String> form = new LinkedHashMap<>();
    form.put("grant_type", "authorization_code");
    form.put("client_id", clientId);
    form.put("client_secret", clientSecret);
    form.put("code", code);
    form.put("code_verifier", verifier);
    form.put("redirect_uri", redirectUri);
    String body = form.entrySet().stream()
        .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
        .collect(Collectors.joining("&"));
    HttpRequest request = HttpRequest.newBuilder(URI.create(tokenUrl))
        .timeout(TIMEOUT)
        .header("Content-Type", "application/x-www-form-urlencoded")
        .header("Accept", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body))
        .build();

    HttpResponse<String> response;
    try {
      response = http.send(request, HttpResponse.BodyHandlers.ofString());
    } catch (IOException e) {
      throw new EntraSignInException("Could not reach Microsoft to finish the sign-in.", e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new EntraSignInException("The sign-in was interrupted.", e);
    }
    return readIdToken(response);
  }

  private static String readIdToken(HttpResponse<String> response) {
    Map<String, Object> json;
    try {
      json = JSONObjectUtils.parse(response.body());
    } catch (java.text.ParseException e) {
      throw new EntraSignInException("Microsoft answered the sign-in with something unreadable.", e);
    }
    if (response.statusCode() != 200) {
      // error_description holds trace ids and timestamps, so only the short error code is passed on.
      Object error = json.get("error");
      throw new EntraSignInException("Microsoft refused the sign-in: " + (error == null ? "http " + response.statusCode() : error));
    }
    Object idToken = json.get("id_token");
    if (!(idToken instanceof String token) || token.isBlank()) {
      throw new EntraSignInException("Microsoft did not return an id_token.");
    }
    return token;
  }
}

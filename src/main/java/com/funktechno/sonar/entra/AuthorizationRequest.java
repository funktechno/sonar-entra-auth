package com.funktechno.sonar.entra;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds the redirect to the Entra v2.0 authorization endpoint for the authorization code flow with PKCE. */
final class AuthorizationRequest {

  static final String SCOPE = "openid profile email";

  private AuthorizationRequest() {
  }

  static String authorizeUrl(String authority, String tenantId) {
    return authority + "/" + encode(tenantId) + "/oauth2/v2.0/authorize";
  }

  static String tokenUrl(String authority, String tenantId) {
    return authority + "/" + encode(tenantId) + "/oauth2/v2.0/token";
  }

  static String build(String authority, String tenantId, String clientId, String redirectUri, String state, String nonce,
      String codeChallenge) {
    Map<String, String> query = new LinkedHashMap<>();
    query.put("client_id", clientId);
    query.put("response_type", "code");
    query.put("redirect_uri", redirectUri);
    query.put("response_mode", "query");
    query.put("scope", SCOPE);
    query.put("state", state);
    query.put("nonce", nonce);
    query.put("code_challenge", codeChallenge);
    query.put("code_challenge_method", "S256");
    String joined = query.entrySet().stream()
        .map(e -> e.getKey() + "=" + encode(e.getValue()))
        .collect(Collectors.joining("&"));
    return authorizeUrl(authority, tenantId) + "?" + joined;
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }
}

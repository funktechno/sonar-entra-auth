package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.sonar.api.config.Configuration;
import org.sonar.api.server.authentication.OAuth2IdentityProvider.CallbackContext;
import org.sonar.api.server.authentication.OAuth2IdentityProvider.InitContext;
import org.sonar.api.server.authentication.UnauthorizedException;
import org.sonar.api.server.http.Cookie;
import org.sonar.api.server.http.HttpRequest;
import org.sonar.api.server.http.HttpResponse;

/**
 * Drives init and callback through hand-made contexts. The contexts are interfaces owned by SonarQube, so they are
 * faked with proxies that answer only the calls the provider makes and fail loudly on anything else.
 */
class EntraFlowTest {

  private static final String CALLBACK = "http://localhost:9100/oauth2/callback/entra";

  private final Map<String, String> settings = new HashMap<>();
  private final List<String> events = new ArrayList<>();
  private final List<String> setCookies = new ArrayList<>();
  private String redirect;

  private EntraIdentityProvider provider() {
    settings.put(EntraSettings.ENABLED, "true");
    settings.put(EntraSettings.TENANT_ID, "tenant-guid");
    settings.put(EntraSettings.CLIENT_ID, "client-guid");
    settings.put(EntraSettings.CLIENT_SECRET, "secret");
    Configuration config = (Configuration) Proxy.newProxyInstance(getClass().getClassLoader(),
        new Class<?>[] {Configuration.class}, (p, m, args) -> switch (m.getName()) {
          case "get" -> java.util.Optional.ofNullable(settings.get((String) args[0]));
          case "getBoolean" -> java.util.Optional.ofNullable(settings.get((String) args[0])).map(Boolean::valueOf);
          default -> throw new UnsupportedOperationException(m.getName());
        });
    return new EntraIdentityProvider(config);
  }

  @SuppressWarnings("unchecked")
  private static <T> T fake(Class<T> type, Map<String, Function<Object[], Object>> answers) {
    return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (p, m, args) -> {
      Function<Object[], Object> answer = answers.get(m.getName());
      if (answer == null) {
        throw new UnsupportedOperationException(m.getName());
      }
      return answer.apply(args);
    });
  }

  private HttpResponse response() {
    return fake(HttpResponse.class, Map.of("addHeader", a -> {
      setCookies.add((String) a[1]);
      return null;
    }));
  }

  private Cookie cookie(String name, String value) {
    return fake(Cookie.class, Map.of("getName", a -> name, "getValue", a -> value));
  }

  private CallbackContext callback(Map<String, String> query, Cookie... cookies) {
    HttpRequest request = fake(HttpRequest.class, Map.of(
        "getParameter", a -> query.get(a[0]),
        "getCookies", a -> cookies.length == 0 ? null : cookies));
    HttpResponse response = response();
    return fake(CallbackContext.class, Map.of(
        "verifyCsrfState", a -> {
          events.add("csrf");
          return null;
        },
        "getHttpRequest", a -> request,
        "getHttpResponse", a -> response,
        "getCallbackUrl", a -> CALLBACK));
  }

  @Test
  void initSendsTheBrowserToEntraWithAChallengeThatMatchesTheCookieVerifier() {
    InitContext init = fake(InitContext.class, Map.of(
        "generateCsrfState", a -> "the-state",
        "getCallbackUrl", a -> CALLBACK,
        "getHttpResponse", a -> response(),
        "redirectTo", a -> {
          redirect = (String) a[0];
          return null;
        }));

    provider().init(init);

    String cookie = setCookies.get(0);
    String[] flow = cookie.substring(cookie.indexOf('=') + 1, cookie.indexOf(';')).split("\\.");
    Map<String, String> query = new HashMap<>();
    for (String pair : URI.create(redirect).getRawQuery().split("&")) {
      String[] kv = pair.split("=", 2);
      query.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
    }
    assertAll(
        () -> assertTrue(cookie.startsWith("entra-flow=")),
        () -> assertTrue(cookie.contains("HttpOnly")),
        () -> assertTrue(cookie.contains("SameSite=Lax")),
        () -> assertTrue(cookie.contains("Path=/oauth2/callback/entra")),
        () -> assertFalse(cookie.contains("Secure"), "plain http callback gets no Secure flag"),
        () -> assertEquals(Pkce.challengeFor(flow[0]), query.get("code_challenge")),
        () -> assertEquals(flow[1], query.get("nonce")),
        () -> assertEquals("the-state", query.get("state")),
        () -> assertEquals("client-guid", query.get("client_id")),
        () -> assertTrue(redirect.startsWith("https://login.microsoftonline.com/tenant-guid/oauth2/v2.0/authorize?")));
  }

  @Test
  void anHttpsCallbackMarksTheFlowCookieSecure() {
    InitContext init = fake(InitContext.class, Map.of(
        "generateCsrfState", a -> "s",
        "getCallbackUrl", a -> "https://sonar.example.com/oauth2/callback/entra",
        "getHttpResponse", a -> response(),
        "redirectTo", a -> null));

    provider().init(init);

    assertTrue(setCookies.get(0).contains("; Secure"));
  }

  @Test
  void aMicrosoftErrorIsRefusedAfterTheStateCheckAndTheCookieIsCleared() {
    CallbackContext context = callback(Map.of("error", "access_denied"), cookie("entra-flow", "v.n"));

    UnauthorizedException e = assertThrows(UnauthorizedException.class, () -> provider().callback(context));

    assertAll(
        () -> assertEquals(List.of("csrf"), events),
        () -> assertTrue(e.getMessage().contains("access_denied")),
        () -> assertTrue(setCookies.get(0).contains("entra-flow=;")),
        () -> assertTrue(setCookies.get(0).contains("Max-Age=0")));
  }

  @Test
  void aMissingFlowCookieOrCodeIsRefused() {
    CallbackContext noCookie = callback(Map.of("code", "abc"));
    CallbackContext noCode = callback(Map.of(), cookie("entra-flow", "v.n"));
    CallbackContext noDot = callback(Map.of("code", "abc"), cookie("entra-flow", "nodot"));

    assertAll(
        () -> assertThrows(UnauthorizedException.class, () -> provider().callback(noCookie)),
        () -> assertThrows(UnauthorizedException.class, () -> provider().callback(noCode)),
        () -> assertThrows(UnauthorizedException.class, () -> provider().callback(noDot)));
  }

  @Test
  void aFailedStateCheckStopsEverythingBeforeTheQueryIsRead() {
    CallbackContext context = fake(CallbackContext.class, Map.of("verifyCsrfState", a -> {
      throw new UnauthorizedException("bad state");
    }, "getHttpRequest", a -> {
      throw new AssertionError("the query must not be read before the state matches");
    }, "getHttpResponse", a -> response()));

    assertThrows(UnauthorizedException.class, () -> provider().callback(context));
  }
}

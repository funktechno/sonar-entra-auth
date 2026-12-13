package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class AuthorityTest {

  @Test
  void acceptsHttpsHostsAndNormalisesThem() {
    assertAll(
        () -> assertEquals("https://login.microsoftonline.com", Authority.parse("https://login.microsoftonline.com")),
        () -> assertEquals("https://login.microsoftonline.us", Authority.parse(" https://Login.MicrosoftOnline.us/ ")),
        () -> assertEquals("https://login.partner.microsoftonline.cn:443",
            Authority.parse("https://login.partner.microsoftonline.cn:443")));
  }

  @Test
  void acceptsPlainHttpForLoopbackHostsOnly() {
    assertAll(
        () -> assertEquals("http://localhost:9200", Authority.parse("http://localhost:9200")),
        () -> assertEquals("http://127.0.0.1:9200", Authority.parse("http://127.0.0.1:9200")),
        () -> assertEquals("http://host.docker.internal:9200", Authority.parse("http://host.docker.internal:9200")),
        () -> assertFalse(Authority.isValid("http://login.microsoftonline.com")),
        () -> assertFalse(Authority.isValid("http://localhost.evil.example")),
        () -> assertFalse(Authority.isValid("http://192.168.1.5:9200")));
  }

  @Test
  void refusesAnythingThatIsNotABareHost() {
    List<String> bad = List.of("", "login.microsoftonline.com", "ftp://login.microsoftonline.com",
        "https://login.microsoftonline.com/tenant", "https://login.microsoftonline.com?x=1",
        "https://login.microsoftonline.com#frag", "https://user@login.microsoftonline.com",
        "http://localhost@evil.example", "https://", "not a url");

    for (String raw : bad) {
      assertFalse(Authority.isValid(raw), raw);
    }
  }

  @Test
  void aBadAuthorityKeepsTheButtonOff() {
    java.util.Map<String, String> values = new java.util.HashMap<>(java.util.Map.of(
        EntraSettings.ENABLED, "true", EntraSettings.TENANT_ID, "t", EntraSettings.CLIENT_ID, "c",
        EntraSettings.CLIENT_SECRET, "s"));
    org.sonar.api.config.Configuration config = (org.sonar.api.config.Configuration) java.lang.reflect.Proxy
        .newProxyInstance(getClass().getClassLoader(), new Class<?>[] {org.sonar.api.config.Configuration.class},
            (p, m, a) -> switch (m.getName()) {
              case "get" -> java.util.Optional.ofNullable(values.get((String) a[0]));
              case "getBoolean" -> java.util.Optional.ofNullable(values.get((String) a[0])).map(Boolean::valueOf);
              default -> throw new UnsupportedOperationException(m.getName());
            });
    assertTrue(EntraSettings.isUsable(config), "empty authority means the public cloud");

    values.put(EntraSettings.AUTHORITY, "http://login.microsoftonline.com");

    assertFalse(EntraSettings.isUsable(config));
  }
}

package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.sonar.api.config.Configuration;

class EntraIdentityProviderTest {

  @Test
  void identifiesItselfOnTheLoginPage() {
    EntraIdentityProvider provider = new EntraIdentityProvider(new FakeConfig());

    assertAll(
        () -> assertEquals("entra", provider.getKey()),
        () -> assertEquals("Microsoft Entra ID", provider.getName()),
        () -> assertEquals("/static/entraauth/microsoft.svg", provider.getDisplay().getIconPath()));
  }

  @Test
  void isOnlyEnabledWhenSwitchedOnAndFullyConfigured() {
    FakeConfig settings = new FakeConfig();
    EntraIdentityProvider provider = new EntraIdentityProvider(settings);
    assertFalse(provider.isEnabled());

    settings.values.put(EntraSettings.ENABLED, "true");
    assertFalse(provider.isEnabled(), "no tenant, client or secret yet");

    settings.values.put(EntraSettings.TENANT_ID, "tenant");
    settings.values.put(EntraSettings.CLIENT_ID, "client");
    assertFalse(provider.isEnabled(), "secret still missing");

    settings.values.put(EntraSettings.CLIENT_SECRET, "  ");
    assertFalse(provider.isEnabled(), "a blank secret does not count");

    settings.values.put(EntraSettings.CLIENT_SECRET, "secret");
    assertTrue(provider.isEnabled());

    settings.values.put(EntraSettings.ENABLED, "false");
    assertFalse(provider.isEnabled());
  }

  @Test
  void signUpFollowsTheSettingAndDefaultsToOn() {
    FakeConfig settings = new FakeConfig();
    EntraIdentityProvider provider = new EntraIdentityProvider(settings);
    assertTrue(provider.allowsUsersToSignUp());

    settings.values.put(EntraSettings.ALLOW_SIGN_UP, "false");

    assertFalse(provider.allowsUsersToSignUp());
  }

  /** Just enough of Configuration for the provider: the test fixtures artifact ships no MapSettings. */
  private static final class FakeConfig implements Configuration {
    final Map<String, String> values = new HashMap<>();

    @Override
    public Optional<String> get(String key) {
      return Optional.ofNullable(values.get(key));
    }

    @Override
    public boolean hasKey(String key) {
      return values.containsKey(key);
    }

    @Override
    public String[] getStringArray(String key) {
      return get(key).map(v -> v.split(",")).orElse(new String[0]);
    }
  }
}

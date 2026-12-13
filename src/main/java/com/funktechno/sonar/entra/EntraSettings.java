package com.funktechno.sonar.entra;

import java.util.List;
import org.sonar.api.PropertyType;
import org.sonar.api.config.Configuration;
import org.sonar.api.config.PropertyDefinition;

/**
 * Property keys and definitions for the Entra sign-in. SonarQube's Authentication settings page only renders its own
 * built-in tabs (SAML, GitHub, GitLab, Bitbucket), so these settings get a category of their own in the General settings
 * list instead.
 */
public final class EntraSettings {

  public static final String ENABLED = "sonar.auth.entra.enabled";
  public static final String TENANT_ID = "sonar.auth.entra.tenantId";
  public static final String CLIENT_ID = "sonar.auth.entra.clientId";
  public static final String CLIENT_SECRET = "sonar.auth.entra.clientSecret.secured";
  public static final String AUTHORITY = "sonar.auth.entra.authority";
  public static final String GROUP_MAPPING = "sonar.auth.entra.groupMapping";
  public static final String ALLOW_SIGN_UP = "sonar.auth.entra.allowUsersToSignUp";

  private static final String CATEGORY = "Microsoft Entra ID";

  private EntraSettings() {
  }

  public static List<PropertyDefinition> definitions() {
    return List.of(
        PropertyDefinition.builder(ENABLED)
            .name("Enabled")
            .description("Let users sign in with Microsoft Entra ID.")
            .category(CATEGORY)
            .type(PropertyType.BOOLEAN)
            .defaultValue("false")
            .index(1)
            .build(),
        PropertyDefinition.builder(TENANT_ID)
            .name("Directory (tenant) ID")
            .description("The tenant GUID of the app registration. Only this tenant can sign in.")
            .category(CATEGORY)
            .index(2)
            .build(),
        PropertyDefinition.builder(CLIENT_ID)
            .name("Application (client) ID")
            .description("The client ID of the app registration.")
            .category(CATEGORY)
            .index(3)
            .build(),
        PropertyDefinition.builder(CLIENT_SECRET)
            .name("Client secret")
            .description("A client secret value of the app registration.")
            .category(CATEGORY)
            .type(PropertyType.PASSWORD)
            .index(4)
            .build(),
        PropertyDefinition.builder(ALLOW_SIGN_UP)
            .name("Allow users to sign up")
            .description("Create the SonarQube user on first sign-in. When off, only existing users can sign in.")
            .category(CATEGORY)
            .type(PropertyType.BOOLEAN)
            .defaultValue("true")
            .index(5)
            .build(),
        PropertyDefinition.builder(AUTHORITY)
            .name("Authority")
            .description("The Microsoft login host. Leave empty for the public cloud (" + Authority.DEFAULT
                + "); set https://login.microsoftonline.us for Azure Government or "
                + "https://login.partner.microsoftonline.cn for Azure China.")
            .category(CATEGORY)
            .index(6)
            .build(),
        PropertyDefinition.builder(GROUP_MAPPING)
            .name("Group mapping")
            .description("One line per group, entra-group-object-id=sonarqube-group-name. Empty means the values of the "
                + "groups claim are used as SonarQube group names. When set, a user's mapped SonarQube groups follow "
                + "Entra at every sign-in, and unmapped Entra groups are ignored.")
            .category(CATEGORY)
            .type(PropertyType.TEXT)
            .index(7)
            .build());
  }

  static String value(Configuration config, String key) {
    return config.get(key).map(String::trim).orElse("");
  }

  /** The configured login host, normalised; the public cloud when the setting is empty. */
  static String authority(Configuration config) {
    String raw = value(config, AUTHORITY);
    return raw.isEmpty() ? Authority.DEFAULT : Authority.parse(raw);
  }

  /** True when the switch is on and every value the code flow needs is present. */
  static boolean isUsable(Configuration config) {
    return config.getBoolean(ENABLED).orElse(false)
        && !value(config, TENANT_ID).isEmpty()
        && !value(config, CLIENT_ID).isEmpty()
        && !value(config, CLIENT_SECRET).isEmpty()
        && (value(config, AUTHORITY).isEmpty() || Authority.isValid(value(config, AUTHORITY)));
  }
}

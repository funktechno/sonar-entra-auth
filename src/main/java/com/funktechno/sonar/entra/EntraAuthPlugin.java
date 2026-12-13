package com.funktechno.sonar.entra;

import org.sonar.api.Plugin;

/** Entry point SonarQube loads. The Entra identity provider and its settings are registered here as they are added. */
public class EntraAuthPlugin implements Plugin {

  @Override
  public void define(Context context) {
    context.addExtensions(EntraSettings.definitions());
    context.addExtension(EntraIdentityProvider.class);
  }
}

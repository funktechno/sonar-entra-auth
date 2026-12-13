package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.sonar.api.Plugin;
import org.sonar.api.SonarEdition;
import org.sonar.api.SonarQubeSide;
import org.sonar.api.SonarRuntime;
import org.sonar.api.SonarProduct;
import org.sonar.api.utils.Version;

class EntraAuthPluginTest {

  @Test
  void pluginLoadsAgainstTheServerRuntime() {
    SonarRuntime runtime = new SonarRuntime() {
      @Override
      public Version getApiVersion() {
        return Version.create(14, 1);
      }

      @Override
      public SonarProduct getProduct() {
        return SonarProduct.SONARQUBE;
      }

      @Override
      public SonarQubeSide getSonarQubeSide() {
        return SonarQubeSide.SERVER;
      }

      @Override
      public SonarEdition getEdition() {
        return SonarEdition.COMMUNITY;
      }
    };
    Plugin.Context context = new Plugin.Context(runtime);

    new EntraAuthPlugin().define(context);

    assertAll(
        () -> assertNotNull(context.getExtensions()),
        () -> assertTrue(context.getExtensions().contains(EntraIdentityProvider.class)),
        () -> assertEquals(7, EntraSettings.definitions().size()));
  }
}

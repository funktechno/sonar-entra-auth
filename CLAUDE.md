# sonar-entra-auth

SonarQube plugin (Java 21, Maven) that adds "Log in with Microsoft" using Microsoft Entra ID / OpenID Connect.

- Build and test: `mvn -B verify` (Maven 3.9, JDK 21; in Docker: `maven:3.9-eclipse-temurin-21`, copy the tree to a scratch dir, never bind-mount the live one). The jar is `target/sonar-entra-auth-<version>.jar`.
- Target server: SonarQube 26.10 (plugin API `org.sonarsource.api.plugin:sonar-plugin-api` 14.x). Keep `sonar.plugin.api.version` in `pom.xml` in step with the server: 26.10 runs API 14.1.0.5543, and a jar that asks for a newer API (14.5 was tried) stops the server from starting. The callback and init contexts use SonarQube's own `org.sonar.api.server.http` types, not servlet ones; the test fixtures artifact has no `MapSettings`, so tests use small fakes.
- Version scripts: `scripts/version` (see `scripts/README.md`). `updateVersion` changes the tree; run `resetVersion` before committing.
- Work on `<owner>/<slug>` branches with merge commits. Releases: push an `X.Y.Z` tag and the Release workflow attaches the jar and its SHA-256 to a GitHub release.

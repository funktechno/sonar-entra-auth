# Local test SonarQube

A throwaway SonarQube 26.10 (Community Build image, embedded H2 database) on http://localhost:9100, to try Entra
sign-in before anything goes near the production server.

## Start and stop

```bash
docker compose -f local-test/docker-compose.yml up -d
docker compose -f local-test/docker-compose.yml down -v   # removes the containers and all data
```

```powershell
docker compose -f local-test/docker-compose.yml up -d
docker compose -f local-test/docker-compose.yml down -v
```

First sign-in is `admin` / `admin`; SonarQube asks for a new password. Keep it to this throwaway instance.

## Entra app registration (done by hand, in your own tenant)

1. Entra admin centre > App registrations > New registration. Name `sonarqube-local`, supported account types
   "this organizational directory only", redirect URI platform **Web**,
   `http://localhost:9100/oauth2/callback/entra`.
2. Certificates & secrets > New client secret. Copy the value once.
3. Note the Directory (tenant) id and the Application (client) id from the Overview page.
4. Use a test user for the sign-in, not an administrator.

The tenant id, client id and secret are typed into SonarQube's Administration > Configuration > General Settings > Microsoft Entra ID page, or
kept in a git-ignored file. They are never committed, put in the wiki, or pasted into chat.

## Plugin jar

Build with `mvn -B verify` (JDK 21 or the `maven:3.9-eclipse-temurin-21` image) and copy `target/sonar-entra-auth-*.jar`
into `extensions/plugins` of the container (`docker cp`), then restart it. A folder mounted over
`extensions/plugins` would hide the plugins SonarQube ships with, so the jar is copied in instead.

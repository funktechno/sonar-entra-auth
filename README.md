# sonar-entra-auth

A SonarQube plugin that lets people sign in with Microsoft Entra ID (Azure AD) through OpenID Connect.

Quality gate: [![Quality gate](https://sonarcloud.io/api/project_badges/measure?project=funktechno_sonar-entra-auth&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=funktechno_sonar-entra-auth)

Checked against a real Entra ID Free tenant: sign-in as guests (personal Microsoft accounts), and group claims mapped to
SonarQube groups with `groupMapping`, including project-level permissions. The whole flow is also tested against a local
mock server (`local-test/mock-idp`). Tested on SonarQube Community Build 26.10 only; not yet checked with member (work or
school) accounts, SonarQube Server, or a production install.

## What it does

- Adds a "Microsoft Entra ID" button to the SonarQube login page.
- One tenant only (the tenant id you configure). Sign-ins from other tenants are refused.
- Authorization code flow with PKCE (S256), a per-sign-in state and nonce, and a client secret.
- The id_token is checked for an RS256 signature against the tenant's published keys, issuer, audience, expiry, nonce and
  tenant id before anyone is signed in.
- The user's Entra object id (`oid`) is the stable identity, so renaming or re-mailing a user does not create a second
  SonarQube user.

Built against SonarQube plugin API 14.1.0.5543, the version SonarQube 26.10 Community Build ships. Other releases are
not tried; a server with an older plugin API refuses to start with a plugin that asks for a newer one.

The sign-in page then shows a "Log in with Microsoft Entra ID" button next to the normal credentials form:

![The SonarQube sign-in page with the Log in with Microsoft Entra ID button](docs/images/login-button.png)

## Install

1. Download `sonar-entra-auth-<version>.jar` from the [latest release](https://github.com/funktechno/sonar-entra-auth/releases/latest) (the `.sha256` next to it has its checksum).
2. Copy it to `<sonarqube>/extensions/plugins/` and restart SonarQube.
3. Check Administration > Marketplace > Installed lists "Microsoft Entra ID Authentication".

## Register the app in Entra

All of this is available on the free Entra ID tier.

1. Entra admin center > App registrations > New registration. Supported account types: this organizational directory only.
2. Redirect URI, platform Web: `<your SonarQube base URL>/oauth2/callback/entra`
   (for example `https://sonar.example.com/oauth2/callback/entra`).
3. Certificates & secrets > New client secret. Copy the secret value now; it is shown once.
4. Copy the Directory (tenant) ID and the Application (client) ID from the Overview page.

Set Administration > Configuration > General Settings > Server base URL to the same base URL, or the callback address
SonarQube builds will not match the one you registered.

## Configure SonarQube

Administration > Configuration > General Settings > Microsoft Entra ID (a category of its own in the list on the left;
SonarQube's Authentication page only shows its built-in SAML, GitHub, GitLab and Bitbucket tabs):

![The Microsoft Entra ID settings page in SonarQube (example values only)](docs/images/settings-page.png)

The screenshot uses placeholder ids; use the values from your own app registration.

| Setting | Key | Meaning |
|---|---|---|
| Enabled | `sonar.auth.entra.enabled` | Show the button. It only appears when the three values below are also set. |
| Directory (tenant) ID | `sonar.auth.entra.tenantId` | The tenant GUID. |
| Application (client) ID | `sonar.auth.entra.clientId` | The app registration's client id. |
| Client secret | `sonar.auth.entra.clientSecret.secured` | The secret value. Never returned by the settings API. |
| Allow users to sign up | `sonar.auth.entra.allowUsersToSignUp` | Create the SonarQube user on first sign-in (default on). Off means only existing users can sign in. |
| Group mapping | `sonar.auth.entra.groupMapping` | One line per group, `entra-group-object-id=sonarqube-group-name`. Empty: the groups claim values are used as group names. |
| Authority | `sonar.auth.entra.authority` | Leave empty for the public cloud. Set `https://login.microsoftonline.us` (Azure Government) or `https://login.partner.microsoftonline.cn` (Azure China). Plain `http` is accepted for `localhost`, `127.0.0.1` and `host.docker.internal` only, for testing against a local server. |

## Personal accounts

An invited personal Microsoft account signs in because the plugin always uses the tenant-specific address (it carries the tenant
id). Do not change the authority to a `common` or `consumers` address; Microsoft then refuses personal accounts that were
invited into the tenant (AADSTS500200).

## Groups

Entra puts group **object ids** (GUIDs) in the `groups` claim, and only if the app registration's Token configuration adds a
Security groups claim (available on the free tier; assigning groups to the app is not). What the plugin does with it:

- **No mapping set:** the claim values are used as SonarQube group names, so a SonarQube group has to be named with the GUID.
  If the token has no groups claim, the user's SonarQube groups are left as they are.
- **Mapping set** (`entra-group-object-id=sonarqube-group-name`, one per line): the user's mapped SonarQube groups follow Entra
  at every sign-in, including losing a group; unmapped Entra groups are ignored. No claim then means no mapped groups.
- **Too many groups:** when a user is in more groups than Entra puts in a token, it leaves the claim out and sends a pointer
  to the Graph API. The plugin treats that as "unknown" and leaves the user's groups untouched; it does not call Graph.
- A groups claim sets the user's whole group list for the provider, so groups assigned by hand in SonarQube to a user who
  signs in with Entra are replaced at their next sign-in (SonarQube's own `sonar-users` default stays).
- A SonarQube group has to exist for a name to match; names that do not exist are ignored.

Guest (B2B) users have no `email` claim by default. The plugin falls back to their `preferred_username`, which for a guest
looks like `name_gmail.com#EXT#@tenant.onmicrosoft.com`.

## Build

```bash
mvn -B verify
```

Java 21 and Maven 3.9. The jar is `target/sonar-entra-auth-<version>.jar`. Versions come from GitVersion; see
`scripts/README.md`.

## Try it locally

`local-test/` runs a throwaway SonarQube in Docker for trying a sign-in against your own tenant; see
`local-test/README.md`.

## Licence

GNU Lesser General Public License v3.0, the same as SonarQube and the other Sonar plugins we use. See `LICENSE`.

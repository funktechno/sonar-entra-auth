# Mock identity provider

A tiny stand-in for the Microsoft identity platform so the plugin's whole sign-in can be tried without a Microsoft
account. It serves one invented user (`mock.user@example.test`, no password) and nothing else. It is **not** Microsoft and
proves nothing about Microsoft's own pages; it proves the plugin's redirect, PKCE, token exchange, id_token checks, user
creation and group sync.

Node 18+ only, no packages to install. It binds to `127.0.0.1`, and a SonarQube container on Docker Desktop reaches it as
`host.docker.internal`.

## Run

```bash
node local-test/mock-idp/server.mjs
node local-test/mock-idp/selftest.mjs      # one full sign-in against the mock, 7 checks
```

```powershell
node local-test\mock-idp\server.mjs
node local-test\mock-idp\selftest.mjs
```

## Point the local SonarQube at it

Set these on the **local** instance (Administration > Authentication > Entra, or the settings API):

| Key | Value |
|---|---|
| `sonar.auth.entra.authority` | `http://host.docker.internal:9200` |
| `sonar.auth.entra.tenantId` | `11111111-1111-1111-1111-111111111111` |
| `sonar.auth.entra.clientId` | `22222222-2222-2222-2222-222222222222` |
| `sonar.auth.entra.clientSecret.secured` | `mock-secret` |
| `sonar.auth.entra.enabled` | `true` |

These are invented values, safe to keep in the repo. Put the real Entra values back from `local-test/.env.local` and clear
the authority when you are done. Then open `http://localhost:9100/sessions/init/entra`.

## Trying the failure cases

`/_mock/mode` changes what the next token contains (open it in a browser or `curl` it):

- `?groups=g1,g2` adds a `groups` claim; `?email=a@b.c` adds an `email` claim.
- `?nonce=wrong` puts a nonce in the token that the plugin did not send. The plugin must refuse the sign-in.
- `?aud=wrong` changes the audience. The plugin must refuse the sign-in.
- `?reset=1` puts everything back.

Settings: `PORT`, `MOCK_BIND`, `MOCK_TENANT`, `MOCK_CLIENT_ID`, `MOCK_CLIENT_SECRET`, `MOCK_ISSUER_BASE`,
`MOCK_REDIRECT_PREFIX`, `MOCK_REQUIRE_PKCE` (`0` accepts a client that sends no PKCE) environment variables.

It also serves `/<tenant>/v2.0/.well-known/openid-configuration`, so a generic OpenID Connect plugin can use
`<authority>/<tenant>/v2.0` as its issuer, and it accepts the client secret in the form or in a Basic header.

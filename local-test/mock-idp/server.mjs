// Mock Microsoft identity platform for trying the plugin without a Microsoft sign-in.
// Serves one invented test user on localhost only: /authorize, /token and the signing keys.
// Usage: node server.mjs   (PORT, MOCK_TENANT, MOCK_CLIENT_ID, MOCK_CLIENT_SECRET, MOCK_ISSUER_BASE, MOCK_REDIRECT_PREFIX)
import { createServer } from 'node:http';
import { createHash, generateKeyPairSync, randomBytes, sign } from 'node:crypto';

const PORT = Number(process.env.PORT ?? 9200);
const HOST = process.env.MOCK_BIND ?? '127.0.0.1';
const TENANT = process.env.MOCK_TENANT ?? '11111111-1111-1111-1111-111111111111';
const CLIENT_ID = process.env.MOCK_CLIENT_ID ?? '22222222-2222-2222-2222-222222222222';
const CLIENT_SECRET = process.env.MOCK_CLIENT_SECRET ?? 'mock-secret';
// The address the plugin is configured with as its authority; it ends up in the token's issuer.
const ISSUER_BASE = process.env.MOCK_ISSUER_BASE ?? `http://host.docker.internal:${PORT}`;
const REDIRECT_PREFIX = process.env.MOCK_REDIRECT_PREFIX ?? 'http://localhost:9100/oauth2/callback/entra';
// A generic OIDC client may not send PKCE; set MOCK_REQUIRE_PKCE=0 to accept that, the way a real provider's default does.
const REQUIRE_PKCE = (process.env.MOCK_REQUIRE_PKCE ?? '1') !== '0';

const { privateKey, publicKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
const KID = 'mock-key-1';
const jwk = { ...publicKey.export({ format: 'jwk' }), kid: KID, use: 'sig', alg: 'RS256' };

// What the next token will contain; changed through /_mock/mode to try the failure cases.
const mode = { groups: [], nonce: null, aud: null, user: 'mock.user@example.test', name: 'Mock Test User', email: null };
const codes = new Map();

const b64url = (buf) => Buffer.from(buf).toString('base64url');
const json = (res, status, body) => {
  res.writeHead(status, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' });
  res.end(JSON.stringify(body));
};
const html = (res, body) => {
  res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(body);
};
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);

function makeIdToken({ nonce }) {
  const now = Math.floor(Date.now() / 1000);
  const claims = {
    iss: `${ISSUER_BASE}/${TENANT}/v2.0`,
    aud: mode.aud ?? CLIENT_ID,
    tid: TENANT,
    sub: 'mock-subject-0001',
    oid: '00000000-0000-0000-0000-000000000001',
    iat: now,
    nbf: now,
    exp: now + 3600,
    ...((mode.nonce ?? nonce) ? { nonce: mode.nonce ?? nonce } : {}),
    name: mode.name,
    preferred_username: mode.user,
    ...(mode.email ? { email: mode.email } : {}),
    ...(mode.groups.length ? { groups: mode.groups } : {}),
  };
  const head = b64url(JSON.stringify({ alg: 'RS256', typ: 'JWT', kid: KID }));
  const body = b64url(JSON.stringify(claims));
  const sig = sign('RSA-SHA256', Buffer.from(`${head}.${body}`), privateKey);
  return `${head}.${body}.${b64url(sig)}`;
}

async function readForm(req) {
  const chunks = [];
  for await (const c of req) chunks.push(c);
  return new URLSearchParams(Buffer.concat(chunks).toString('utf8'));
}

function authorizePage(q) {
  const hidden = ['client_id', 'redirect_uri', 'state', 'nonce', 'code_challenge', 'code_challenge_method']
    .map((k) => `<input type="hidden" name="${k}" value="${esc(q.get(k) ?? '')}">`).join('');
  return `<!doctype html><title>Mock sign-in</title>
<body style="font-family:sans-serif;max-width:32rem;margin:3rem auto">
<h1>Mock identity provider</h1>
<p><b>Test only.</b> This is not Microsoft. It signs in an invented user, no password is asked or needed.</p>
<p>User: <code>${esc(mode.user)}</code>${mode.groups.length ? ` &middot; groups: <code>${esc(mode.groups.join(', '))}</code>` : ''}</p>
<form method="post" action="/${TENANT}/oauth2/v2.0/authorize">${hidden}
<button type="submit" style="font-size:1.1rem;padding:.5rem 1rem">Sign in as the mock test user</button></form></body>`;
}

const server = createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);
  const path = url.pathname;
  try {
    if (path === `/${TENANT}/v2.0/.well-known/openid-configuration` && req.method === 'GET') {
      const base = `${ISSUER_BASE}/${TENANT}`;
      return json(res, 200, {
        issuer: `${base}/v2.0`,
        authorization_endpoint: `${base}/oauth2/v2.0/authorize`,
        token_endpoint: `${base}/oauth2/v2.0/token`,
        jwks_uri: `${base}/discovery/v2.0/keys`,
        userinfo_endpoint: `${ISSUER_BASE}/oidc/userinfo`,
        response_types_supported: ['code', 'id_token', 'code id_token'],
        subject_types_supported: ['pairwise'],
        id_token_signing_alg_values_supported: ['RS256'],
        scopes_supported: ['openid', 'profile', 'email'],
        token_endpoint_auth_methods_supported: ['client_secret_post', 'client_secret_basic'],
        code_challenge_methods_supported: ['S256'],
        claims_supported: ['sub', 'iss', 'aud', 'exp', 'iat', 'name', 'preferred_username', 'oid', 'tid', 'email', 'groups'],
      });
    }
    if (path === '/oidc/userinfo' && req.method === 'GET') {
      // Shaped like Microsoft Graph's userinfo: sub, name, given_name, family_name (and email only when there is one).
      if (req.headers.authorization !== 'Bearer mock-access-token') return json(res, 401, { error: 'invalid_token' });
      return json(res, 200, {
        sub: 'mock-subject-0001', name: mode.name, given_name: 'Mock', family_name: 'User',
        ...(mode.email ? { email: mode.email } : {}),
      });
    }
    if (path === `/${TENANT}/discovery/v2.0/keys` && req.method === 'GET') {
      return json(res, 200, { keys: [jwk] });
    }
    if (path === `/${TENANT}/oauth2/v2.0/authorize` && req.method === 'GET') {
      const q = url.searchParams;
      if (q.get('client_id') !== CLIENT_ID || q.get('response_type') !== 'code'
          || (REQUIRE_PKCE && (q.get('code_challenge_method') !== 'S256' || !q.get('code_challenge'))) || !q.get('state')
          || !(q.get('redirect_uri') ?? '').startsWith(REDIRECT_PREFIX)) {
        return json(res, 400, { error: 'invalid_request' });
      }
      return html(res, authorizePage(q));
    }
    if (path === `/${TENANT}/oauth2/v2.0/authorize` && req.method === 'POST') {
      const q = await readForm(req);
      if (q.get('client_id') !== CLIENT_ID || !(q.get('redirect_uri') ?? '').startsWith(REDIRECT_PREFIX)) {
        return json(res, 400, { error: 'invalid_request' });
      }
      const code = randomBytes(24).toString('base64url');
      codes.set(code, {
        challenge: q.get('code_challenge'), nonce: q.get('nonce'), redirect: q.get('redirect_uri'),
        expires: Date.now() + 5 * 60_000,
      });
      const back = new URL(q.get('redirect_uri'));
      back.searchParams.set('code', code);
      back.searchParams.set('state', q.get('state'));
      res.writeHead(302, { Location: back.toString() });
      return res.end();
    }
    if (path === `/${TENANT}/oauth2/v2.0/token` && req.method === 'POST') {
      const f = await readForm(req);
      const entry = codes.get(f.get('code'));
      codes.delete(f.get('code')); // single use, as the real endpoint
      // PKCE is checked whenever the authorize request carried a challenge; REQUIRE_PKCE only decides if one is needed.
      const pkceOk = entry && (!entry.challenge
        ? !REQUIRE_PKCE
        : createHash('sha256').update(f.get('code_verifier') ?? '').digest('base64url') === entry.challenge);
      // The secret may come in the form (client_secret_post) or a Basic header (client_secret_basic).
      let clientId = f.get('client_id');
      let secret = f.get('client_secret');
      const basic = (req.headers.authorization ?? '').match(/^Basic (.+)$/i);
      if (basic) {
        const [id, ...rest] = Buffer.from(basic[1], 'base64').toString('utf8').split(':');
        clientId = decodeURIComponent(id);
        secret = decodeURIComponent(rest.join(':'));
      }
      if (f.get('grant_type') !== 'authorization_code' || clientId !== CLIENT_ID || secret !== CLIENT_SECRET) {
        return json(res, 401, { error: 'invalid_client' });
      }
      if (!entry || entry.expires < Date.now() || !pkceOk || entry.redirect !== f.get('redirect_uri')) {
        return json(res, 400, { error: 'invalid_grant', error_description: 'mock: code, PKCE verifier or redirect_uri wrong' });
      }
      return json(res, 200, {
        token_type: 'Bearer', expires_in: 3600, scope: 'openid profile email',
        access_token: 'mock-access-token', id_token: makeIdToken({ nonce: entry.nonce }),
      });
    }
    if (path === '/_mock/mode' && req.method === 'GET') {
      // e.g. /_mock/mode?groups=g1,g2  /_mock/mode?nonce=wrong  /_mock/mode?aud=wrong  /_mock/mode?reset=1
      const q = url.searchParams;
      if (q.get('reset')) Object.assign(mode, { groups: [], nonce: null, aud: null, email: null });
      if (q.has('groups')) mode.groups = q.get('groups').split(',').filter(Boolean);
      if (q.has('nonce')) mode.nonce = q.get('nonce') || null;
      if (q.has('aud')) mode.aud = q.get('aud') || null;
      if (q.has('email')) mode.email = q.get('email') || null;
      return json(res, 200, mode);
    }
    return json(res, 404, { error: 'not_found' });
  } catch (e) {
    return json(res, 500, { error: 'mock_failure', message: String(e.message) });
  }
});

server.listen(PORT, HOST, () => {
  console.log(`mock identity provider on http://${HOST}:${PORT} (tenant ${TENANT}, client ${CLIENT_ID})`);
});

// Runs one full sign-in against a running mock: authorize, approve, token exchange, signature check.
// Usage: node selftest.mjs [baseUrl]
import { createHash, createPublicKey, randomBytes, verify } from 'node:crypto';

const base = process.argv[2] ?? 'http://127.0.0.1:9200';
const tenant = '11111111-1111-1111-1111-111111111111';
const client = '22222222-2222-2222-2222-222222222222';
const redirect = 'http://localhost:9100/oauth2/callback/entra';
const verifier = randomBytes(32).toString('base64url');
const nonce = randomBytes(16).toString('base64url');
const state = randomBytes(8).toString('hex');
const check = (ok, what) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}`); if (!ok) process.exitCode = 1; };

const q = new URLSearchParams({
  client_id: client, response_type: 'code', redirect_uri: redirect, state, nonce,
  code_challenge: createHash('sha256').update(verifier).digest('base64url'), code_challenge_method: 'S256',
});
const page = await fetch(`${base}/${tenant}/oauth2/v2.0/authorize?${q}`);
check(page.status === 200, 'authorize page served');
const approve = await fetch(`${base}/${tenant}/oauth2/v2.0/authorize`, {
  method: 'POST', redirect: 'manual', body: q, headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
});
const back = new URL(approve.headers.get('location'));
check(back.searchParams.get('state') === state && back.origin + back.pathname === redirect, 'redirected back with the state');
const form = (code, ver) => new URLSearchParams({
  grant_type: 'authorization_code', client_id: client, client_secret: 'mock-secret', code,
  code_verifier: ver, redirect_uri: redirect,
});
const post = (body) => fetch(`${base}/${tenant}/oauth2/v2.0/token`, { method: 'POST', body, headers: { 'Content-Type': 'application/x-www-form-urlencoded' } });
const token = await (await post(form(back.searchParams.get('code'), verifier))).json();
check(typeof token.id_token === 'string', 'token endpoint returned an id_token');
const [h, p, s] = token.id_token.split('.');
const { keys } = await (await fetch(`${base}/${tenant}/discovery/v2.0/keys`)).json();
const pub = createPublicKey({ key: keys[0], format: 'jwk' });
check(verify('RSA-SHA256', Buffer.from(`${h}.${p}`), pub, Buffer.from(s, 'base64url')), 'signature verifies with the served key');
const claims = JSON.parse(Buffer.from(p, 'base64url').toString());
check(claims.nonce === nonce && claims.aud === client && claims.tid === tenant, 'nonce, audience and tenant are right');
const replay = await post(form(back.searchParams.get('code'), verifier));
check(replay.status === 400, 'the code cannot be used twice');
// a fresh code, used with a wrong verifier
const approve2 = await fetch(`${base}/${tenant}/oauth2/v2.0/authorize`, { method: 'POST', redirect: 'manual', body: q, headers: { 'Content-Type': 'application/x-www-form-urlencoded' } });
const code2 = new URL(approve2.headers.get('location')).searchParams.get('code');
check((await post(form(code2, 'not-the-verifier'))).status === 400, 'a wrong PKCE verifier is refused');

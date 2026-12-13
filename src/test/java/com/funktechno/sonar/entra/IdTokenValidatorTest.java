package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class IdTokenValidatorTest {

  private static final String TENANT = "11111111-1111-1111-1111-111111111111";
  private static final String CLIENT = "22222222-2222-2222-2222-222222222222";
  private static final String NONCE = "the-nonce";

  private static RSAKey signingKey;
  private static IdTokenValidator validator;

  @BeforeAll
  static void keys() throws JOSEException {
    signingKey = new RSAKeyGenerator(2048).keyID("k1").generate();
    validator = new IdTokenValidator(new ImmutableJWKSet<>(new JWKSet(signingKey.toPublicJWK())), Authority.DEFAULT);
  }

  private static JWTClaimsSet.Builder good() {
    Instant now = Instant.now();
    return new JWTClaimsSet.Builder()
        .issuer(IdTokenValidator.issuerFor(Authority.DEFAULT, TENANT))
        .audience(CLIENT)
        .subject("sub-1")
        .issueTime(Date.from(now))
        .expirationTime(Date.from(now.plusSeconds(600)))
        .claim("oid", "oid-1")
        .claim("tid", TENANT)
        .claim("nonce", NONCE)
        .claim("name", "Test User")
        .claim("preferred_username", "test_gmail.com#EXT#@tenant.onmicrosoft.com");
  }

  private static String sign(JWTClaimsSet claims, RSAKey key) throws JOSEException {
    SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k1").build(), claims);
    jwt.sign(new RSASSASigner(key));
    return jwt.serialize();
  }

  private static void assertRefused(JWTClaimsSet claims) throws JOSEException {
    String token = sign(claims, signingKey);
    assertThrows(EntraSignInException.class, () -> validator.validate(token, TENANT, CLIENT, NONCE));
  }

  @Test
  void aGoodTokenYieldsTheIdentityAndFallsBackToTheUsernameForEmail() throws JOSEException {
    EntraIdentity id = validator.validate(sign(good().claim("groups", List.of("g1", "g2")).build(), signingKey),
        TENANT, CLIENT, NONCE);

    assertAll(
        () -> assertEquals("oid-1", id.objectId()),
        () -> assertEquals("Test User", id.displayName()),
        () -> assertEquals("test_gmail.com#EXT#@tenant.onmicrosoft.com", id.email()),
        () -> assertEquals(List.of("g1", "g2"), id.groups()));
  }

  @Test
  void aGroupsOverageIsReportedNotTreatedAsNoGroups() throws JOSEException {
    EntraIdentity id = validator.validate(
        sign(good().claim("_claim_names", java.util.Map.of("groups", "src1")).build(), signingKey),
        TENANT, CLIENT, NONCE);

    assertAll(
        () -> assertTrue(id.groupsOverage()),
        () -> assertEquals(List.of(), id.groups()));
  }

  @Test
  void anEmailClaimWinsOverTheUsername() throws JOSEException {
    EntraIdentity id = validator.validate(sign(good().claim("email", "a@b.c").build(), signingKey),
        TENANT, CLIENT, NONCE);

    assertEquals("a@b.c", id.email());
  }

  @Test
  void wrongIssuerAudienceNonceOrTenantAreRefused() throws JOSEException {
    assertAll(
        () -> assertRefused(good().issuer("https://evil.example/v2.0").build()),
        () -> assertRefused(good().audience("someone-else").build()),
        () -> assertRefused(good().claim("nonce", "other").build()),
        () -> assertRefused(good().claim("tid", "another-tenant").build()));
  }

  @Test
  void anExpiredTokenIsRefused() throws JOSEException {
    Instant now = Instant.now();

    assertRefused(good().issueTime(Date.from(now.minusSeconds(900)))
        .expirationTime(Date.from(now.minusSeconds(300))).build());
  }

  @Test
  void aMissingOidIsRefused() throws JOSEException {
    assertRefused(good().claim("oid", null).build());
  }

  @Test
  void aTokenSignedWithAnotherKeyIsRefused() throws JOSEException {
    RSAKey attacker = new RSAKeyGenerator(2048).keyID("k1").generate();
    String token = sign(good().build(), attacker);

    assertThrows(EntraSignInException.class, () -> validator.validate(token, TENANT, CLIENT, NONCE));
  }

  @Test
  void anUnsignedTokenIsRefused() {
    String header = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes());
    String payload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(good().build().toString().getBytes());

    assertThrows(EntraSignInException.class,
        () -> validator.validate(header + "." + payload + ".", TENANT, CLIENT, NONCE));
  }
}

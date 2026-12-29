package com.funktechno.sonar.entra;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.BadJWTException;
import com.nimbusds.jwt.proc.DefaultJWTClaimsVerifier;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.text.ParseException;
import java.util.List;
import java.util.Set;

/**
 * Checks an Entra id_token the way the OpenID Connect core spec asks: RS256 signature against the tenant's keys,
 * issuer, audience, expiry, nonce and tenant. Anything that does not match is refused.
 *
 * <p>One instance serves every sign-in, so it is safe to call from many threads: each call builds its own processor,
 * because the claims verifier carries that sign-in's nonce. Only the key selector is shared, which keeps the cache of
 * the tenant's signing keys.
 */
class IdTokenValidator {

  private static final int CLOCK_SKEW_SECONDS = 60;

  /** Accepts only RS256, so a token that claims "none" or an HMAC algorithm cannot get past it. */
  private final JWSVerificationKeySelector<SecurityContext> keySelector;
  private final String authority;

  IdTokenValidator(JWKSource<SecurityContext> keys, String authority) {
    this.authority = authority;
    keySelector = new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, keys);
  }

  static String issuerFor(String authority, String tenantId) {
    return authority + "/" + tenantId + "/v2.0";
  }

  static String keysUrlFor(String authority, String tenantId) {
    return authority + "/" + tenantId + "/discovery/v2.0/keys";
  }

  EntraIdentity validate(String idToken, String tenantId, String clientId, String nonce) {
    JWTClaimsSet claims;
    try {
      DefaultJWTClaimsVerifier<SecurityContext> verifier = new DefaultJWTClaimsVerifier<>(
          Set.of(clientId),
          new JWTClaimsSet.Builder()
              .issuer(issuerFor(authority, tenantId))
              .claim("nonce", nonce)
              .claim("tid", tenantId)
              .build(),
          Set.of("sub", "oid", "iat", "exp", "iss", "aud", "nonce"),
          Set.of());
      verifier.setMaxClockSkew(CLOCK_SKEW_SECONDS);
      DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
      processor.setJWSKeySelector(keySelector);
      processor.setJWTClaimsSetVerifier(verifier);
      claims = processor.process(idToken, null);
    } catch (ParseException | BadJOSEException | JOSEException e) {
      throw new EntraSignInException("The Microsoft id_token was not accepted: " + e.getMessage(), e);
    }
    return toIdentity(claims);
  }

  private static EntraIdentity toIdentity(JWTClaimsSet claims) {
    try {
      String preferred = claims.getStringClaim("preferred_username");
      String email = claims.getStringClaim("email");
      List<String> groups = claims.getStringListClaim("groups");
      Object claimNames = claims.getClaim("_claim_names");
      boolean overage = claimNames instanceof java.util.Map<?, ?> names && names.containsKey("groups");
      return new EntraIdentity(
          claims.getStringClaim("oid"),
          claims.getStringClaim("name"),
          email != null ? email : preferred,
          preferred,
          groups == null ? List.of() : groups,
          overage);
    } catch (ParseException e) {
      throw new EntraSignInException("The Microsoft id_token has a claim of the wrong type.", e);
    }
  }
}

package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AuthorizationRequestTest {

  @Test
  void challengeMatchesTheRfc7636Example() {
    String verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";

    assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", Pkce.challengeFor(verifier));
  }

  @Test
  void tokensAreLongEnoughAndDifferEveryTime() {
    String first = Pkce.randomToken();

    assertAll(
        () -> assertEquals(43, first.length()),
        () -> assertNotEquals(first, Pkce.randomToken()));
  }

  @Test
  void authorizeUrlCarriesEveryParameterTheFlowNeeds() {
    String url = AuthorizationRequest.build(Authority.DEFAULT, "tenant-guid", "client-guid",
        "http://localhost:9100/oauth2/callback/entra", "st ate", "non/ce", "chal");

    assertAll(
        () -> assertTrue(url.startsWith("https://login.microsoftonline.com/tenant-guid/oauth2/v2.0/authorize?")),
        () -> assertTrue(url.contains("client_id=client-guid")),
        () -> assertTrue(url.contains("response_type=code")),
        () -> assertTrue(url.contains("redirect_uri=http%3A%2F%2Flocalhost%3A9100%2Foauth2%2Fcallback%2Fentra")),
        () -> assertTrue(url.contains("scope=openid+profile+email")),
        () -> assertTrue(url.contains("state=st+ate")),
        () -> assertTrue(url.contains("nonce=non%2Fce")),
        () -> assertTrue(url.contains("code_challenge=chal")),
        () -> assertTrue(url.contains("code_challenge_method=S256")));
  }

  @Test
  void aTenantWithOddCharactersCannotChangeThePath() {
    String url = AuthorizationRequest.authorizeUrl(Authority.DEFAULT, "a/../b?x=1");

    assertEquals("https://login.microsoftonline.com/a%2F..%2Fb%3Fx%3D1/oauth2/v2.0/authorize", url);
  }
}

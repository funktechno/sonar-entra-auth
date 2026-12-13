package com.funktechno.sonar.entra;

import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import java.net.URI;
import java.util.Arrays;
import org.sonar.api.config.Configuration;
import org.sonar.api.server.authentication.Display;
import org.sonar.api.server.authentication.OAuth2IdentityProvider;
import org.sonar.api.server.authentication.UnauthorizedException;
import org.sonar.api.server.http.Cookie;
import org.sonar.api.server.http.HttpRequest;
import org.sonar.api.server.http.HttpResponse;

/**
 * The "Sign in with Microsoft" entry on the SonarQube login page. This is the M1 spike: it registers and
 * shows up, but the code flow is not wired yet, so the callback never signs anyone in.
 */
public class EntraIdentityProvider implements OAuth2IdentityProvider {

  static final String KEY = "entra";
  static final String FLOW_COOKIE = "entra-flow";

  private final Configuration config;
  private final TokenClient tokenClient = new TokenClient();
  private IdTokenValidator validator;
  private String validatorTenant;

  public EntraIdentityProvider(Configuration config) {
    this.config = config;
  }

  @Override
  public String getKey() {
    return KEY;
  }

  @Override
  public String getName() {
    return "Microsoft Entra ID";
  }

  @Override
  public Display getDisplay() {
    return Display.builder()
        .setIconPath("/static/entraauth/microsoft.svg")
        .setBackgroundColor("#2F2F2F")
        .build();
  }

  @Override
  public boolean isEnabled() {
    return EntraSettings.isUsable(config);
  }

  @Override
  public boolean allowsUsersToSignUp() {
    return config.getBoolean(EntraSettings.ALLOW_SIGN_UP).orElse(true);
  }

  @Override
  public void init(InitContext context) {
    String state = context.generateCsrfState();
    String verifier = Pkce.randomToken();
    String nonce = Pkce.randomToken();
    // The verifier and nonce are needed again when Microsoft sends the browser back, so they ride in a short-lived
    // HttpOnly cookie scoped to the callback path. Lax is enough: the return is a top-level GET.
    String callbackUrl = context.getCallbackUrl();
    String secure = callbackUrl.startsWith("https://") ? "; Secure" : "";
    context.getHttpResponse().addHeader("Set-Cookie", FLOW_COOKIE + "=" + verifier + "." + nonce
        + "; Path=" + callbackPath(callbackUrl) + "; Max-Age=600; HttpOnly; SameSite=Lax" + secure);
    context.redirectTo(AuthorizationRequest.build(
        EntraSettings.authority(config),
        EntraSettings.value(config, EntraSettings.TENANT_ID),
        EntraSettings.value(config, EntraSettings.CLIENT_ID),
        callbackUrl, state, nonce, Pkce.challengeFor(verifier)));
  }

  @Override
  public void callback(CallbackContext context) {
    // The state check comes first: nothing from the request is touched before it matches this browser's session.
    context.verifyCsrfState();
    HttpRequest request = context.getHttpRequest();
    HttpResponse response = context.getHttpResponse();
    String flow = flowCookie(request);
    response.addHeader("Set-Cookie", FLOW_COOKIE + "=; Path=" + callbackPath(context.getCallbackUrl())
        + "; Max-Age=0; HttpOnly; SameSite=Lax");
    try {
      if (request.getParameter("error") != null) {
        throw new EntraSignInException("Microsoft refused the sign-in: " + request.getParameter("error"));
      }
      String code = request.getParameter("code");
      int dot = flow == null ? -1 : flow.indexOf('.');
      if (code == null || code.isBlank() || dot < 0) {
        throw new EntraSignInException("The sign-in did not start here or has expired. Try again.");
      }
      String authority = EntraSettings.authority(config);
      String tenant = EntraSettings.value(config, EntraSettings.TENANT_ID);
      String client = EntraSettings.value(config, EntraSettings.CLIENT_ID);
      String idToken = tokenClient.exchange(AuthorizationRequest.tokenUrl(authority, tenant), client,
          EntraSettings.value(config, EntraSettings.CLIENT_SECRET), code, flow.substring(0, dot),
          context.getCallbackUrl());
      EntraIdentity identity = validatorFor(authority, tenant).validate(idToken, tenant, client, flow.substring(dot + 1));
      context.authenticate(IdentityMapper.toUserIdentity(identity,
          GroupMapping.parse(EntraSettings.value(config, EntraSettings.GROUP_MAPPING))));
      context.redirectToRequestedPage();
    } catch (EntraSignInException e) {
      throw new UnauthorizedException(e.getMessage());
    }
  }

  private static String flowCookie(HttpRequest request) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return null;
    }
    return Arrays.stream(cookies).filter(c -> FLOW_COOKIE.equals(c.getName())).map(Cookie::getValue).findFirst()
        .orElse(null);
  }

  private synchronized IdTokenValidator validatorFor(String authority, String tenant) {
    String cacheKey = authority + "|" + tenant;
    if (validator == null || !cacheKey.equals(validatorTenant)) {
      try {
        validator = new IdTokenValidator(
            JWKSourceBuilder.create(URI.create(IdTokenValidator.keysUrlFor(authority, tenant)).toURL()).build(),
            authority);
      } catch (java.net.MalformedURLException e) {
        throw new EntraSignInException("The tenant id does not make a valid key address.", e);
      }
      validatorTenant = cacheKey;
    }
    return validator;
  }

  static String callbackPath(String callbackUrl) {
    return URI.create(callbackUrl).getPath();
  }
}

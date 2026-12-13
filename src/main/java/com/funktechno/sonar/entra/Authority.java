package com.funktechno.sonar.entra;

import java.net.URI;
import java.util.Set;

/**
 * The login host the plugin talks to: Microsoft's public cloud by default, or a national cloud (login.microsoftonline.us,
 * login.partner.microsoftonline.cn) or a local test server. A plain-http address is accepted for loopback hosts only,
 * so a typo cannot send the client secret over the network in the clear.
 */
final class Authority {

  static final String DEFAULT = "https://login.microsoftonline.com";
  private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "host.docker.internal");

  private Authority() {
  }

  /** Returns the address without a trailing slash, or throws when it is not an acceptable login host. */
  static String parse(String raw) {
    URI uri;
    try {
      uri = URI.create(raw.trim());
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("The authority is not a valid address.", e);
    }
    String host = uri.getHost();
    String path = uri.getRawPath() == null ? "" : uri.getRawPath();
    if (host == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
        || !(path.isEmpty() || "/".equals(path))) {
      throw new IllegalArgumentException("The authority must be a bare scheme and host, such as " + DEFAULT);
    }
    boolean https = "https".equalsIgnoreCase(uri.getScheme());
    boolean loopbackHttp = "http".equalsIgnoreCase(uri.getScheme()) && LOOPBACK_HOSTS.contains(host.toLowerCase());
    if (!https && !loopbackHttp) {
      throw new IllegalArgumentException("The authority must use https (http is allowed for localhost only).");
    }
    String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
    return uri.getScheme().toLowerCase() + "://" + host.toLowerCase() + port;
  }

  static boolean isValid(String raw) {
    try {
      parse(raw);
      return true;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }
}

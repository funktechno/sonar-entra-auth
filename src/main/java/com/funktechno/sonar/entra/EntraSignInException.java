package com.funktechno.sonar.entra;

/** A sign-in that Entra or the plugin refused. The message is safe to show on the login page. */
public class EntraSignInException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public EntraSignInException(String message) {
    super(message);
  }

  public EntraSignInException(String message, Throwable cause) {
    super(message, cause);
  }
}

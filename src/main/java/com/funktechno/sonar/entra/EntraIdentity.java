package com.funktechno.sonar.entra;

import java.util.List;

/**
 * What the id_token says about the person who signed in, once it has been verified. {@code groupsOverage} is set when Entra
 * left the groups out because the user is in too many (it sends a pointer to the Graph API instead), so the list is unknown
 * rather than empty.
 */
record EntraIdentity(String objectId, String displayName, String email, String preferredUsername,
    List<String> groups, boolean groupsOverage) {

  EntraIdentity(String objectId, String displayName, String email, String preferredUsername, List<String> groups) {
    this(objectId, displayName, email, preferredUsername, groups, false);
  }
}

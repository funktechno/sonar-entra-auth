package com.funktechno.sonar.entra;

import java.util.HashSet;
import org.sonar.api.server.authentication.UserIdentity;

/** Turns a verified Entra identity into the SonarQube user it signs in as. */
final class IdentityMapper {

  private IdentityMapper() {
  }

  /**
   * The object id is the stable key: a renamed or re-mailed user stays the same SonarQube user. Without a mapping,
   * groups are set only when the token carries a groups claim, so a tenant that sends none (Entra Free cannot assign
   * groups to an app) never wipes the memberships an admin maintains by hand in SonarQube. With a mapping, the mapped
   * groups follow Entra exactly. A groups overage (too many groups to fit in the token) leaves the groups untouched.
   */
  static UserIdentity toUserIdentity(EntraIdentity identity, GroupMapping mapping) {
    String login = identity.preferredUsername() != null ? identity.preferredUsername() : identity.objectId();
    UserIdentity.Builder builder = UserIdentity.builder()
        .setProviderId(identity.objectId())
        .setProviderLogin(login)
        .setName(identity.displayName() != null ? identity.displayName() : login)
        .setEmail(identity.email());
    if (identity.groupsOverage()) {
      // Entra sent a pointer instead of the list: the groups are unknown, so leave the user's groups as they are.
    } else if (!mapping.isEmpty()) {
      // With a mapping, Entra decides the mapped groups, including taking them away: no claim means no mapped groups.
      builder.setGroups(mapping.apply(identity.groups()));
    } else if (!identity.groups().isEmpty()) {
      builder.setGroups(new HashSet<>(identity.groups()));
    }
    return builder.build();
  }
}

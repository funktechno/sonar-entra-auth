package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.sonar.api.server.authentication.UserIdentity;

class IdentityMapperTest {

  @Test
  void usesTheObjectIdAsTheStableProviderId() {
    UserIdentity user = IdentityMapper.toUserIdentity(
        new EntraIdentity("oid-1", "Test User", "a@b.c", "upn@tenant", List.of()), GroupMapping.NONE);

    assertAll(
        () -> assertEquals("oid-1", user.getProviderId()),
        () -> assertEquals("upn@tenant", user.getProviderLogin()),
        () -> assertEquals("Test User", user.getName()),
        () -> assertEquals("a@b.c", user.getEmail()));
  }

  @Test
  void noGroupsClaimLeavesGroupsAloneAndAClaimSetsThem() {
    UserIdentity without = IdentityMapper.toUserIdentity(new EntraIdentity("o", "n", "e", "u", List.of()), GroupMapping.NONE);
    UserIdentity with = IdentityMapper.toUserIdentity(new EntraIdentity("o", "n", "e", "u", List.of("g1", "g2")), GroupMapping.NONE);

    assertAll(
        () -> assertFalse(without.shouldSyncGroups(), "no claim and no mapping: groups are left alone"),
        () -> assertTrue(with.shouldSyncGroups()),
        () -> assertEquals(Set.of("g1", "g2"), with.getGroups()));
  }

  @Test
  void fallsBackToTheObjectIdWhenThereIsNoUsernameOrName() {
    UserIdentity user = IdentityMapper.toUserIdentity(new EntraIdentity("oid-9", null, null, null, List.of()), GroupMapping.NONE);

    assertAll(
        () -> assertEquals("oid-9", user.getProviderLogin()),
        () -> assertEquals("oid-9", user.getName()));
  }
}

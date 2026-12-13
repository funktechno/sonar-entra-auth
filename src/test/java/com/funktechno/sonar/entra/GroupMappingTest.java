package com.funktechno.sonar.entra;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.sonar.api.server.authentication.UserIdentity;

class GroupMappingTest {

  private static final String TEXT = """
      # admins of the platform
      AAAA-1111 = sonar-admins
      bbbb-2222=sonar-readers

      broken line without equals
      =no-id
      cccc-3333=
      """;

  @Test
  void parsesLinesAndIgnoresCommentsAndBrokenOnes() {
    GroupMapping mapping = GroupMapping.parse(TEXT);

    assertAll(
        () -> assertEquals(Set.of("sonar-admins", "sonar-readers"),
            mapping.apply(List.of("aaaa-1111", "BBBB-2222", "cccc-3333", "unmapped"))),
        () -> assertTrue(GroupMapping.parse("").isEmpty()),
        () -> assertTrue(GroupMapping.parse("# only a comment\n\n").isEmpty()));
  }

  @Test
  void withoutAMappingTheClaimValuesAreTheGroupNames() {
    UserIdentity user = IdentityMapper.toUserIdentity(
        new EntraIdentity("o", "n", "e", "u", List.of("g1")), GroupMapping.NONE);

    assertEquals(Set.of("g1"), user.getGroups());
  }

  @Test
  void withAMappingTheMappedGroupsFollowEntraIncludingNoGroupsAtAll() {
    GroupMapping mapping = GroupMapping.parse(TEXT);

    UserIdentity inOne = IdentityMapper.toUserIdentity(
        new EntraIdentity("o", "n", "e", "u", List.of("AAAA-1111", "other")), mapping);
    UserIdentity inNone = IdentityMapper.toUserIdentity(
        new EntraIdentity("o", "n", "e", "u", List.of()), mapping);

    assertAll(
        () -> assertEquals(Set.of("sonar-admins"), inOne.getGroups()),
        () -> assertTrue(inNone.shouldSyncGroups(), "no claim with a mapping revokes the mapped groups"),
        () -> assertEquals(Set.of(), inNone.getGroups()));
  }

  @Test
  void aGroupsOverageLeavesTheGroupsUntouchedEvenWithAMapping() {
    EntraIdentity overage = new EntraIdentity("o", "n", "e", "u", List.of(), true);

    UserIdentity user = IdentityMapper.toUserIdentity(overage, GroupMapping.parse(TEXT));

    assertFalse(user.shouldSyncGroups(), "groups must be left as they are");
  }
}

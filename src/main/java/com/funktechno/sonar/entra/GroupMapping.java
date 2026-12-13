package com.funktechno.sonar.entra;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Maps the group object ids Entra puts in the groups claim to SonarQube group names. One mapping per line,
 * {@code entra-group-id=sonarqube-group-name}; blank lines, lines starting with '#' and lines without both parts are ignored.
 * Ids compare case-insensitively, since a GUID can be written either way.
 */
final class GroupMapping {

  static final GroupMapping NONE = new GroupMapping(Map.of());

  private final Map<String, String> byEntraId;

  private GroupMapping(Map<String, String> byEntraId) {
    this.byEntraId = byEntraId;
  }

  static GroupMapping parse(String text) {
    Map<String, String> map = new HashMap<>();
    for (String line : text.split("\\R")) {
      String trimmed = line.trim();
      int eq = trimmed.indexOf('=');
      if (trimmed.isEmpty() || trimmed.startsWith("#") || eq <= 0) {
        continue;
      }
      String id = trimmed.substring(0, eq).trim().toLowerCase(Locale.ROOT);
      String name = trimmed.substring(eq + 1).trim();
      if (!id.isEmpty() && !name.isEmpty()) {
        map.put(id, name);
      }
    }
    return map.isEmpty() ? NONE : new GroupMapping(map);
  }

  boolean isEmpty() {
    return byEntraId.isEmpty();
  }

  /** The SonarQube groups for the ids in the claim; ids that are not mapped are dropped. */
  Set<String> apply(List<String> claimGroups) {
    Set<String> result = new LinkedHashSet<>();
    for (String id : claimGroups) {
      String name = byEntraId.get(id.toLowerCase(Locale.ROOT));
      if (name != null) {
        result.add(name);
      }
    }
    return result;
  }
}

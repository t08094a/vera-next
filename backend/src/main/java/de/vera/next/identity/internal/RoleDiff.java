package de.vera.next.identity.internal;

import de.vera.next.identity.AccountRole;
import java.util.EnumSet;
import java.util.Set;

/** Difference of two sets of roles, safe for empty sets (code review of 2026-12-04, finding 6). */
public final class RoleDiff {

  /** Not instantiable; static helpers only. */
  private RoleDiff() {}

  /**
   * Returns the roles in {@code after} that are not in {@code before}.
   *
   * @param before the roles before
   * @param after the roles after
   * @return the added roles
   */
  public static Set<AccountRole> added(Set<AccountRole> before, Set<AccountRole> after) {
    Set<AccountRole> added = EnumSet.noneOf(AccountRole.class);
    added.addAll(after);
    added.removeAll(before);
    return added;
  }
}

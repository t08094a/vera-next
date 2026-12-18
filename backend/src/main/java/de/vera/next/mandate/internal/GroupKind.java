package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import org.jspecify.annotations.Nullable;

/**
 * Kind of a position group (spec 015 FR-002, research R2): rooms under the household contents,
 * stables under the dead stock, and the free kind {@link #GENERAL} under every sum with positions.
 *
 * <p>{@link #HOUSEHOLD_MISC} and {@link #HOUSEHOLD_NON_OWNER} are the standard groups every
 * building has (spec 016 FR-001, research R2); only the server creates them, with their fixed name.
 */
public enum GroupKind {
  /** Living room. */
  LIVING_ROOM(GroupKind.HOUSEHOLD),
  /** Dining room. */
  DINING_ROOM(GroupKind.HOUSEHOLD),
  /** Kitchen. */
  KITCHEN(GroupKind.HOUSEHOLD),
  /** Bedroom. */
  BEDROOM(GroupKind.HOUSEHOLD),
  /** Children's room. */
  CHILDRENS_ROOM(GroupKind.HOUSEHOLD),
  /** Youth room (Jugendzimmer). */
  YOUTH_ROOM(GroupKind.HOUSEHOLD),
  /** Guest room (Fremdenzimmer). */
  GUEST_ROOM(GroupKind.HOUSEHOLD),
  /** Sewing and ironing room (Näh- und Bügelzimmer). */
  SEWING_ROOM(GroupKind.HOUSEHOLD),
  /** Bathroom and toilet. */
  BATHROOM(GroupKind.HOUSEHOLD),
  /** Hallway. */
  HALLWAY(GroupKind.HOUSEHOLD),
  /** Study. */
  STUDY(GroupKind.HOUSEHOLD),
  /** Cellar. */
  CELLAR(GroupKind.HOUSEHOLD),
  /** Attic. */
  ATTIC(GroupKind.HOUSEHOLD),
  /** Garage. */
  GARAGE(GroupKind.HOUSEHOLD),
  /** Any other room. */
  OTHER_ROOM(GroupKind.HOUSEHOLD),
  /** Cattle stable. */
  CATTLE_STABLE(GroupKind.DEAD_STOCK),
  /** Pig stable. */
  PIG_STABLE(GroupKind.DEAD_STOCK),
  /** Any other stable. */
  OTHER_STABLE(GroupKind.DEAD_STOCK),
  /** A free group under any sum with positions. */
  GENERAL(null),
  /** Standard group „Sonstiges häusliches Inventar“ of a building (016). */
  HOUSEHOLD_MISC(GroupKind.HOUSEHOLD, "Sonstiges häusliches Inventar"),
  /** Standard group „Nicht Hauseigent. o. häusliches Inventar“ of a building (016). */
  HOUSEHOLD_NON_OWNER(GroupKind.HOUSEHOLD, "Nicht Hauseigent. o. häusliches Inventar");

  private static final String HOUSEHOLD = "householdContents";
  private static final String DEAD_STOCK = "deadStock";

  private final @Nullable String insuredSum;
  private final @Nullable String standardName;

  /**
   * Creates a kind that the user chooses.
   *
   * @param insuredSum the only sum the kind belongs to, or null for every sum with positions
   */
  GroupKind(@Nullable String insuredSum) {
    this(insuredSum, null);
  }

  /**
   * Creates a kind.
   *
   * @param insuredSum the only sum the kind belongs to, or null for every sum with positions
   * @param standardName the fixed name of a standard group, or null for kinds the user chooses
   */
  GroupKind(@Nullable String insuredSum, @Nullable String standardName) {
    this.insuredSum = insuredSum;
    this.standardName = standardName;
  }

  /**
   * Whether this is the kind of a standard group, which only the server creates (016 FR-001,
   * FR-003).
   *
   * @return true for {@link #HOUSEHOLD_MISC} and {@link #HOUSEHOLD_NON_OWNER}
   */
  public boolean isStandard() {
    return standardName != null;
  }

  /**
   * The fixed name of a standard group (016 Clarifications 2026-12-18).
   *
   * @return the name
   * @throws IllegalStateException if the kind is not a standard kind
   */
  public String standardName() {
    if (standardName == null) {
      throw new IllegalStateException("Not a standard kind");
    }
    return standardName;
  }

  /**
   * Whether a sum can have groups at all: every sum with positions, not the single values (012).
   *
   * @param insuredSum the field name of the sum
   * @return true if groups are allowed
   */
  public static boolean groupsAllowed(String insuredSum) {
    return InsuredSums.FIELDS.contains(insuredSum)
        && !InsuredSums.SINGLE_VALUES.contains(insuredSum);
  }

  /**
   * Whether the kind can be used under a sum.
   *
   * @param sum the field name of the sum
   * @return true if allowed
   */
  public boolean allowedFor(String sum) {
    return insuredSum == null ? groupsAllowed(sum) : insuredSum.equals(sum);
  }
}

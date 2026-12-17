package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import org.jspecify.annotations.Nullable;

/**
 * Kind of a position group (spec 015 FR-002, research R2): rooms under the household contents,
 * stables under the dead stock, and the free kind {@link #GENERAL} under every sum with positions.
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
  GENERAL(null);

  private static final String HOUSEHOLD = "householdContents";
  private static final String DEAD_STOCK = "deadStock";

  private final @Nullable String insuredSum;

  /**
   * Creates a kind.
   *
   * @param insuredSum the only sum the kind belongs to, or null for every sum with positions
   */
  GroupKind(@Nullable String insuredSum) {
    this.insuredSum = insuredSum;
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

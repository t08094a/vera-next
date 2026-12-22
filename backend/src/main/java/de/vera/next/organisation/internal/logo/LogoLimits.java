package de.vera.next.organisation.internal.logo;

/**
 * Fixed technical protection limits of logos (022 FR-006, Jochen 2026-12-22): not maintained by
 * administrators, so that a taken-over administrator account cannot switch them off. Documented in
 * docs/operations/security-inventory.md.
 */
public final class LogoLimits {

  /** Fewest pixels per side. */
  public static final int MIN_SIDE = 16;

  /** Most pixels per side. */
  public static final int MAX_SIDE = 5_000;

  /** Largest file in any case: the highest settable maximum size (FR-008). */
  public static final int MAX_BYTES = 2_000_000;

  /** Utility class. */
  private LogoLimits() {}

  /**
   * Requires both sides within 16 to 5,000.
   *
   * @param width the width
   * @param height the height
   * @throws LogoRejectedException {@code UNREADABLE} otherwise
   */
  static void requireSides(long width, long height) {
    if (width < MIN_SIDE || height < MIN_SIDE || width > MAX_SIDE || height > MAX_SIDE) {
      throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
    }
  }
}

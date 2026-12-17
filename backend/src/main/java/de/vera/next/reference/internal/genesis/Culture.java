package de.vera.next.reference.internal.genesis;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Crops of the official yields with the labels of table 41241-0001 and their plausible range in
 * dt/ha (014 FR-013, FR-015; research R6). Straw is not surveyed and has no reference yield.
 */
public enum Culture {
  /** Getreide zur Körnergewinnung insgesamt. */
  GRAIN("getreide zur körnergewinnung", 20, 150),
  /** Kartoffeln. */
  POTATOES("kartoffeln", 150, 700),
  /** Zuckerrüben. */
  SUGAR_BEET("zuckerrüben", 300, 1200),
  /** Silomais (Grünmasse). */
  SILAGE_MAIZE("silomais", 150, 800),
  /** Klee, Kleegras, Luzerne or grass on arable land. */
  FORAGE("klee|grasanbau|feldgras", 20, 200);

  private final Pattern prefixes;
  private final BigDecimal min;
  private final BigDecimal max;

  /**
   * A crop.
   *
   * @param prefixes beginnings of the label in the table, lower case, as alternatives
   * @param min smallest plausible yield
   * @param max largest plausible yield
   */
  Culture(String prefixes, int min, int max) {
    this.prefixes = Pattern.compile("(?:" + prefixes + ").*", Pattern.DOTALL);
    this.min = BigDecimal.valueOf(min);
    this.max = BigDecimal.valueOf(max);
  }

  /**
   * Whether a label of the table names this crop.
   *
   * @param label the label
   * @return {@code true} if it does
   */
  boolean names(String label) {
    String lower = label.strip().toLowerCase(Locale.GERMAN);
    return prefixes.matcher(lower).matches();
  }

  /**
   * Whether a yield is plausible.
   *
   * @param yield the yield in dt/ha
   * @return {@code true} if inside the range
   */
  boolean plausible(BigDecimal yield) {
    return yield.compareTo(min) >= 0 && yield.compareTo(max) <= 0;
  }
}

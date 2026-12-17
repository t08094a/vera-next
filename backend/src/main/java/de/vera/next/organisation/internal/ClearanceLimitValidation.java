package de.vera.next.organisation.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Checks the highest share of the clearance costs entered by an administrator (013 FR-010; research
 * R10): plain decimal from 1 to 50 with at most one decimal after a dot. Invalid input is refused
 * with one code per field, never corrected.
 */
public final class ClearanceLimitValidation {

  /** The share until an administrator changes it (013 FR-010). */
  public static final String DEFAULT_PERCENT = "15";

  /** Smallest share. */
  static final BigDecimal MIN = BigDecimal.ONE;

  /** Largest share. */
  static final BigDecimal MAX = new BigDecimal(50);

  /** Digits without leading zero with an optional single decimal after a dot. */
  private static final Pattern PERCENT = Pattern.compile("(?:0|[1-9][0-9]?)(?:\\.[0-9])?");

  /** Utility class. */
  private ClearanceLimitValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the share without trailing zeros, for example {@code 15} for {@code 15.0}
   * @throws ValidationFailedException with one code per invalid field
   */
  public static String forChange(SumLimitsInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    String percent = input.clearanceMaxPercent();
    String normalised = null;
    if (percent == null || percent.isEmpty()) {
      errors.add(new FieldError("clearanceMaxPercent", "REQUIRED"));
    } else if (!PERCENT.matcher(percent).matches()) {
      errors.add(new FieldError("clearanceMaxPercent", "INVALID_FORMAT"));
    } else {
      BigDecimal value = new BigDecimal(percent);
      if (value.compareTo(MIN) < 0 || value.compareTo(MAX) > 0) {
        errors.add(new FieldError("clearanceMaxPercent", "OUT_OF_RANGE"));
      } else {
        normalised = value.stripTrailingZeros().toPlainString();
      }
    }
    if (!errors.isEmpty() || normalised == null) {
      throw new ValidationFailedException(errors);
    }
    return normalised;
  }
}

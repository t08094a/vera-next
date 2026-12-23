package de.vera.next.organisation.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Checks the check limits entered by an administrator: the highest share of the clearance costs
 * (013 FR-010; research R10), plain decimal from 1 to 50 with at most one decimal after a dot, and
 * the usual range of the clearance work in sum 1 (014 FR-012, research R5), 0 to 100 with the lower
 * bound below the upper one. Invalid input is refused with one code per field, never corrected.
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

  /** Usual lower bound of the clearance work in sum 1 until an administrator changes it (014). */
  public static final String DEFAULT_HARVEST_MIN_PERCENT = "7.5";

  /** Usual upper bound of the clearance work in sum 1 until an administrator changes it (014). */
  public static final String DEFAULT_HARVEST_MAX_PERCENT = "30";

  /** Months the valid-from date of a version may lie in the future until changed (020 FR-019). */
  public static final int DEFAULT_VERSION_VALID_FROM_MONTHS = 12;

  /** Smallest number of months for the valid-from date of a version (020 FR-019). */
  static final int MIN_VERSION_VALID_FROM_MONTHS = 1;

  /** Largest number of months for the valid-from date of a version (020 FR-019). */
  static final int MAX_VERSION_VALID_FROM_MONTHS = 36;

  /** Limit of the line „Schlepper über …“ until changed (021 FR-017). */
  public static final String DEFAULT_TRACTOR_VALUE_LIMIT = "50000.00";

  /** Format of the tractor limit: euros with up to two decimals (021 FR-017). */
  private static final Pattern TRACTOR_LIMIT = Pattern.compile("[0-9]{1,8}(?:\\.[0-9]{1,2})?");

  /** Largest tractor limit (021 FR-017). */
  private static final BigDecimal MAX_TRACTOR_LIMIT = new BigDecimal("10000000.00");

  /** Most positions of a mandate until an administrator changes it (024, Jochen 2026-12-23). */
  public static final int DEFAULT_MAX_POSITIONS = 5000;

  /** Smallest settable number of positions of a mandate. */
  static final int MIN_MAX_POSITIONS = 100;

  /** Largest settable number of positions of a mandate. */
  static final int MAX_MAX_POSITIONS = 10_000;

  /** First new mandate number until an administrator changes it (024, Jochen 2026-12-23). */
  public static final int DEFAULT_FIRST_MANDATE_NUMBER = 30_000;

  /** Smallest mandate number (001 FR-020). */
  static final int MIN_MANDATE_NUMBER = 10_000;

  /** Largest mandate number (001 FR-020). */
  static final int MAX_MANDATE_NUMBER = 99_999;

  /** Largest bound of the range. */
  private static final BigDecimal HUNDRED = new BigDecimal(100);

  /** Bounds of the range: up to three digits with an optional single decimal (014 research R5). */
  private static final Pattern HARVEST_PERCENT = Pattern.compile("[0-9]{1,3}(?:\\.[0-9])?");

  /** Utility class. */
  private ClearanceLimitValidation() {}

  /**
   * The checked check limits.
   *
   * @param clearanceMaxPercent the highest share of the clearance costs without trailing zeros
   * @param harvestClearanceMinPercent lower bound of the clearance work in sum 1
   * @param harvestClearanceMaxPercent upper bound of the clearance work in sum 1
   * @param versionValidFromMonths months for the valid-from date of a version (020 FR-019), or
   *     {@code null} to keep the stored value
   * @param tractorValueLimit the tractor limit with two decimals (021 FR-017), or {@code null} to
   *     keep the stored value
   * @param maxPositions most positions of a mandate (024), or {@code null} to keep the stored value
   * @param firstMandateNumber first number of new mandates (024), or {@code null} to keep the
   *     stored value
   */
  public record SumLimits(
      String clearanceMaxPercent,
      String harvestClearanceMinPercent,
      String harvestClearanceMaxPercent,
      @Nullable Integer versionValidFromMonths,
      @Nullable String tractorValueLimit,
      @Nullable Integer maxPositions,
      @Nullable Integer firstMandateNumber) {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the values without trailing zeros, for example {@code 15} for {@code 15.0}
   * @throws ValidationFailedException with one code per invalid field
   */
  public static SumLimits forChange(SumLimitsInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    String percent =
        percent("clearanceMaxPercent", input.clearanceMaxPercent(), PERCENT, MIN, MAX, errors);
    String low =
        percent(
            "harvestClearanceMinPercent",
            input.harvestClearanceMinPercent(),
            HARVEST_PERCENT,
            BigDecimal.ZERO,
            HUNDRED,
            errors);
    String high =
        percent(
            "harvestClearanceMaxPercent",
            input.harvestClearanceMaxPercent(),
            HARVEST_PERCENT,
            BigDecimal.ZERO,
            HUNDRED,
            errors);
    if (low != null && high != null && new BigDecimal(low).compareTo(new BigDecimal(high)) >= 0) {
      errors.add(new FieldError("harvestClearanceMinPercent", "OUT_OF_RANGE"));
    }
    Integer months = input.versionValidFromMonths();
    if (months != null
        && (months < MIN_VERSION_VALID_FROM_MONTHS || months > MAX_VERSION_VALID_FROM_MONTHS)) {
      errors.add(new FieldError("versionValidFromMonths", "OUT_OF_RANGE"));
    }
    String tractor = tractorLimit(input.tractorValueLimit(), errors);
    Integer positions = input.maxPositions();
    if (positions != null && (positions < MIN_MAX_POSITIONS || positions > MAX_MAX_POSITIONS)) {
      errors.add(new FieldError("maxPositions", "OUT_OF_RANGE"));
    }
    Integer first = input.firstMandateNumber();
    if (first != null && (first < MIN_MANDATE_NUMBER || first > MAX_MANDATE_NUMBER)) {
      errors.add(new FieldError("firstMandateNumber", "OUT_OF_RANGE"));
    }
    if (!errors.isEmpty() || percent == null || low == null || high == null) {
      throw new ValidationFailedException(errors);
    }
    return new SumLimits(percent, low, high, months, tractor, positions, first);
  }

  /**
   * Checks the tractor limit (021 FR-017).
   *
   * @param value the entered text, or {@code null} to keep the stored value
   * @param errors collected errors
   * @return the value with two decimals, or {@code null}
   */
  private static @Nullable String tractorLimit(@Nullable String value, List<FieldError> errors) {
    if (value == null) {
      return null;
    }
    if (!TRACTOR_LIMIT.matcher(value).matches()) {
      errors.add(new FieldError("tractorValueLimit", "INVALID_FORMAT"));
      return null;
    }
    BigDecimal amount = new BigDecimal(value).setScale(2);
    if (amount.signum() <= 0 || amount.compareTo(MAX_TRACTOR_LIMIT) > 0) {
      errors.add(new FieldError("tractorValueLimit", "OUT_OF_RANGE"));
      return null;
    }
    return amount.toPlainString();
  }

  /**
   * Checks one share.
   *
   * @param field the field name
   * @param value the entered text
   * @param format the allowed format
   * @param min the smallest value
   * @param max the largest value
   * @param errors collected errors
   * @return the value without trailing zeros, or {@code null} if invalid
   */
  private static @Nullable String percent(
      String field,
      @Nullable String value,
      Pattern format,
      BigDecimal min,
      BigDecimal max,
      List<FieldError> errors) {
    if (value == null || value.isEmpty()) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (!format.matcher(value).matches()) {
      errors.add(new FieldError(field, "INVALID_FORMAT"));
      return null;
    }
    BigDecimal number = new BigDecimal(value);
    if (number.compareTo(min) < 0 || number.compareTo(max) > 0) {
      errors.add(new FieldError(field, "OUT_OF_RANGE"));
      return null;
    }
    return number.stripTrailingZeros().toPlainString();
  }
}

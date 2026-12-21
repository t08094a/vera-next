package de.vera.next.organisation.internal;

import de.vera.next.organisation.SingleItemRuleValues;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Checks the rules for single items of an administrator against allowlists (019 FR-014, FR-015;
 * data-model.md: SingleItemRulesPeriod; plan T-A7).
 *
 * <p>One to {@value #MAX_PERIODS} periods. Value limit and floor are amounts from 1 to 999,999,999
 * euro with at most two decimals, the floor not above the value limit; the share outside the farm
 * is 1 to 99 percent, the depreciation 0.1 to 100 percent, each with at most one decimal. Ordered
 * by first day, the first period starts on {@link SingleItemRulesPeriod#FIRST_FROM}, each next one
 * on the day after the end of the one before, and only the last one has an open end. Invalid input
 * is refused with one code per field, never corrected.
 */
public final class SingleItemRulesValidation {

  /** Most periods. */
  static final int MAX_PERIODS = 50;

  /** Latest day. */
  private static final LocalDate LATEST = LocalDate.of(2199, 12, 31);

  private static final Pattern AMOUNT = Pattern.compile("(?:0|[1-9][0-9]{0,8})(?:\\.[0-9]{1,2})?");
  private static final Pattern PERCENT = Pattern.compile("(?:0|[1-9][0-9]{0,2})(?:\\.[0-9])?");
  private static final Pattern DAY = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");
  private static final DateTimeFormatter DAY_FORMAT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  private static final BigDecimal ONE = BigDecimal.ONE;
  private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999");
  private static final BigDecimal MAX_SHARE = new BigDecimal("99");
  private static final BigDecimal MIN_RATE = new BigDecimal("0.1");
  private static final BigDecimal MAX_RATE = new BigDecimal("100");

  /** Utility class. */
  private SingleItemRulesValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the periods ordered by first day
   * @throws ValidationFailedException with one code per invalid field
   */
  public static List<SingleItemRulesPeriod> forChange(SingleItemRulesInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    List<SingleItemRulesInput.@Nullable PeriodInput> inputs = input.periods();
    if (inputs == null || inputs.isEmpty()) {
      errors.add(new FieldError("periods", "REQUIRED"));
      throw new ValidationFailedException(errors);
    }
    if (inputs.size() > MAX_PERIODS) {
      errors.add(new FieldError("periods", "TOO_MANY"));
      throw new ValidationFailedException(errors);
    }
    List<Indexed> periods = new ArrayList<>();
    for (int index = 0; index < inputs.size(); index++) {
      SingleItemRulesPeriod period = period("periods[" + index + "]", inputs.get(index), errors);
      if (period != null) {
        periods.add(new Indexed(index, period));
      }
    }
    if (errors.isEmpty()) {
      sequence(periods, errors);
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return periods.stream().map(Indexed::period).toList();
  }

  /**
   * Checks the order of the periods: from 01.01.1900, without gap or overlap, only the last open.
   *
   * @param periods the checked periods; sorted by first day here
   * @param errors list to add errors to
   */
  private static void sequence(List<Indexed> periods, List<FieldError> errors) {
    periods.sort(Comparator.comparing(indexed -> indexed.period().validFrom()));
    Indexed first = periods.getFirst();
    if (!first.period().validFrom().equals(SingleItemRulesPeriod.FIRST_FROM)) {
      errors.add(new FieldError(field(first, "validFrom"), "FIRST_FROM"));
    }
    for (int at = 1; at < periods.size(); at++) {
      Indexed before = periods.get(at - 1);
      Indexed next = periods.get(at);
      LocalDate end = before.period().validUntil();
      if (end == null) {
        errors.add(new FieldError(field(before, "validUntil"), "OPEN_END"));
      } else if (!end.isBefore(next.period().validFrom())) {
        errors.add(new FieldError(field(next, "validFrom"), "OVERLAP"));
      } else if (!end.plusDays(1).equals(next.period().validFrom())) {
        errors.add(new FieldError(field(next, "validFrom"), "GAP"));
      }
    }
    Indexed last = periods.getLast();
    if (last.period().validUntil() != null) {
      errors.add(new FieldError(field(last, "validUntil"), "OPEN_END"));
    }
  }

  /**
   * The field path of a value of a period.
   *
   * @param indexed the period with its position in the input
   * @param name the name of the value
   * @return for example {@code periods[1].validFrom}
   */
  private static String field(Indexed indexed, String name) {
    return "periods[" + indexed.index() + "]." + name;
  }

  /**
   * Checks one period.
   *
   * @param field the field path, for example {@code periods[0]}
   * @param input the input, may be missing
   * @param errors list to add errors to
   * @return the period, or {@code null} if invalid
   */
  private static @Nullable SingleItemRulesPeriod period(
      String field, SingleItemRulesInput.@Nullable PeriodInput input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    int before = errors.size();
    LocalDate from = day(field + ".validFrom", input.validFrom(), true, errors);
    LocalDate until = day(field + ".validUntil", input.validUntil(), false, errors);
    if (from != null && until != null && until.isBefore(from)) {
      errors.add(new FieldError(field + ".validUntil", "INVALID_DATE"));
    }
    BigDecimal limit =
        number(field + ".valueLimit", input.valueLimit(), AMOUNT, ONE, MAX_AMOUNT, errors);
    BigDecimal share =
        number(
            field + ".outsideSharePercent",
            input.outsideSharePercent(),
            PERCENT,
            ONE,
            MAX_SHARE,
            errors);
    BigDecimal rate =
        number(
            field + ".depreciationPercent",
            input.depreciationPercent(),
            PERCENT,
            MIN_RATE,
            MAX_RATE,
            errors);
    BigDecimal floor = number(field + ".floor", input.floor(), AMOUNT, ONE, MAX_AMOUNT, errors);
    if (limit != null && floor != null && floor.compareTo(limit) > 0) {
      errors.add(new FieldError(field + ".floor", "FLOOR_ABOVE_LIMIT"));
    }
    if (errors.size() > before
        || from == null
        || limit == null
        || share == null
        || rate == null
        || floor == null) {
      return null;
    }
    return new SingleItemRulesPeriod(
        from,
        until,
        new SingleItemRuleValues(
            limit, share.stripTrailingZeros(), rate.stripTrailingZeros(), floor));
  }

  /**
   * Checks a day from 01.01.1900 to 31.12.2199.
   *
   * @param field the field path
   * @param value the value
   * @param required whether the day is required
   * @param errors list to add errors to
   * @return the day, or {@code null} if missing or invalid
   */
  private static @Nullable LocalDate day(
      String field, @Nullable String value, boolean required, List<FieldError> errors) {
    if (value == null || value.isEmpty()) {
      if (required) {
        errors.add(new FieldError(field, "REQUIRED"));
      }
      return null;
    }
    LocalDate day;
    try {
      day = DAY.matcher(value).matches() ? LocalDate.parse(value, DAY_FORMAT) : null;
    } catch (DateTimeException e) {
      day = null;
    }
    if (day == null) {
      errors.add(new FieldError(field, "INVALID_FORMAT"));
      return null;
    }
    if (day.isBefore(SingleItemRulesPeriod.FIRST_FROM) || day.isAfter(LATEST)) {
      errors.add(new FieldError(field, "INVALID_DATE"));
      return null;
    }
    return day;
  }

  /**
   * Checks a decimal number against a pattern and a range.
   *
   * @param field the field path
   * @param value the value
   * @param pattern the allowed form
   * @param min smallest value
   * @param max largest value
   * @param errors list to add errors to
   * @return the number, or {@code null} if missing or invalid
   */
  private static @Nullable BigDecimal number(
      String field,
      @Nullable String value,
      Pattern pattern,
      BigDecimal min,
      BigDecimal max,
      List<FieldError> errors) {
    if (value == null || value.isEmpty()) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (!pattern.matcher(value).matches()) {
      errors.add(new FieldError(field, "INVALID_FORMAT"));
      return null;
    }
    BigDecimal number = new BigDecimal(value);
    if (number.compareTo(min) < 0 || number.compareTo(max) > 0) {
      errors.add(new FieldError(field, "OUT_OF_RANGE"));
      return null;
    }
    return number;
  }

  /**
   * A checked period with its position in the input.
   *
   * @param index the position in the input
   * @param period the period
   */
  private record Indexed(int index, SingleItemRulesPeriod period) {}
}

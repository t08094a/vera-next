package de.vera.next.organisation.internal;

import de.vera.next.organisation.SingleItemRuleValues;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * A period of the rules for single items (019 data-model.md: SingleItemRulesPeriod). The periods
 * start on 01.01.1900, follow each other without gap and the last has an open end.
 *
 * @param validFrom the first day
 * @param validUntil the last day, or {@code null} for an open end
 * @param values the rules of the period
 */
public record SingleItemRulesPeriod(
    LocalDate validFrom, @Nullable LocalDate validUntil, SingleItemRuleValues values) {

  /** First day of the first period, so that every allowed first depreciation has a version. */
  public static final LocalDate FIRST_FROM = LocalDate.of(1900, 1, 1);

  /** The rules until an administrator changes them: 50,000 €, 50 %, 10 %, 50,000 €. */
  public static final List<SingleItemRulesPeriod> DEFAULTS =
      List.of(new SingleItemRulesPeriod(FIRST_FROM, null, SingleItemRuleValues.DEFAULT));

  /** German date format of the change history. */
  private static final DateTimeFormatter GERMAN = DateTimeFormatter.ofPattern("dd.MM.yyyy");

  /**
   * Tells whether the period contains a day.
   *
   * @param day the day
   * @return {@code true} if the day lies between first and last day, both included
   */
  public boolean contains(LocalDate day) {
    return !day.isBefore(validFrom) && (validUntil == null || !day.isAfter(validUntil));
  }

  /**
   * Returns the rules of the period that contains a day.
   *
   * @param periods the periods
   * @param day the day
   * @return the rules, or empty if no period contains the day
   */
  public static Optional<SingleItemRuleValues> on(
      List<SingleItemRulesPeriod> periods, LocalDate day) {
    return periods.stream()
        .filter(period -> period.contains(day))
        .map(SingleItemRulesPeriod::values)
        .findFirst();
  }

  /**
   * Describes the period for the change history.
   *
   * @return for example {@code "ab 01.01.2030: Wertgrenze 50.000 €, außerhalb 50 %, Satz 5 %,
   *     Untergrenze 50.000 €"}
   */
  String summary() {
    String period =
        validUntil == null
            ? "ab " + GERMAN.format(validFrom)
            : GERMAN.format(validFrom) + "–" + GERMAN.format(validUntil);
    return period
        + ": Wertgrenze "
        + euro(values.valueLimit())
        + ", außerhalb "
        + percent(values.outsideSharePercent())
        + ", Satz "
        + percent(values.depreciationPercent())
        + ", Untergrenze "
        + euro(values.floor());
  }

  /**
   * Describes all periods for the change history.
   *
   * @param periods the periods
   * @return the summaries separated by {@code "; "}
   */
  static String summary(List<SingleItemRulesPeriod> periods) {
    return String.join("; ", periods.stream().map(SingleItemRulesPeriod::summary).toList());
  }

  /**
   * Formats an amount in German, for example {@code 50.000 €} or {@code 1.234,50 €}.
   *
   * @param amount the amount
   * @return the text
   */
  private static String euro(BigDecimal amount) {
    DecimalFormat format =
        new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.GERMANY));
    return format.format(amount) + " €";
  }

  /**
   * Formats a percentage in German, for example {@code 7,5 %}.
   *
   * @param value the value
   * @return the text
   */
  private static String percent(BigDecimal value) {
    return value.stripTrailingZeros().toPlainString().replace('.', ',') + " %";
  }
}

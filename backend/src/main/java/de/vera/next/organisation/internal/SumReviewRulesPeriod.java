package de.vera.next.organisation.internal;

import de.vera.next.organisation.SumReviewRule;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * An entry of the rule for the review of the insured sums (040 data-model.md: review_rules). It
 * applies until the next entry starts, so that neither gaps nor overlaps are possible.
 *
 * @param validFrom the first day
 * @param rule the rule from this day on
 */
public record SumReviewRulesPeriod(LocalDate validFrom, SumReviewRule rule) {

  /** First day of the first entry, so that every day has a rule. */
  public static final LocalDate FIRST_FROM = CalendarDays.EARLIEST;

  /**
   * The rule until an administrator changes it: 5 years, 1 year after a review without a change,
   * and 20 percent.
   */
  public static final List<SumReviewRulesPeriod> DEFAULTS =
      List.of(new SumReviewRulesPeriod(FIRST_FROM, new SumReviewRule(5, 1, 20)));

  /** German date format of the change history. */
  private static final DateTimeFormatter GERMAN = DateTimeFormatter.ofPattern("dd.MM.yyyy");

  /**
   * Returns the rule that applies on a day.
   *
   * @param periods the entries, the first from {@link #FIRST_FROM}
   * @param day the day, not before {@link #FIRST_FROM}
   * @return the rule of the last entry that has started
   */
  public static SumReviewRule ruleOn(List<SumReviewRulesPeriod> periods, LocalDate day) {
    return periods.stream()
        .filter(period -> !period.validFrom().isAfter(day))
        .max(Comparator.comparing(SumReviewRulesPeriod::validFrom))
        .orElseThrow(() -> new IllegalArgumentException("No rule for the review on this day"))
        .rule();
  }

  /**
   * Describes all entries for the change history.
   *
   * @param periods the entries
   * @return for example {@code "ab 01.01.1900: 5 Jahre, nach Überprüfung 1 Jahr, 20 %"}
   */
  static String summary(List<SumReviewRulesPeriod> periods) {
    return String.join("; ", periods.stream().map(SumReviewRulesPeriod::described).toList());
  }

  /**
   * Describes this entry.
   *
   * @return for example {@code "ab 01.01.1900: 5 Jahre, nach Überprüfung 1 Jahr, 20 %"}
   */
  private String described() {
    return "ab "
        + GERMAN.format(validFrom)
        + ": "
        + years(rule.years())
        + ", nach Überprüfung "
        + years(rule.yearsAfterReview())
        + ", "
        + rule.harvestDeviationPercent()
        + " %";
  }

  /**
   * Describes a number of years.
   *
   * @param years the years
   * @return for example {@code "1 Jahr"} or {@code "5 Jahre"}
   */
  private static String years(int years) {
    return years + (years == 1 ? " Jahr" : " Jahre");
  }
}

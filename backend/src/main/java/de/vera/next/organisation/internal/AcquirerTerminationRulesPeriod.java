package de.vera.next.organisation.internal;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * An entry of the rule for the termination by the acquirer (042 data-model.md:
 * acquirer_termination_rules). It applies until the next entry starts, so that neither gaps nor
 * overlaps are possible.
 *
 * @param validFrom the first day
 * @param months months the acquirer has to terminate
 */
public record AcquirerTerminationRulesPeriod(LocalDate validFrom, int months) {

  /** First day of the first entry, so that every period has a rule. */
  public static final LocalDate FIRST_FROM = CalendarDays.EARLIEST;

  /** The rule until an administrator changes it: 1 month. */
  public static final List<AcquirerTerminationRulesPeriod> DEFAULTS =
      List.of(new AcquirerTerminationRulesPeriod(FIRST_FROM, 1));

  /** German date format of the change history. */
  private static final DateTimeFormatter GERMAN = DateTimeFormatter.ofPattern("dd.MM.yyyy");

  /**
   * Returns the months that apply on a day.
   *
   * @param periods the entries, the first from {@link #FIRST_FROM}
   * @param day the day, not before {@link #FIRST_FROM}
   * @return the months of the last entry that has started
   */
  public static int monthsOn(List<AcquirerTerminationRulesPeriod> periods, LocalDate day) {
    return periods.stream()
        .filter(period -> !period.validFrom().isAfter(day))
        .max(Comparator.comparing(AcquirerTerminationRulesPeriod::validFrom))
        .orElseThrow(() ->
            new IllegalArgumentException("No rule for the termination by the acquirer on this day"))
        .months();
  }

  /**
   * Describes all entries for the change history.
   *
   * @param periods the entries
   * @return for example {@code "ab 01.01.1900: 1 Monat; ab 01.07.2027: 2 Monate"}
   */
  static String summary(List<AcquirerTerminationRulesPeriod> periods) {
    return String.join(
        "; ",
        periods.stream()
            .map(period ->
                "ab "
                    + GERMAN.format(period.validFrom())
                    + ": "
                    + period.months()
                    + (period.months() == 1 ? " Monat" : " Monate"))
            .toList());
  }
}

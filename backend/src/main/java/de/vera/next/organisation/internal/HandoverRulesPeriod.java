package de.vera.next.organisation.internal;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * An entry of the rule for the handover (033 data-model.md: handover_rules). It applies until the
 * next entry starts, so that neither gaps nor overlaps are possible.
 *
 * @param validFrom the first day
 * @param days most days between handover and closing of version 1
 */
public record HandoverRulesPeriod(LocalDate validFrom, int days) {

  /** First day of the first entry, so that every closing has a rule. */
  public static final LocalDate FIRST_FROM = CalendarDays.EARLIEST;

  /** The rule until an administrator changes it: 20 days. */
  public static final List<HandoverRulesPeriod> DEFAULTS =
      List.of(new HandoverRulesPeriod(FIRST_FROM, 20));

  /** German date format of the change history. */
  private static final DateTimeFormatter GERMAN = DateTimeFormatter.ofPattern("dd.MM.yyyy");

  /**
   * Returns the days that apply on a day.
   *
   * @param periods the entries, the first from {@link #FIRST_FROM}
   * @param day the day, not before {@link #FIRST_FROM}
   * @return the days of the last entry that has started
   */
  public static int daysOn(List<HandoverRulesPeriod> periods, LocalDate day) {
    return periods.stream()
        .filter(period -> !period.validFrom().isAfter(day))
        .max(Comparator.comparing(HandoverRulesPeriod::validFrom))
        .orElseThrow(() -> new IllegalArgumentException("No rule for the handover on this day"))
        .days();
  }

  /**
   * Describes all entries for the change history.
   *
   * @param periods the entries
   * @return for example {@code "ab 01.01.1900: 20 Tage; ab 01.07.2027: 30 Tage"}
   */
  static String summary(List<HandoverRulesPeriod> periods) {
    return String.join(
        "; ",
        periods.stream()
            .map(period ->
                "ab "
                    + GERMAN.format(period.validFrom())
                    + ": "
                    + period.days()
                    + (period.days() == 1 ? " Tag" : " Tage"))
            .toList());
  }
}

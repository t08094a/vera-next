package de.vera.next.mandate.internal;

import de.vera.next.organisation.HandoverRules;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * The one rule for the handover of policy and statutes (033 FR-007, 039 FR-002): the day of the
 * closing of version 1 or up to as many days before as the setting valid on that day allows. The
 * closing and the correction of the date use it alike.
 */
@Component
class HandoverDates {

  /** Field of the handover in the requests and in the change log. */
  static final String FIELD = "documentsHandedOverOn";

  private final HandoverRules rules;

  /**
   * Creates the rule.
   *
   * @param rules the limit set by administrators (033 FR-010)
   */
  HandoverDates(HandoverRules rules) {
    this.rules = rules;
  }

  /**
   * The allowed days, both included.
   *
   * @param earliest the first day
   * @param latest the last day, the day of the closing of version 1
   */
  record Range(LocalDate earliest, LocalDate latest) {

    /**
     * Whether a day is allowed.
     *
     * @param day the day
     * @return true from the first to the last day
     */
    boolean contains(LocalDate day) {
      return !day.isBefore(earliest) && !day.isAfter(latest);
    }
  }

  /**
   * The allowed days for the closing of version 1 on a day.
   *
   * @param closingDay the day of the closing in Europe/Berlin
   * @return the days
   */
  Range range(LocalDate closingDay) {
    return new Range(closingDay.minusDays(rules.maxDaysBeforeClosing(closingDay)), closingDay);
  }

  /**
   * Reads and checks an entered handover.
   *
   * @param text the entered date
   * @param closingDay the day of the closing of version 1 in Europe/Berlin
   * @param errors collected errors; {@code REQUIRED}, {@code FORMAT} or {@code DATE_RANGE} of
   *     {@code documentsHandedOverOn}
   * @return the date, or null if refused
   */
  @Nullable LocalDate check(@Nullable String text, LocalDate closingDay, List<FieldError> errors) {
    LocalDate date = IsoDates.parseRequired(FIELD, text, errors);
    if (date != null && !range(closingDay).contains(date)) {
      errors.add(new FieldError(FIELD, "DATE_RANGE"));
      return null;
    }
    return date;
  }
}

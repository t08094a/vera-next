package de.vera.next.mandate.internal.legacy;

import de.vera.next.mandate.internal.MandateContent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A file of the old system mapped to a mandate of VERA next, only in memory (024 FR-006 to FR-009).
 * {@link #toString()} names no values.
 *
 * @param mandateNumber the mandate number of the file, or {@code null} if it has no valid one
 *     (empty, not numeric, outside 10000 to 99999)
 * @param policyholderName the name of the member, or {@code null} if it is missing
 * @param printValidFrom „gültig ab“ of the last print by its date, or {@code null} without print
 * @param lastPrintTotal the total sum of the last print, or {@code null} without print
 * @param legacyPositions number of rows that became positions
 * @param notes hints for the preview: omitted details, marked positions, ignored rows
 * @param errors reasons why the file cannot be taken over; empty if it can
 * @param content the checked mandate, or {@code null} if there are errors
 */
public record LegacyMandate(
    @Nullable Integer mandateNumber,
    @Nullable String policyholderName,
    @Nullable LocalDate printValidFrom,
    @Nullable BigDecimal lastPrintTotal,
    int legacyPositions,
    List<Message> notes,
    List<Message> errors,
    @Nullable MandateContent content) {

  /** Copies the lists. */
  public LegacyMandate {
    notes = List.copyOf(notes);
    errors = List.copyOf(errors);
  }

  /**
   * A rejected file without contents.
   *
   * @param code the reason, for example {@code FILE_UNREADABLE}
   * @return the file
   */
  public static LegacyMandate rejected(String code) {
    return new LegacyMandate(
        null, null, null, null, 0, List.of(), List.of(new Message(code, null)), null);
  }

  /**
   * Names no values.
   *
   * @return the class name and the number of errors
   */
  @Override
  public String toString() {
    return "LegacyMandate[errors=" + errors.size() + "]";
  }

  /**
   * A hint or an error of the preview.
   *
   * @param code the kind, for example {@code OPTIONAL_OMITTED} or {@code INVALID_FIELDS}
   * @param detail a field name, a title or amounts; only for the preview of the trusted person,
   *     never in a log
   */
  public record Message(String code, @Nullable String detail) {

    /**
     * Names the code only.
     *
     * @return the code
     */
    @Override
    public String toString() {
      return "Message[" + code + "]";
    }
  }
}

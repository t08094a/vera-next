package de.vera.next.mandate.internal.list;

import de.vera.next.mandate.internal.ListEntry;
import de.vera.next.mandate.internal.MandateStatus;
import de.vera.next.mandate.internal.Termination;
import de.vera.next.mandate.internal.Termination.Kind;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** Entries of the list for the tests; all values are invented. */
final class ListEntries {

  /** Utility class. */
  private ListEntries() {}

  /**
   * An active mandate.
   *
   * @param number the mandate number
   * @param company the company
   * @param firstName the first name
   * @param lastName the last name
   * @return the entry
   */
  static ListEntry named(
      int number, @Nullable String company, @Nullable String firstName, @Nullable String lastName) {
    return entry(number, company, firstName, lastName, "91522", "Ansbach", "10.00", 1, 1);
  }

  /**
   * An active mandate at a place.
   *
   * @param number the mandate number
   * @param postalCode the postal code
   * @param city the city
   * @return the entry
   */
  static ListEntry at(int number, String postalCode, String city) {
    return entry(number, null, null, "Huber", postalCode, city, "10.00", 1, 1);
  }

  /**
   * An active mandate with values of the plain columns.
   *
   * @param number the mandate number
   * @param sum the total sum
   * @param startDay day in January 2026 the insurance starts
   * @param changedAt seconds of the last change
   * @return the entry
   */
  static ListEntry valued(int number, String sum, int startDay, long changedAt) {
    return entry(number, null, null, "Huber", "91522", "Ansbach", sum, startDay, changedAt);
  }

  /**
   * A mandate with a status.
   *
   * @param number the mandate number
   * @param status the effective status
   * @param kind the kind of termination, or null without
   * @param endsOn the ISO date of the end, or null without
   * @return the entry
   */
  static ListEntry inStatus(
      int number, MandateStatus status, @Nullable Kind kind, @Nullable String endsOn) {
    ListEntry base = named(number, null, null, "Huber");
    Termination termination =
        kind == null || endsOn == null
            ? null
            : new Termination(kind, LocalDate.parse(endsOn), null);
    return new ListEntry(
        base.id(),
        number,
        null,
        null,
        "Huber",
        base.postalCode(),
        base.city(),
        base.validFrom(),
        base.totalSum(),
        false,
        base.updatedAt(),
        status,
        termination);
  }

  /**
   * An active mandate.
   *
   * @param number the mandate number
   * @param company the company
   * @param firstName the first name
   * @param lastName the last name
   * @param postalCode the postal code
   * @param city the city
   * @param sum the total sum
   * @param startDay day in January 2026 the insurance starts
   * @param changedAt seconds of the last change
   * @return the entry
   */
  private static ListEntry entry(
      int number,
      @Nullable String company,
      @Nullable String firstName,
      @Nullable String lastName,
      String postalCode,
      String city,
      String sum,
      int startDay,
      long changedAt) {
    return new ListEntry(
        "id-" + number,
        number,
        company,
        firstName,
        lastName,
        postalCode,
        city,
        LocalDate.of(2026, 1, startDay),
        new BigDecimal(sum),
        false,
        Instant.ofEpochSecond(changedAt),
        MandateStatus.ACTIVE,
        null);
  }
}

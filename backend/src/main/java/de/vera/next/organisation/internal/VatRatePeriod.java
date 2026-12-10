package de.vera.next.organisation.internal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.jspecify.annotations.Nullable;

/**
 * A period in which a VAT rate applies (008 FR-012; research R9). Both days are included; without
 * an end the period is open and lasts until an end is entered.
 *
 * @param rate the rate in percent as plain decimal text with at most one decimal, for example
 *     {@code "19"} or {@code "5.5"}
 * @param validFrom first day
 * @param validUntil last day, or {@code null} for an open end
 */
public record VatRatePeriod(String rate, LocalDate validFrom, @Nullable LocalDate validUntil) {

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
   * Tells whether this period and a later starting one share a day.
   *
   * @param later a period that does not start before this one
   * @return {@code true} if they overlap
   */
  boolean overlapsLater(VatRatePeriod later) {
    return validUntil == null || !validUntil.isBefore(later.validFrom());
  }

  /**
   * Reads the rate as number.
   *
   * @return the rate in percent
   */
  public BigDecimal percent() {
    return new BigDecimal(rate);
  }

  /**
   * Describes the period for the change history.
   *
   * @return for example {@code "19 % ab 01.01.2021"} or {@code "16 % 01.07.2020–31.12.2020"}
   */
  String summary() {
    String percent = rate.replace('.', ',') + " %";
    return validUntil == null
        ? percent + " ab " + GERMAN.format(validFrom)
        : percent + " " + GERMAN.format(validFrom) + "–" + GERMAN.format(validUntil);
  }
}

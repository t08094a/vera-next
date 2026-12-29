package de.vera.next.reference;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

/**
 * Prices for grain of one adopted issue of the LfL-Preistelegramm (040 data-model.md).
 *
 * @param month the month of the issue
 * @param adoptedOn the day VERA adopted it, in Europe/Berlin
 * @param prices the prices in €/dt without VAT; grain missing in the issue is missing here
 */
public record GrainPriceIssue(YearMonth month, LocalDate adoptedOn, Map<Grain, BigDecimal> prices) {

  /** Copies the prices so the issue cannot be changed from outside. */
  public GrainPriceIssue {
    prices = Map.copyOf(prices);
  }
}

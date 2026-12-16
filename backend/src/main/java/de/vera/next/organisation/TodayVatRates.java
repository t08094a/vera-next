package de.vera.next.organisation;

import java.util.List;

/**
 * The VAT rates that apply today, for the conversion of position amounts when a mandate becomes
 * VAT-deductible (010 FR-030). The same rates the conversion preview offers (008 FR-012).
 */
public interface TodayVatRates {

  /**
   * Returns the rates whose period contains today in Europe/Berlin.
   *
   * @return the rates as the API carries them, for example {@code "19"} or {@code "7"}
   */
  List<String> ratesToday();
}

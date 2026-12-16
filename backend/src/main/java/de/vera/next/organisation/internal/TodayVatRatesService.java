package de.vera.next.organisation.internal;

import de.vera.next.organisation.TodayVatRates;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;

/** The VAT rates of today from the stored rates or the legal defaults (008 FR-012). */
@Service
class TodayVatRatesService implements TodayVatRates {

  /** Time zone of the day on which a VAT rate applies. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final OrganisationStore store;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param store the stored rates
   * @param clock time source
   */
  TodayVatRatesService(OrganisationStore store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  @Override
  public List<String> ratesToday() {
    LocalDate today = LocalDate.now(clock.withZone(BERLIN));
    return VatRateKind.ratesOn(store.vatRates().kinds(), today).stream()
        .map(VatRate::rate)
        .toList();
  }
}

package de.vera.next.organisation.internal;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * A kind of VAT rate, for example the general one, with the rates of its periods (008 FR-012;
 * research R9). Periods of one kind never overlap; checked by {@link VatRateValidation}.
 *
 * @param label name and legal basis, in NFC
 * @param note when the kind applies, in NFC; {@code null} if none
 * @param preselected whether the preview preselects this kind; exactly one kind of a list is
 * @param periods the periods, ordered by first day
 */
public record VatRateKind(
    String label, @Nullable String note, boolean preselected, List<VatRatePeriod> periods) {

  /** Note of the general rate. */
  private static final String GENERAL_NOTE =
      "Regelfall: Gebäudeteile, Maschinen, Geräte, Vorräte, Leistungen wie Aufräumung.";

  /** Note of the reduced rate. */
  private static final String REDUCED_NOTE =
      "Nur für bestimmte Gegenstände, z. B. Getreide, Kartoffeln, Gemüse, Futterpflanzen, Stroh, "
          + "Hausrinder, Hausschweine, Hausschafe, Hausziegen, Hausgeflügel; nicht für Pferde.";

  /**
   * The rates of the law, used until an administrator stores own rates (decision of the product
   * owner 2026-12-10): 19 % since 2007 and 7 % since July 1983, lowered to 16 % and 5 % from July
   * to December 2020 (research R9).
   */
  public static final List<VatRateKind> LEGAL_DEFAULTS =
      List.of(
          new VatRateKind(
              "Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)",
              GENERAL_NOTE,
              true,
              List.of(
                  new VatRatePeriod("19", LocalDate.of(2007, 1, 1), LocalDate.of(2020, 6, 30)),
                  new VatRatePeriod("16", LocalDate.of(2020, 7, 1), LocalDate.of(2020, 12, 31)),
                  new VatRatePeriod("19", LocalDate.of(2021, 1, 1), null))),
          new VatRateKind(
              "Ermäßigter Steuersatz (§ 12 Abs. 2 Nr. 1 UStG, Anlage 2)",
              REDUCED_NOTE,
              false,
              List.of(
                  new VatRatePeriod("7", LocalDate.of(1983, 7, 1), LocalDate.of(2020, 6, 30)),
                  new VatRatePeriod("5", LocalDate.of(2020, 7, 1), LocalDate.of(2020, 12, 31)),
                  new VatRatePeriod("7", LocalDate.of(2021, 1, 1), null))));

  /**
   * Finds the period that contains a day.
   *
   * @param day the day
   * @return the period, or empty if the kind does not apply on that day
   */
  public Optional<VatRatePeriod> periodOn(LocalDate day) {
    return periods.stream().filter(period -> period.contains(day)).findFirst();
  }

  /**
   * The rates that apply on a day, in the order of the kinds (008 FR-005). The preselected kind
   * stays preselected; if it does not apply that day, the first kind that applies is.
   *
   * @param kinds the kinds
   * @param day the day
   * @return one rate per kind that applies; empty if none does
   */
  public static List<VatRate> ratesOn(List<VatRateKind> kinds, LocalDate day) {
    List<VatRate> rates = new ArrayList<>();
    boolean preselectedApplies =
        kinds.stream().anyMatch(kind -> kind.preselected() && kind.periodOn(day).isPresent());
    for (VatRateKind kind : kinds) {
      Optional<VatRatePeriod> period = kind.periodOn(day);
      if (period.isEmpty()) {
        continue;
      }
      boolean preselected = preselectedApplies ? kind.preselected() : rates.isEmpty();
      rates.add(new VatRate(kind, period.get(), preselected));
    }
    return List.copyOf(rates);
  }

  /**
   * Describes a list of kinds as one text for the change history (006 data-model.md:
   * organisation_history.changes); contains no personal data.
   *
   * @param kinds the kinds
   * @return for example {@code "Allgemein (vorausgewählt): 19 % ab 01.01.2021 – Regelfall; …"}
   */
  public static String summary(List<VatRateKind> kinds) {
    return kinds.stream()
        .map(kind ->
            kind.label()
                + (kind.preselected() ? " (vorausgewählt)" : "")
                + ": "
                + kind.periods().stream()
                    .map(VatRatePeriod::summary)
                    .collect(Collectors.joining(", "))
                + (kind.note() == null ? "" : " – " + kind.note()))
        .collect(Collectors.joining("; "));
  }
}

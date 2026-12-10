package de.vera.next.organisation.internal;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * A VAT rate trusted persons can choose when a mandate becomes "optierend" (008 FR-005, FR-012;
 * research R9). Checked by {@link VatRateValidation}.
 *
 * @param rate the rate in percent as plain decimal text with at most one decimal, for example
 *     {@code "19"} or {@code "5.5"}
 * @param label name and legal basis, in NFC
 * @param note when the rate applies, in NFC; {@code null} if none
 * @param preselected whether the rate is preselected; exactly one rate of a list is
 */
public record VatRate(String rate, String label, @Nullable String note, boolean preselected) {

  /**
   * The rates of the law in force on 2026-12-10, used until an administrator stores own rates
   * (decision of the product owner 2026-12-10).
   */
  public static final List<VatRate> LEGAL_DEFAULTS =
      List.of(
          new VatRate(
              "19",
              "Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)",
              "Regelfall: Gebäudeteile, Maschinen, Geräte, Vorräte, Leistungen wie Aufräumung.",
              true),
          new VatRate(
              "7",
              "Ermäßigter Steuersatz (§ 12 Abs. 2 Nr. 1 UStG, Anlage 2)",
              "Nur für bestimmte Gegenstände, z. B. Getreide, Kartoffeln, Gemüse, Futterpflanzen, "
                  + "Stroh, Hausrinder, Hausschweine, Hausschafe, Hausziegen, Hausgeflügel; nicht "
                  + "für Pferde.",
              false));

  /**
   * Describes a list of rates as one text for the change history (006 data-model.md:
   * organisation_history.changes); contains no personal data.
   *
   * @param rates the rates
   * @return for example {@code "19 % (vorausgewählt): …; 7 %: …"}
   */
  public static String summary(List<VatRate> rates) {
    return rates.stream()
        .map(r ->
            r.rate().replace('.', ',')
                + " %"
                + (r.preselected() ? " (vorausgewählt)" : "")
                + ": "
                + r.label()
                + (r.note() == null ? "" : " – " + r.note()))
        .collect(Collectors.joining("; "));
  }

  /**
   * Reads the rate as number.
   *
   * @return the rate in percent
   */
  public BigDecimal percent() {
    return new BigDecimal(rate);
  }
}

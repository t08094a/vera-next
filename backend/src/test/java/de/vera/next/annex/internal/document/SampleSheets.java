package de.vera.next.annex.internal.document;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Product information sheets with invented texts for tests (043 FR-015). */
public final class SampleSheets {

  /** Utility class. */
  private SampleSheets() {}

  /**
   * The fields of a short, complete sheet; may be changed.
   *
   * @return the fields
   */
  public static Map<SheetField, String> fields() {
    Map<SheetField, String> fields = new EnumMap<>(SheetField.class);
    fields.put(SheetField.COMPANY, "Musterverein VVaG, Sitz Musterstadt, Deutschland");
    fields.put(SheetField.STATUS, "Kleinerer Verein nach § 210 VAG");
    fields.put(SheetField.AUTHORITY, "Musteraufsicht, Aufsichtsplatz 1, 12345 Musterstadt");
    fields.put(SheetField.PRODUCT, "Musterversicherung");
    fields.put(SheetField.NOTICE, "Dieses Blatt gibt nur einen Überblick.");
    fields.put(SheetField.TYPE, "Es handelt sich um eine erfundene Versicherung.");
    fields.put(
        SheetField.INSURED, "# Gefahren\n- Sturm\n- Hagel\n\n# Zusätzlich möglich\n+ Glasbruch");
    fields.put(SheetField.NOT_INSURED, "- Vorsatz\n- Krieg");
    fields.put(SheetField.RESTRICTIONS, "- Selbstbehalt 100 €");
    fields.put(SheetField.AREA, "- In Musterland\nSonst nirgends.");
    fields.put(SheetField.OBLIGATIONS, "- Schäden melden");
    fields.put(SheetField.PAYMENT, "Einmal im Jahr.");
    fields.put(SheetField.TERM, "Ein Jahr.");
    fields.put(SheetField.CANCELLATION, "Schriftlich.");
    return fields;
  }

  /**
   * A short, complete sheet.
   *
   * @return the sheet
   */
  public static ProductSheet sheet() {
    return new ProductSheet(fields());
  }

  /**
   * A complete sheet with one other field.
   *
   * @param field the field
   * @param text its text
   * @return the sheet
   */
  public static ProductSheet with(SheetField field, String text) {
    Map<SheetField, String> fields = fields();
    fields.put(field, text);
    return new ProductSheet(fields);
  }

  /**
   * The fields as in the contract, by their names.
   *
   * @param fields the fields
   * @return names and texts
   */
  public static Map<String, Object> json(Map<SheetField, String> fields) {
    Map<String, Object> json = new LinkedHashMap<>();
    fields.forEach((field, text) -> json.put(field.key(), text));
    return json;
  }
}

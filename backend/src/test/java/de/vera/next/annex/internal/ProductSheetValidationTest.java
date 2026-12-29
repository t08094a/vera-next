package de.vera.next.annex.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.internal.AnnexBody.PlainText;
import de.vera.next.annex.internal.AnnexBody.Sheet;
import de.vera.next.annex.internal.document.SampleSheets;
import de.vera.next.annex.internal.document.SheetField;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;

/** The rules for the product information sheet (043 FR-010 to FR-013, plan T-S3, T-S4, T-S6). */
class ProductSheetValidationTest {

  private static final AnnexKind SHEET = AnnexKind.PRODUCT_INFORMATION;

  /** A complete sheet stays as entered; blanks at both ends of a field go. */
  @Test
  @DisplayName("vollständiges Blatt gilt, Leerraum am Rand entfällt")
  void valid() {
    Map<SheetField, String> fields = SampleSheets.fields();
    fields.put(SheetField.PRODUCT, " Musterversicherung \n");

    assertThat(AnnexBodyValidation.forPublishing(SHEET, 0L, null, fields))
        .isEqualTo(new Sheet(SampleSheets.sheet()));
    assertThat(AnnexBodyValidation.forSample(SHEET, null, fields))
        .isEqualTo(new Sheet(SampleSheets.sheet()));
  }

  /**
   * Every field is required.
   *
   * @param field the field
   */
  @ParameterizedTest
  @EnumSource(SheetField.class)
  @DisplayName("jedes Feld ist Pflicht")
  void required(SheetField field) {
    FieldError expected = new FieldError("sheet." + field.key(), "REQUIRED");
    assertThat(errors(field, " \n")).containsExactly(expected);

    Map<SheetField, @Nullable String> fields = new HashMap<>(SampleSheets.fields());
    fields.remove(field);
    assertThat(errors(fields)).containsExactly(expected);
    fields.put(field, null);
    assertThat(errors(fields)).containsExactly(expected);
  }

  /** All errors come at once, in the order of the form (SC-003). */
  @Test
  @DisplayName("alle fehlenden Felder zusammen")
  void allAtOnce() {
    assertThat(errors(Map.of())).hasSize(14).allMatch(error -> error.code().equals("REQUIRED"));
  }

  /**
   * The limits of data-model.md, spelled out here so that a change is noticed.
   *
   * @param field the field
   */
  @ParameterizedTest
  @EnumSource(SheetField.class)
  @DisplayName("Höchstlänge und Zeilen je Feld")
  void limits(SheetField field) {
    int length =
        switch (field) {
          case COMPANY, STATUS, AUTHORITY -> 200;
          case PRODUCT -> 150;
          case NOTICE -> 500;
          default -> 5_000;
        };
    int lines =
        switch (field) {
          case COMPANY, STATUS, AUTHORITY, PRODUCT -> 1;
          case NOTICE -> 10;
          default -> 200;
        };
    String name = "sheet." + field.key();
    String longest = "- " + "x".repeat(length - 2);
    assertThat(errors(field, longest)).isEmpty();
    assertThat(errors(field, longest + "x")).containsExactly(new FieldError(name, "TOO_LONG"));
    String most = "- x" + "\nx".repeat(lines - 1);
    assertThat(errors(field, most)).isEmpty();
    assertThat(errors(field, most + "\nx")).containsExactly(new FieldError(name, "TOO_MANY_LINES"));
  }

  /** The whole sheet has at most 20,000 characters. */
  @Test
  @DisplayName("zusammen höchstens 20.000 Zeichen")
  void totalLength() {
    Map<SheetField, @Nullable String> fields = new HashMap<>();
    for (SheetField field : SheetField.values()) {
      fields.put(field, "- x");
    }
    for (SheetField field :
        List.of(SheetField.TYPE, SheetField.INSURED, SheetField.NOT_INSURED, SheetField.AREA)) {
      fields.put(field, "- " + "x".repeat(4_990));
    }
    assertThat(errors(fields)).isEmpty();
    fields.put(SheetField.TERM, "- x" + "x".repeat(3));
    assertThat(errors(fields)).containsExactly(new FieldError("sheet", "TOO_LONG"));
  }

  /** What cannot be printed is refused, also at an end (T-S3). */
  @Test
  @DisplayName("nicht druckbare Zeichen: INVALID_CHARACTERS")
  void characters() {
    for (String character : List.of("\t", "\r", "\u202e", "Ł", "\ud83d\ude00", "\ufeff")) {
      FieldError expected = new FieldError("sheet.term", "INVALID_CHARACTERS");
      assertThat(errors(SheetField.TERM, "a" + character + "b")).containsExactly(expected);
      assertThat(errors(SheetField.TERM, "a" + character)).containsExactly(expected);
    }
  }

  /**
   * The four sections with a coloured sign need an item; an optional cover is none (FR-011).
   *
   * @param field the section
   */
  @ParameterizedTest
  @EnumSource(names = {"INSURED", "NOT_INSURED", "RESTRICTIONS", "AREA"})
  @DisplayName("Abschnitte mit Zeichen brauchen einen Punkt")
  void itemRequired(SheetField field) {
    FieldError expected = new FieldError("sheet." + field.key(), "ITEM_REQUIRED");
    for (String text : List.of("Text", "-Text", "a - b", "+ Text", "- \nText", "# - Text")) {
      assertThat(errors(field, text)).as(text).containsExactly(expected);
    }
    assertThat(errors(field, "Text\n- Punkt")).isEmpty();
  }

  /**
   * The other fields need no item.
   *
   * @param field the field
   */
  @ParameterizedTest
  @EnumSource(
      mode = Mode.EXCLUDE,
      names = {"INSURED", "NOT_INSURED", "RESTRICTIONS", "AREA"})
  @DisplayName("übrige Felder kommen ohne Punkt aus")
  void itemOptional(SheetField field) {
    assertThat(errors(field, "Text")).isEmpty();
  }

  /** The product information takes only a sheet, every other annex only a text (FR-013, T-S6). */
  @Test
  @DisplayName("Blatt nur beim Produktinformationsblatt, Text nur bei den übrigen")
  void kinds() {
    Map<SheetField, String> fields = SampleSheets.fields();
    assertThat(errors(() -> AnnexBodyValidation.forPublishing(SHEET, 0L, "Text", null)))
        .containsExactly(
            new FieldError("text", "NOT_ALLOWED"), new FieldError("sheet", "REQUIRED"));
    assertThat(errors(() -> AnnexBodyValidation.forSample(SHEET, "Text", fields)))
        .containsExactly(new FieldError("text", "NOT_ALLOWED"));
    assertThat(
            errors(() -> AnnexBodyValidation.forSample(AnnexKind.PRIVACY_NOTICE, "Text", fields)))
        .containsExactly(new FieldError("sheet", "NOT_ALLOWED"));
    assertThat(AnnexBodyValidation.forSample(AnnexKind.PRIVACY_NOTICE, "Text", null))
        .isEqualTo(new PlainText("Text"));
  }

  /** The version read before is checked together with the sheet. */
  @Test
  @DisplayName("gelesene Fassung ist Pflicht und ab 0")
  void version() {
    Map<SheetField, String> fields = SampleSheets.fields();
    assertThat(errors(() -> AnnexBodyValidation.forPublishing(SHEET, null, null, fields)))
        .containsExactly(new FieldError("version", "REQUIRED"));
    assertThat(errors(() -> AnnexBodyValidation.forPublishing(SHEET, -1L, null, fields)))
        .containsExactly(new FieldError("version", "OUT_OF_RANGE"));
  }

  /** Texts stay out of logs (T-S7). */
  @Test
  @DisplayName("toString nennt keinen Text")
  void safeToString() {
    assertThat(new Sheet(SampleSheets.sheet()) + " " + new PlainText("geheim"))
        .doesNotContain("Muster", "geheim");
  }

  /**
   * The errors of a sheet with one other field.
   *
   * @param field the field
   * @param text its text
   * @return the errors
   */
  private static List<FieldError> errors(SheetField field, String text) {
    Map<SheetField, @Nullable String> fields = new HashMap<>(SampleSheets.fields());
    fields.put(field, text);
    return errors(fields);
  }

  /**
   * The errors of a sheet.
   *
   * @param fields the fields
   * @return the errors
   */
  private static List<FieldError> errors(Map<SheetField, ? extends @Nullable String> fields) {
    return errors(() -> AnnexBodyValidation.forSample(SHEET, null, fields));
  }

  /**
   * The errors of a check.
   *
   * @param check the check
   * @return the errors, empty if it passes
   */
  private static List<FieldError> errors(
      org.assertj.core.api.ThrowableAssert.ThrowingCallable check) {
    ValidationFailedException failure =
        catchThrowableOfType(ValidationFailedException.class, check);
    return failure == null ? List.of() : failure.errors();
  }
}

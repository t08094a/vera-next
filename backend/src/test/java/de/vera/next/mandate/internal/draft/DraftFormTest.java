package de.vera.next.mandate.internal.draft;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Allowlist of the values of a draft (025 FR-010, research R3). */
class DraftFormTest {

  /**
   * Every form has fields; the two mandate forms share theirs.
   *
   * @param form the form
   */
  @ParameterizedTest
  @EnumSource(DraftForm.class)
  @DisplayName("jedes Formular hat eine Feldliste")
  void everyFormHasFields(DraftForm form) {
    assertThat(form.fields()).isNotEmpty();
    assertThat(DraftForm.MANDATE_CREATE.fields()).isEqualTo(DraftForm.MANDATE_EDIT.fields());
  }

  /** Half finished and professionally invalid inputs are accepted; no business rules apply. */
  @Test
  @DisplayName("halbe und fachlich ungültige Eingaben sind erlaubt")
  void halfFinishedInputs() {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("company", "");
    values.put("firstName", "Hans");
    values.put("lastName", "");
    values.put("iban", "DE12 3456");
    values.put("postalCode", "123");
    values.put("validFrom", "31.02.");
    values.put("sums.deadStock", "12,");
    values.put("directDebit", true);
    values.put("publicNote", "Zeile 1\nZeile 2");

    assertThat(DraftForm.MANDATE_EDIT.check(values)).isEmpty();
  }

  /** An unknown field is refused without naming it, so the answer never echoes input. */
  @Test
  @DisplayName("unbekanntes Feld wird abgewiesen, ohne es zu nennen")
  void unknownField() {
    assertThat(DraftForm.BUILDING.check(Map.of("<script>", "x")))
        .containsExactly(new FieldError("values", "UNKNOWN_FIELD"));
    assertThat(DraftForm.BUILDING.check(Map.of("title", "x")))
        .containsExactly(new FieldError("values", "UNKNOWN_FIELD"));
  }

  /** A sum key exists only for the known sums. */
  @Test
  @DisplayName("Pfadschlüssel nur für bekannte Summen")
  void sumKeys() {
    assertThat(DraftForm.MANDATE_CREATE.check(Map.of("sums.livestock", "1"))).isEmpty();
    assertThat(DraftForm.MANDATE_CREATE.check(Map.of("sums.unknown", "1")))
        .containsExactly(new FieldError("values", "UNKNOWN_FIELD"));
  }

  /** Longer than allowed is refused with the field name. */
  @Test
  @DisplayName("zu lang wird abgewiesen")
  void tooLong() {
    assertThat(DraftForm.BUILDING.check(Map.of("name", "x".repeat(100)))).isEmpty();
    assertThat(DraftForm.BUILDING.check(Map.of("name", "x".repeat(101))))
        .containsExactly(new FieldError("values.name", "TOO_LONG"));
    assertThat(DraftForm.POSITION.check(Map.of("vin", "x".repeat(18))))
        .containsExactly(new FieldError("values.vin", "TOO_LONG"));
  }

  /** 028: the three name fields replace {@code name}, each up to 200 characters. */
  @Test
  @DisplayName("028: Firma, Vorname, Nachname je 200 Zeichen; „name“ unbekannt")
  void nameFields() {
    for (String field : new String[] {"company", "firstName", "lastName"}) {
      assertThat(DraftForm.MANDATE_CREATE.check(Map.of(field, "x".repeat(200)))).isEmpty();
      assertThat(DraftForm.MANDATE_CREATE.check(Map.of(field, "x".repeat(201))))
          .containsExactly(new FieldError("values." + field, "TOO_LONG"));
    }
    assertThat(DraftForm.MANDATE_CREATE.check(Map.of("name", "x")))
        .containsExactly(new FieldError("values", "UNKNOWN_FIELD"));
  }

  /** Length counts characters, not UTF-16 units. */
  @Test
  @DisplayName("Länge zählt Zeichen")
  void lengthCountsCharacters() {
    assertThat(DraftForm.BUILDING.check(Map.of("name", "😀".repeat(100)))).isEmpty();
  }

  /**
   * Control and format characters are refused; line breaks only in multi-line fields.
   *
   * @param text the refused text
   */
  @ParameterizedTest
  @ValueSource(strings = {"a\u0000b", "a\u001bb", "a\u202eb", "a\nb", "a\rb", "a\tb"})
  @DisplayName("Steuerzeichen und Zeilenumbruch in einzeiligen Feldern abgewiesen")
  void controlCharacters(String text) {
    assertThat(DraftForm.POSITION.check(Map.of("title", text)))
        .containsExactly(new FieldError("values.title", "INVALID_CHARACTERS"));
  }

  /** A line break is allowed in remarks and descriptions. */
  @Test
  @DisplayName("Zeilenumbruch in mehrzeiligen Feldern erlaubt")
  void lineBreakInMultiline() {
    assertThat(DraftForm.POSITION.check(Map.of("description", "a\r\nb"))).isEmpty();
    assertThat(DraftForm.POSITION.check(Map.of("description", "a\u0007b")))
        .containsExactly(new FieldError("values.description", "INVALID_CHARACTERS"));
  }

  /** Text fields take text and switches take truth values only. */
  @Test
  @DisplayName("falscher Typ wird abgewiesen")
  void wrongType() {
    assertThat(DraftForm.MANDATE_EDIT.check(Map.of("directDebit", "true")))
        .containsExactly(new FieldError("values.directDebit", "INVALID_TYPE"));
    assertThat(DraftForm.MANDATE_EDIT.check(Map.of("lastName", true)))
        .containsExactly(new FieldError("values.lastName", "INVALID_TYPE"));
    assertThat(DraftForm.MANDATE_EDIT.check(Map.of("lastName", 12)))
        .containsExactly(new FieldError("values.lastName", "INVALID_TYPE"));
    Map<String, Object> withNull = new HashMap<>();
    withNull.put("lastName", null);
    assertThat(DraftForm.MANDATE_EDIT.check(withNull))
        .containsExactly(new FieldError("values.lastName", "INVALID_TYPE"));
    assertThat(DraftForm.MANDATE_EDIT.check(Map.of("lastName", Map.of("a", "b"))))
        .containsExactly(new FieldError("values.lastName", "INVALID_TYPE"));
  }

  /** More than 80 fields are refused as a whole. */
  @Test
  @DisplayName("mehr als 80 Felder werden abgewiesen")
  void tooManyFields() {
    Map<String, Object> values = new HashMap<>();
    for (int i = 0; i <= DraftForm.MAX_FIELDS; i++) {
      values.put("f" + i, "x");
    }
    assertThat(DraftForm.POSITION.check(values))
        .containsExactly(new FieldError("values", "TOO_MANY_FIELDS"));
  }

  /** The forms of objects need an object or a new one; the mandate forms none. */
  @Test
  @DisplayName("Formulare mit und ohne Objekt")
  void objects() {
    assertThat(DraftForm.MANDATE_CREATE.createsMandate()).isTrue();
    assertThat(DraftForm.MANDATE_EDIT.createsMandate()).isFalse();
    assertThat(DraftForm.MANDATE_EDIT.hasObject()).isFalse();
    assertThat(DraftForm.POSITION.hasObject()).isTrue();
    assertThat(DraftForm.BUILDING.hasObject()).isTrue();
    assertThat(DraftForm.POSITION_GROUP.hasObject()).isTrue();
  }
}

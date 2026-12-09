package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.organisation.internal.OrganisationInput.ContactInput;
import de.vera.next.organisation.internal.OrganisationValidation.ValidDetails;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Allowlists of the organisation input (006 FR-006, FR-007, research R5, plan T-O2, T-O3). */
class OrganisationInputTest {

  private static final ContactInput CONTACT =
      new ContactInput("Geschäftsstelle", "zugang@example.org", null);

  /** gültige Angaben werden angenommen, Werte in NFC. */
  @Test
  @DisplayName("gültige Angaben werden angenommen, Werte in NFC")
  void acceptsValidInput() {
    String decomposed = "Versicherungsverein für Brandfälle Buchheim";

    ValidDetails details =
        OrganisationValidation.forCreation(
            new OrganisationInput(
                decomposed,
                "Brand & Sturm „Test“",
                new ContactInput("Geschäftsstelle (Frau Muster)", null, "+49 (0)9123/45-67"),
                null));

    assertThat(details.name()).isEqualTo("Versicherungsverein für Brandfälle Buchheim");
    assertThat(details.shortName()).isEqualTo("Brand & Sturm „Test“");
    assertThat(details.accessContact().phone()).isEqualTo("+49 (0)9123/45-67");
    assertThat(details.accessContact().email()).isNull();
  }

  /** Grenzwerte der Längen. */
  @Test
  @DisplayName("Grenzwerte der Längen")
  void lengthLimits() {
    assertThat(codes(input("abc", "ab"))).isEmpty();
    assertThat(codes(input("x".repeat(150), "y".repeat(30)))).isEmpty();
    assertThat(codes(input("ab", "ab"))).containsExactly(new FieldError("name", "TOO_SHORT"));
    assertThat(codes(input("x".repeat(151), "ab")))
        .containsExactly(new FieldError("name", "TOO_LONG"));
    assertThat(codes(input("abc", "a"))).containsExactly(new FieldError("shortName", "TOO_SHORT"));
    assertThat(codes(input("abc", "y".repeat(31))))
        .containsExactly(new FieldError("shortName", "TOO_LONG"));
  }

  /**
   * Markup, Steuer-, Format- und sonstige Zeichen abgewiesen.
   *
   * @param value the refused text
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "<script>alert(1)</script>",
        "<b>Verein</b>",
        "Verein\nzwei",
        "Verein\tzwei",
        "Verein\u0000",
        "Verein\u200B",
        "Verein\uE000",
        "Verein; DROP",
        "Verein {x}",
        "Verein $where",
        "javascript:alert(1)",
        "Verein 😀"
      })
  @DisplayName("Markup, Steuer-, Format- und sonstige Zeichen abgewiesen")
  void refusesDangerousCharacters(String value) {
    assertThat(codes(input(value, "Kurz")))
        .containsExactly(new FieldError("name", "INVALID_CHARACTERS"));
    assertThat(codes(input("Verein", value.length() > 30 ? value.substring(0, 30) : value)))
        .extracting(FieldError::field)
        .containsExactly("shortName");
  }

  /** Richtungssteuerzeichen abgewiesen. */
  @Test
  @DisplayName("Richtungssteuerzeichen abgewiesen")
  void refusesBidirectionalControls() {
    for (int control : new int[] {0x202A, 0x202E, 0x2066, 0x2069, 0x200F}) {
      String value = "Verein " + (char) control + "niereve";
      assertThat(codes(input(value, "Kurz")))
          .containsExactly(new FieldError("name", "INVALID_CHARACTERS"));
    }
  }

  /**
   * Leerzeichen am Rand und doppelt abgewiesen, nicht korrigiert.
   *
   * @param value the refused text
   */
  @ParameterizedTest
  @ValueSource(strings = {" Verein", "Verein ", "Ver  ein"})
  @DisplayName("Leerzeichen am Rand und doppelt abgewiesen, nicht korrigiert")
  void refusesSpaces(String value) {
    assertThat(codes(input(value, "Kurz")))
        .containsExactly(new FieldError("name", "INVALID_SPACES"));
  }

  /** Kontakt: Pflicht, mindestens E-Mail oder Telefon, Formate. */
  @Test
  @DisplayName("Kontakt: Pflicht, mindestens E-Mail oder Telefon, Formate")
  void contactRules() {
    assertThat(codes(new OrganisationInput("Verein", "Kurz", null, null)))
        .containsExactly(new FieldError("accessContact", "REQUIRED"));
    assertThat(codes(contact(new ContactInput("Büro", null, null))))
        .containsExactly(new FieldError("accessContact", "EMAIL_OR_PHONE_REQUIRED"));
    assertThat(codes(contact(new ContactInput(null, "a@example.org", null))))
        .containsExactly(new FieldError("accessContact.label", "REQUIRED"));
    for (String email :
        List.of("", "a", "a@b", "a@[127.0.0.1]", "a b@example.org", "ä@example.org", "<a@x.de>")) {
      assertThat(codes(contact(new ContactInput("Büro", email, null))))
          .as(email)
          .containsExactly(new FieldError("accessContact.email", "INVALID_FORMAT"));
    }
    assertThat(codes(contact(new ContactInput("Büro", "a".repeat(64) + "@example.org", null))))
        .isEmpty();
    for (String phone : List.of("", "1234", "+49 12", "0911-abc", "+49 911 1234 javascript")) {
      assertThat(codes(contact(new ContactInput("Büro", null, phone))))
          .as(phone)
          .containsExactly(new FieldError("accessContact.phone", "INVALID_FORMAT"));
    }
  }

  /** Version: bei Anlage verboten, bei Änderung Pflicht und nicht negativ. */
  @Test
  @DisplayName("Version: bei Anlage verboten, bei Änderung Pflicht und nicht negativ")
  void versionRules() {
    OrganisationInput withVersion = new OrganisationInput("Verein", "Kurz", CONTACT, 3L);
    OrganisationInput withoutVersion = new OrganisationInput("Verein", "Kurz", CONTACT, null);

    assertThat(codes(withVersion)).containsExactly(new FieldError("version", "NOT_ALLOWED"));
    assertThat(changeCodes(withoutVersion)).containsExactly(new FieldError("version", "REQUIRED"));
    assertThat(changeCodes(new OrganisationInput("Verein", "Kurz", CONTACT, -1L)))
        .containsExactly(new FieldError("version", "OUT_OF_RANGE"));
    assertThat(changeCodes(withVersion)).isEmpty();
  }

  /** Fehler aller Felder auf einmal, ohne Eingabewerte. */
  @Test
  @DisplayName("Fehler aller Felder auf einmal, ohne Eingabewerte")
  void reportsAllFieldsWithoutValues() {
    assertThatThrownBy(() ->
            OrganisationValidation.forCreation(
                new OrganisationInput("<x>", null, new ContactInput("B", "x", null), null)))
        .isInstanceOf(ValidationFailedException.class)
        .hasMessageNotContaining("<x>")
        .satisfies(e ->
            assertThat(((ValidationFailedException) e).errors())
                .extracting(FieldError::field)
                .containsExactly(
                    "name", "shortName", "accessContact.label", "accessContact.email"));
  }

  /** Eingaben erscheinen nicht in toString. */
  @Test
  @DisplayName("Eingaben erscheinen nicht in toString")
  void hidesValuesInToString() {
    OrganisationInput input = input("Geheimverein", "Geheim");

    assertThat(input.toString()).doesNotContain("Geheim").doesNotContain("zugang@");
    assertThat(CONTACT.toString()).doesNotContain("zugang@");
  }

  /**
   * Input with the valid contact.
   *
   * @param name the name
   * @param shortName the short name
   * @return the input
   */
  private static OrganisationInput input(String name, String shortName) {
    return new OrganisationInput(name, shortName, CONTACT, null);
  }

  /**
   * Input with valid names.
   *
   * @param contact the contact
   * @return the input
   */
  private static OrganisationInput contact(ContactInput contact) {
    return new OrganisationInput("Verein", "Kurz", contact, null);
  }

  /**
   * Errors of a creation.
   *
   * @param input the input
   * @return the errors, empty if valid
   */
  private static List<FieldError> codes(OrganisationInput input) {
    return errors(() -> OrganisationValidation.forCreation(input));
  }

  /**
   * Errors of a change.
   *
   * @param input the input
   * @return the errors, empty if valid
   */
  private static List<FieldError> changeCodes(OrganisationInput input) {
    return errors(() -> OrganisationValidation.forChange(input));
  }

  /**
   * Runs a check and collects its errors.
   *
   * @param check the check
   * @return the errors, empty if valid
   */
  private static List<FieldError> errors(Runnable check) {
    try {
      check.run();
      return List.of();
    } catch (ValidationFailedException e) {
      return e.errors();
    }
  }
}

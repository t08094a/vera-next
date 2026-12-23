package de.vera.next.trustedperson.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import de.vera.next.trustedperson.internal.DetailsInput.AddressInput;
import de.vera.next.trustedperson.internal.DetailsInput.BankAccountInput;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks of the details of a trusted person (023 FR-004; data-model.md: TrustedPersonDetails.name,
 * .phone, .mobile, .email, .address, .bankAccount): field errors instead of corrections, limits and
 * malicious input (Constitution II).
 */
class TrustedPersonDetailsValidationTest {

  /** A valid IBAN (Bundesbank example). */
  private static final String IBAN = "DE02120300000000202051";

  /** All details at their longest are accepted and trimmed. */
  @Test
  @DisplayName("alle Angaben an der Grenze werden angenommen und getrimmt")
  void acceptsLongestDetails() {
    TrustedPersonDetails details =
        TrustedPersonDetailsValidation.validate(
            new DetailsInput(
                "  " + "N".repeat(200) + "  ",
                "+49 (9123) 45-67/8" + "0".repeat(12),
                "0".repeat(30),
                "a".repeat(240) + "@example.org",
                new AddressInput("S".repeat(200), "H".repeat(20), "91234", "O".repeat(200)),
                new BankAccountInput("K".repeat(200), IBAN),
                0L));

    assertThat(details.name()).hasSize(200);
    assertThat(details.phone()).hasSize(30);
    assertThat(details.email()).hasSize(252);
    assertThat(details.address()).isNotNull();
    assertThat(details.bankAccount()).isNotNull();
  }

  /** Only name and phone are required; the rest may be missing (FR-002). */
  @Test
  @DisplayName("nur Name und Telefon sind Pflicht")
  void requiresNameAndPhone() {
    TrustedPersonDetails details =
        TrustedPersonDetailsValidation.validate(input("Max Mustermann", "09123 4567"));

    assertThat(details.mobile()).isNull();
    assertThat(details.email()).isNull();
    assertThat(details.address()).isNull();
    assertThat(details.bankAccount()).isNull();
    assertThat(errors(input(null, "   ")))
        .containsExactlyInAnyOrder(
            new FieldError("name", "REQUIRED"), new FieldError("phone", "REQUIRED"));
  }

  /** Over the limits each field is refused with LENGTH. */
  @Test
  @DisplayName("zu lange Angaben werden mit LENGTH abgelehnt")
  void refusesTooLong() {
    DetailsInput input =
        new DetailsInput(
            "N".repeat(201),
            "1".repeat(31),
            "1".repeat(31),
            "a".repeat(250) + "@example.org",
            new AddressInput("S".repeat(201), "H".repeat(21), "91234", "O".repeat(201)),
            new BankAccountInput("K".repeat(201), IBAN),
            0L);

    assertThat(errors(input))
        .containsExactlyInAnyOrder(
            new FieldError("name", "LENGTH"),
            new FieldError("phone", "LENGTH"),
            new FieldError("mobile", "LENGTH"),
            new FieldError("email", "LENGTH"),
            new FieldError("address.street", "LENGTH"),
            new FieldError("address.houseNumber", "LENGTH"),
            new FieldError("address.city", "LENGTH"),
            new FieldError("bankAccount.accountHolder", "LENGTH"));
  }

  /**
   * Control characters and line breaks are never accepted, not even in the name (T-V5).
   *
   * @param name a name with a forbidden character
   */
  @ParameterizedTest
  @ValueSource(
      strings = {"Max\nMustermann", "Max\rMustermann", "Max\u0000", "Max\u0007", "\u202eM"})
  @DisplayName("Steuerzeichen und Zeilenumbrüche im Namen werden abgelehnt")
  void refusesControlCharacters(String name) {
    assertThat(errors(input(name, "09123 4567")))
        .containsExactly(new FieldError("name", "INVALID_CHARACTERS"));
  }

  /** Markup is ordinary text: stored as entered and encoded on output (T-V5). */
  @Test
  @DisplayName("HTML und Skript im Namen bleiben Text")
  void keepsMarkupAsText() {
    TrustedPersonDetails details =
        TrustedPersonDetailsValidation.validate(input("<script>alert(1)</script>", "09123 4567"));

    assertThat(details.name()).isEqualTo("<script>alert(1)</script>");
  }

  /**
   * Phone and mobile allow digits, spaces and + - / ( ) only.
   *
   * @param phone a phone number with a forbidden character
   */
  @ParameterizedTest
  @ValueSource(strings = {"0912a", "0912;1", "0912.4567", "' OR 1=1"})
  @DisplayName("Telefon mit anderen Zeichen wird abgelehnt")
  void refusesPhoneCharacters(String phone) {
    assertThat(errors(input("Max", phone)))
        .containsExactly(new FieldError("phone", "INVALID_CHARACTERS"));
  }

  /**
   * An e-mail address needs one @ and a domain with a dot.
   *
   * @param email an implausible address
   */
  @ParameterizedTest
  @ValueSource(strings = {"max", "max@", "max@example", "max mustermann@example.org", "a@b@c.de"})
  @DisplayName("ungültige E-Mail wird mit FORMAT abgelehnt")
  void refusesEmailFormat(String email) {
    DetailsInput input = new DetailsInput("Max", "09123", null, email, null, null, 0L);

    assertThat(errors(input)).containsExactly(new FieldError("email", "FORMAT"));
  }

  /** An address is accepted completely or not at all; a four-digit postal code is refused. */
  @Test
  @DisplayName("Anschrift ganz oder gar nicht; PLZ genau fünf Ziffern")
  void refusesPartialAddress() {
    DetailsInput partial =
        new DetailsInput(
            "Max",
            "09123",
            null,
            null,
            new AddressInput("Hauptstr.", null, "9123", null),
            null,
            0L);

    assertThat(errors(partial))
        .containsExactlyInAnyOrder(
            new FieldError("address.houseNumber", "REQUIRED"),
            new FieldError("address.postalCode", "FORMAT"),
            new FieldError("address.city", "REQUIRED"));
    DetailsInput empty =
        new DetailsInput(
            "Max", "09123", null, null, new AddressInput(" ", null, "", null), null, 0L);
    assertThat(TrustedPersonDetailsValidation.validate(empty).address()).isNull();
  }

  /** Account holder and IBAN only together. */
  @Test
  @DisplayName("Kontoinhaber und IBAN nur gemeinsam")
  void refusesPartialBankAccount() {
    assertThat(errors(bank("Max Mustermann", null)))
        .containsExactly(new FieldError("bankAccount.iban", "REQUIRED"));
    assertThat(errors(bank(null, IBAN)))
        .containsExactly(new FieldError("bankAccount.accountHolder", "REQUIRED"));
    assertThat(TrustedPersonDetailsValidation.validate(bank(" ", "")).bankAccount()).isNull();
  }

  /** Spaces between groups of four are an input format, not a correction (FR-004). */
  @Test
  @DisplayName("IBAN in Vierergruppen wird ohne Leerzeichen gespeichert")
  void acceptsIbanInGroups() {
    TrustedPersonDetails details =
        TrustedPersonDetailsValidation.validate(
            bank("Max Mustermann", "DE02 1203 0000 0000 2020 51"));

    assertThat(details.bankAccount()).isNotNull();
    assertThat(details.bankAccount().iban()).isEqualTo(IBAN);
  }

  /**
   * IBANs with a wrong check digit, lower case or other characters are refused with the code of the
   * IBAN check (007).
   *
   * @param iban an invalid IBAN
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "DE02120300000000202052",
        "de02120300000000202051",
        "DE02-1203-0000-0000-2020-51",
        "XX02120300000000202051",
        "DE0212030000000020205",
        "DE02  1203 0000 0000 2020 51"
      })
  @DisplayName("ungültige IBAN wird abgelehnt, auch in Kleinbuchstaben")
  void refusesInvalidIban(String iban) {
    assertThat(errors(bank("Max Mustermann", iban)))
        .singleElement()
        .extracting(FieldError::field)
        .isEqualTo("bankAccount.iban");
  }

  /** Field errors never carry the entered value (FR-009). */
  @Test
  @DisplayName("Fehler nennen nie den eingegebenen Wert")
  void errorsWithoutValues() {
    assertThatThrownBy(() -> TrustedPersonDetailsValidation.validate(input("Max\n", "geheim")))
        .isInstanceOf(ValidationFailedException.class)
        .hasMessageNotContaining("geheim");
  }

  /**
   * Input with name and phone only.
   *
   * @param name the name
   * @param phone the phone number
   * @return the input
   */
  private static DetailsInput input(@Nullable String name, @Nullable String phone) {
    return new DetailsInput(name, phone, null, null, null, null, 0L);
  }

  /**
   * Input with a bank account.
   *
   * @param holder the account holder
   * @param iban the IBAN
   * @return the input
   */
  private static DetailsInput bank(@Nullable String holder, @Nullable String iban) {
    return new DetailsInput(
        "Max", "09123", null, null, null, new BankAccountInput(holder, iban), 0L);
  }

  /**
   * The field errors of an input.
   *
   * @param input the input
   * @return the errors; empty if valid
   */
  private static java.util.List<FieldError> errors(DetailsInput input) {
    try {
      TrustedPersonDetailsValidation.validate(input);
    } catch (ValidationFailedException failed) {
      return failed.errors();
    }
    return java.util.List.of();
  }
}

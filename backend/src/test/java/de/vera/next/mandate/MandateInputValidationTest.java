package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.mandate.internal.validation.ValidatedMandate;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.ContactInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of every rule of data-model.md: MandateContent and mandates.documentsHandedOverOn (tasks.md
 * T058; FR-016, FR-017, FR-022, FR-070, FR-071, SC-018; Constitution II).
 *
 * <p>Includes boundary values, malformed and malicious inputs. Today is 2026-11-29 in Berlin.
 */
class MandateInputValidationTest {

  /** Now: 2026-11-29, 10:00 in Berlin. */
  private static final Instant NOW = Instant.parse("2026-11-29T09:00:00Z");

  private final MandateInputValidator validator =
      new MandateInputValidator(Clock.fixed(NOW, ZoneOffset.UTC));

  /**
   * Checks an input of a mandate created now.
   *
   * @param input the input
   * @return the result
   */
  private ValidatedMandate validate(MandateInput input) {
    return validator.validate(input, NOW);
  }

  /**
   * Returns the field errors of an input.
   *
   * @param input the input
   * @return the errors
   */
  private List<FieldError> errors(MandateInput input) {
    try {
      validate(input);
    } catch (ValidationFailedException failure) {
      return failure.errors();
    }
    throw new AssertionError("expected field errors");
  }

  /**
   * Changes the policyholder name of the valid input.
   *
   * @param name the name
   * @return the input
   */
  private static MandateInput withName(@Nullable String name) {
    MandateInput v = MandateTestData.valid();
    return copy(
        v, new PolicyholderInput(null, null, name, v.policyholder().contact()), v.address());
  }

  /**
   * Copies the valid input with another policyholder and address.
   *
   * @param v the base
   * @param policyholder the policyholder
   * @param address the address
   * @return the copy
   */
  private static MandateInput copy(
      MandateInput v, @Nullable PolicyholderInput policyholder, @Nullable AddressInput address) {
    return new MandateInput(
        policyholder,
        address,
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * Copies the valid input with changed dates, notes and choices.
   *
   * @param change the change of a builder
   * @return the copy
   */
  private static MandateInput with(UnaryOperator<Builder> change) {
    return change.apply(new Builder(MandateTestData.valid())).build();
  }

  /** A complete input is accepted; texts are trimmed. */
  @Test
  @DisplayName("gültige Eingabe wird angenommen, Ränder werden entfernt")
  void acceptsValidInput() {
    ValidatedMandate result = validate(withName("  " + MandateTestData.NAME + "\t"));

    MandateContent content = result.content();
    assertThat(content.policyholder().displayName()).isEqualTo(MandateTestData.NAME);
    assertThat(content.bankAccount()).isNotNull();
    assertThat(content.insuredSums().harvestValue()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(content.insuredSums().precautionaryCover()).isEqualByComparingTo("2000");
    assertThat(content.internalNote()).isEqualTo("interne Bemerkung\nzweite Zeile");
    assertThat(content.vatDeductible()).isNull();
    assertThat(result.documentsHandedOverOn()).isNull();
  }

  /**
   * Missing and blank required texts are named.
   *
   * @param blank the blank of the case
   */
  @ParameterizedTest
  @ValueSource(strings = {"", "   "})
  @DisplayName("leerer Name zählt als fehlend")
  void blankIsMissing(String blank) {
    assertThat(errors(withName(blank)))
        .containsExactlyInAnyOrder(
            new FieldError("policyholder.company", "REQUIRED"),
            new FieldError("policyholder.lastName", "REQUIRED"));
  }

  /**
   * Changes the three name fields of the valid input.
   *
   * @param company company
   * @param firstName first name
   * @param lastName last name
   * @return the input
   */
  private static MandateInput withNames(
      @Nullable String company, @Nullable String firstName, @Nullable String lastName) {
    MandateInput v = MandateTestData.valid();
    return copy(
        v,
        new PolicyholderInput(company, firstName, lastName, v.policyholder().contact()),
        v.address());
  }

  /** 028 FR-022: company, person or both; blank parts count as missing, edges are removed. */
  @Test
  @DisplayName("028: Firma, Person oder beides; leere Teile zählen als fehlend")
  void companyOrPerson() {
    assertThat(validate(withNames(" Huber GbR ", " ", "")).content().policyholder())
        .satisfies(holder -> {
          assertThat(holder.company()).isEqualTo("Huber GbR");
          assertThat(holder.firstName()).isNull();
          assertThat(holder.lastName()).isNull();
        });
    assertThat(
            validate(withNames("Huber GbR", " Hans", "Huber\t"))
                .content()
                .policyholder()
                .displayName())
        .isEqualTo("Huber GbR, Hans Huber");
  }

  /** 028 FR-022: a first name needs a last name, with and without a company. */
  @Test
  @DisplayName("028: Vorname ohne Nachnamen → Fehler nur am Nachnamen")
  void firstNameNeedsLastName() {
    FieldError missing = new FieldError("policyholder.lastName", "REQUIRED");

    assertThat(errors(withNames(null, "Hans", null))).containsExactly(missing);
    assertThat(errors(withNames("Huber GbR", "Hans", " "))).containsExactly(missing);
  }

  /** 028: the whole display fits the certificate, 200 characters including the separators. */
  @Test
  @DisplayName("028: Anzeige höchstens 200 Zeichen, Fehler an Firma, sonst am Nachnamen")
  void displayLimit() {
    // "ä" * 100 + ", " + "V" + " " + "n" * 96 are 200 characters.
    assertThat(
            validate(withNames("ä".repeat(100), "V", "n".repeat(96)))
                .content()
                .policyholder()
                .displayName())
        .hasSize(200);
    assertThat(errors(withNames("ä".repeat(100), "V", "n".repeat(97))))
        .containsExactly(new FieldError("policyholder.company", "TOO_LONG"));
    assertThat(errors(withNames(null, "V".repeat(100), "n".repeat(100))))
        .containsExactly(new FieldError("policyholder.lastName", "TOO_LONG"));
  }

  /** 028: each field has its own limit and refuses control characters; one error per field. */
  @Test
  @DisplayName("028: Länge und Steuerzeichen je Feld")
  void eachNameField() {
    assertThat(errors(withNames("x".repeat(201), "y".repeat(201), "z".repeat(201))))
        .containsExactlyInAnyOrder(
            new FieldError("policyholder.company", "LENGTH"),
            new FieldError("policyholder.firstName", "LENGTH"),
            new FieldError("policyholder.lastName", "LENGTH"));
    assertThat(errors(withNames("a\u0007", "b\u202e", "c\nd")))
        .containsExactlyInAnyOrder(
            new FieldError("policyholder.company", "INVALID_CHARACTERS"),
            new FieldError("policyholder.firstName", "INVALID_CHARACTERS"),
            new FieldError("policyholder.lastName", "INVALID_CHARACTERS"));
    assertThat(errors(withNames("Huber GbR", null, "z".repeat(201))))
        .containsExactly(new FieldError("policyholder.lastName", "LENGTH"));
  }

  /** Every required field is reported, all at once (FR-022). */
  @Test
  @DisplayName("alle Pflichtfelder werden gemeinsam benannt")
  void namesAllMissingFields() {
    MandateInput empty =
        new MandateInput(null, null, null, null, null, null, null, null, null, null, null);

    assertThat(errors(empty))
        .extracting(FieldError::field)
        .containsExactlyInAnyOrder(
            "policyholder.company",
            "policyholder.lastName",
            "address.street",
            "address.houseNumber",
            "address.postalCode",
            "address.city",
            "directDebit",
            "validFrom",
            "insuredSums.harvestValue",
            "insuredSums.deadStock",
            "insuredSums.deadStockCommercial",
            "insuredSums.deadStockSingleItems",
            "insuredSums.livestock",
            "insuredSums.householdContents",
            "insuredSums.precautionaryCover",
            "insuredSums.fireBrigadeCosts",
            "insuredSums.clearanceAndSalvageCosts");
  }

  /** Length limits are counted in characters, umlauts included. */
  @Test
  @DisplayName("Längengrenzen: 200 Zeichen ja, 201 nein")
  void lengthLimits() {
    assertThat(validate(withName("ä".repeat(200))).content().policyholder().displayName())
        .hasSize(200);
    assertThat(errors(withName("ä".repeat(201))))
        .containsExactly(new FieldError("policyholder.lastName", "LENGTH"));
  }

  /**
   * Limits of the address fields.
   *
   * @param field the field of the case
   * @param length the length of the case
   * @param code the code of the case
   */
  @ParameterizedTest
  @CsvSource({
    "street, 201, LENGTH",
    "houseNumber, 21, LENGTH",
    "city, 201, LENGTH",
  })
  @DisplayName("Längengrenzen der Adresse")
  void addressLimits(String field, int length, String code) {
    String value = "x".repeat(length);
    AddressInput a = MandateTestData.valid().address();
    AddressInput changed =
        switch (field) {
          case "street" -> new AddressInput(value, a.houseNumber(), a.postalCode(), a.city());
          case "houseNumber" -> new AddressInput(a.street(), value, a.postalCode(), a.city());
          default -> new AddressInput(a.street(), a.houseNumber(), a.postalCode(), value);
        };
    MandateInput v = MandateTestData.valid();

    assertThat(errors(copy(v, v.policyholder(), changed)))
        .containsExactly(new FieldError("address." + field, code));
  }

  /**
   * Postal codes are exactly five digits.
   *
   * @param postalCode the postalCode of the case
   */
  @ParameterizedTest
  @ValueSource(strings = {"1234", "123456", "12a45", "１２３４５"})
  @DisplayName("Postleitzahl genau fünf Ziffern")
  void postalCode(String postalCode) {
    MandateInput v = MandateTestData.valid();
    AddressInput a = v.address();

    assertThat(
            errors(
                copy(
                    v,
                    v.policyholder(),
                    new AddressInput(a.street(), a.houseNumber(), postalCode, a.city()))))
        .extracting(FieldError::field)
        .containsExactly("address.postalCode");
  }

  /**
   * Phone numbers allow digits, spaces and + - / ( ) only.
   *
   * @param phone the phone of the case
   * @param code the code of the case
   */
  @ParameterizedTest
  @CsvSource({
    "'+49 (0)89/123-45', ",
    "'089 123 abc', FORMAT",
    "'1234567890123456789012345678901', LENGTH",
  })
  @DisplayName("Telefon: zulässige Zeichen und Länge")
  void phone(String phone, @Nullable String code) {
    MandateInput v = MandateTestData.valid();
    MandateInput input =
        copy(
            v,
            new PolicyholderInput(
                null, null, MandateTestData.NAME, new ContactInput(null, phone, null)),
            v.address());

    if (code == null) {
      MandateContent.Contact contact = validate(input).content().policyholder().contact();
      assertThat(contact).isNotNull();
      assertThat(contact.mobile()).isEqualTo(phone);
    } else {
      assertThat(errors(input))
          .containsExactly(new FieldError("policyholder.contact.mobile", code));
    }
  }

  /**
   * E-mail addresses need a plausible format and at most 254 characters.
   *
   * @param email the email of the case
   */
  @ParameterizedTest
  @ValueSource(strings = {"erika", "erika@", "erika@example", "er ika@example.org", "a@b@c.de"})
  @DisplayName("E-Mail: ungültiges Format")
  void email(String email) {
    MandateInput v = MandateTestData.valid();
    MandateInput input =
        copy(
            v,
            new PolicyholderInput(
                null, null, MandateTestData.NAME, new ContactInput(null, null, email)),
            v.address());

    assertThat(errors(input))
        .containsExactly(new FieldError("policyholder.contact.email", "FORMAT"));
  }

  /** An empty contact counts as missing. */
  @Test
  @DisplayName("leere Kontaktdaten entfallen")
  void emptyContact() {
    MandateInput v = MandateTestData.valid();
    MandateInput input =
        copy(
            v,
            new PolicyholderInput(
                null, null, MandateTestData.NAME, new ContactInput(" ", "", null)),
            v.address());

    assertThat(validate(input).content().policyholder().contact()).isNull();
  }

  /**
   * IBANs: rules per SEPA country (007 FR-001, FR-003); all cases in {@code IbanRulesTest}.
   *
   * @param iban the iban of the case
   * @param code the code of the case
   */
  @ParameterizedTest
  @CsvSource({
    "DE89370400440532013000, ",
    "GB82WEST12345698765432, ",
    "DE89370400440532013001, INVALID_CHECKSUM",
    "DE8937040044053201300, INVALID_LENGTH",
    "de89370400440532013000, INVALID_CHARACTERS",
    "'DE89 3704 0044 0532 0130 00', INVALID_CHARACTERS",
    "'DE89370400440532013000;DROP', INVALID_CHARACTERS",
    "BR1800360305000010009795493C1, COUNTRY_NOT_ALLOWED",
    "DE89AB0400440532013000, INVALID_STRUCTURE",
  })
  @DisplayName("IBAN: Zeichen, Land, Länge, Aufbau und Prüfziffer")
  void iban(String iban, @Nullable String code) {
    MandateInput input = with(b -> b.bank(new BankAccountInput("Erika Mustermann", iban)));

    if (code == null) {
      assertThat(validate(input).content().bankAccount()).isNotNull();
    } else {
      assertThat(errors(input)).containsExactly(new FieldError("bankAccount.iban", code));
    }
  }

  /** With direct debit both bank fields are required (FR-070). */
  @Test
  @DisplayName("Einzugsermächtigung ohne Bankverbindung wird abgewiesen")
  void directDebitNeedsBankAccount() {
    assertThat(errors(with(b -> b.bank(null))))
        .containsExactlyInAnyOrder(
            new FieldError("bankAccount.accountHolder", "REQUIRED"),
            new FieldError("bankAccount.iban", "REQUIRED"));
  }

  /** Without direct debit no bank account may be sent, not even an empty one (FR-070). */
  @Test
  @DisplayName("ohne Einzugsermächtigung keine Bankverbindung")
  void noBankAccountWithoutDirectDebit() {
    assertThat(errors(with(b -> b.directDebit(false))))
        .containsExactly(new FieldError("bankAccount", "NOT_ALLOWED"));
    assertThat(errors(with(b -> b.directDebit(false).bank(new BankAccountInput(null, null)))))
        .containsExactly(new FieldError("bankAccount", "NOT_ALLOWED"));

    MandateContent content = validate(with(b -> b.directDebit(false).bank(null))).content();
    assertThat(content.bankAccount()).isNull();
    assertThat(content.directDebit()).isFalse();
  }

  /**
   * Dates of the start of insurance: ISO, 1900 to 2100.
   *
   * @param date the date of the case
   * @param code the code of the case
   */
  @ParameterizedTest
  @CsvSource({
    "1900-01-01, ",
    "2100-12-31, ",
    "1899-12-31, DATE_RANGE",
    "2101-01-01, DATE_RANGE",
    "2026-02-30, FORMAT",
    "29.11.2026, FORMAT",
    "+2026-11-29, FORMAT",
    "2026-11-29T00:00, FORMAT",
  })
  @DisplayName("gültig ab: Format und Bereich")
  void validFrom(String date, @Nullable String code) {
    MandateInput input = with(b -> b.validFrom(date));

    if (code == null) {
      assertThat(validate(input).content().validFrom()).isEqualTo(LocalDate.parse(date));
    } else {
      assertThat(errors(input)).containsExactly(new FieldError("validFrom", code));
    }
  }

  /**
   * Membership is not in the future (Europe/Berlin).
   *
   * @param date the date of the case
   * @param code the code of the case
   */
  @ParameterizedTest
  @CsvSource({"2026-11-29, ", "1900-01-01, ", "2026-11-30, DATE_RANGE", "1899-12-31, DATE_RANGE"})
  @DisplayName("Mitglied seit: nicht in der Zukunft")
  void memberSince(String date, @Nullable String code) {
    MandateInput input = with(b -> b.memberSince(date));

    if (code == null) {
      assertThat(validate(input).content().memberSince()).isEqualTo(LocalDate.parse(date));
    } else {
      assertThat(errors(input)).containsExactly(new FieldError("memberSince", code));
    }
  }

  /**
   * The handover is not in the future and at most 20 days before the creation (FR-071).
   *
   * @param date the date of the case
   * @param code the code of the case
   */
  @ParameterizedTest
  @CsvSource({
    "2026-11-29, ",
    "2026-11-09, ",
    "2026-11-08, DATE_RANGE",
    "2026-11-30, DATE_RANGE",
  })
  @DisplayName("Unterlagen ausgehändigt am: höchstens 20 Tage vor der Anlage, nicht künftig")
  void documentsHandedOverOn(String date, @Nullable String code) {
    MandateInput input = with(b -> b.handover(date));

    if (code == null) {
      assertThat(validate(input).documentsHandedOverOn()).isEqualTo(LocalDate.parse(date));
    } else {
      assertThat(errors(input)).containsExactly(new FieldError("documentsHandedOverOn", code));
    }
  }

  /** Remarks allow line breaks and at most 2000 characters. */
  @Test
  @DisplayName("Bemerkungen: Zeilenumbrüche erlaubt, höchstens 2.000 Zeichen")
  void notes() {
    assertThat(validate(with(b -> b.publicNote("a\r\nb"))).content().publicNote())
        .isEqualTo("a\r\nb");
    assertThat(validate(with(b -> b.publicNote("x".repeat(2000)))).content().publicNote())
        .hasSize(2000);
    assertThat(errors(with(b -> b.internalNote("x".repeat(2001)))))
        .containsExactly(new FieldError("internalNote", "LENGTH"));
  }

  /**
   * Control and invisible format characters are rejected, line breaks outside remarks too.
   *
   * @param name the name of the case
   */
  @ParameterizedTest
  @MethodSource("forbiddenCharacters")
  @DisplayName("Steuer- und Formatzeichen werden abgewiesen")
  void rejectsControlCharacters(String name) {
    assertThat(errors(withName(name)))
        .containsExactly(new FieldError("policyholder.lastName", "INVALID_CHARACTERS"));
  }

  /**
   * Names with a bell, a line break, a zero width space, a right-to-left override and a private use
   * character, built from code points so that the source stays free of invisible characters.
   *
   * @return the names
   */
  static Stream<String> forbiddenCharacters() {
    return Stream.of(0x07, 0x0A, 0x200B, 0x202E, 0xE000)
        .map(codePoint -> "Erika" + Character.toString(codePoint) + "Mustermann");
  }

  /** Markup and quotes are plain characters; output encoding protects against injection. */
  @Test
  @DisplayName("Sonderzeichen wie <, > und Anführungszeichen sind zulässiger Text")
  void keepsSymbols() {
    String name = "<script>alert(\"x\")</script> & Söhne GmbH";

    assertThat(validate(withName(name)).content().policyholder().displayName()).isEqualTo(name);
  }

  /**
   * Amounts: 0 to 999999999.99, at most two decimal places, decimal point only.
   *
   * @param amount the amount of the case
   * @param code the code of the case
   */
  @ParameterizedTest
  @CsvSource({
    "0, ",
    "999999999.99, ",
    "12.5, ",
    "1000000000, FORMAT",
    "1.234, FORMAT",
    "-1, FORMAT",
    "01, FORMAT",
    "'1,50', FORMAT",
    "1e3, FORMAT",
    "1.234.567, FORMAT",
    "NaN, FORMAT",
  })
  @DisplayName("Beträge: Bereich und Format")
  void amounts(String amount, @Nullable String code) {
    MandateInput input =
        with(b -> b.sums(MandateTestData.sums(amount, "0", "0", "0", "0", "0", "0", "0", "0")));

    if (code == null) {
      assertThat(validate(input).content().insuredSums().harvestValue())
          .isEqualTo(new BigDecimal(amount).setScale(2));
    } else {
      assertThat(errors(input)).containsExactly(new FieldError("insuredSums.harvestValue", code));
    }
  }

  /** The tri-state choice is kept as given. */
  @Test
  @DisplayName("Optierend: keine Angabe, Ja und Nein bleiben erhalten")
  void vatDeductible() {
    assertThat(validate(with(b -> b.vat(true))).content().vatDeductible()).isTrue();
    assertThat(validate(with(b -> b.vat(false))).content().vatDeductible()).isFalse();
    assertThat(validate(with(b -> b.vat(null))).content().vatDeductible()).isNull();
  }

  /** The error message names fields and codes, never values (FR-031). */
  @Test
  @DisplayName("Fehlermeldung enthält keine Eingabewerte")
  void errorsNameNoValues() {
    assertThatThrownBy(() -> validate(with(b -> b.bank(new BankAccountInput("Geheim", "DE00")))))
        .isInstanceOf(ValidationFailedException.class)
        .hasMessageNotContaining("DE00")
        .hasMessageNotContaining("Geheim")
        .hasMessageContaining("bankAccount.iban");
  }

  /** Checked values do not appear in {@code toString()} (research R11). */
  @Test
  @DisplayName("toString ohne Werte")
  void redactsToString() {
    ValidatedMandate result = validate(MandateTestData.valid());

    assertThat(result.toString() + result.content() + MandateTestData.valid())
        .doesNotContain(MandateTestData.NAME)
        .doesNotContain(MandateTestData.IBAN);
  }

  /** Builder for changed copies of the valid input. */
  private static final class Builder {

    private final MandateInput base;
    private @Nullable Boolean directDebit;
    private @Nullable BankAccountInput bank;
    private @Nullable String validFrom;
    private @Nullable String memberSince;
    private @Nullable String handover;
    private @Nullable String publicNote;
    private @Nullable String internalNote;
    private @Nullable Boolean vat;
    private @Nullable InsuredSumsInput sums;

    /**
     * Starts from an input.
     *
     * @param base the input
     */
    Builder(MandateInput base) {
      this.base = base;
      this.directDebit = base.directDebit();
      this.bank = base.bankAccount();
      this.validFrom = base.validFrom();
      this.memberSince = base.memberSince();
      this.handover = base.documentsHandedOverOn();
      this.publicNote = base.publicNote();
      this.internalNote = base.internalNote();
      this.vat = base.vatDeductible();
      this.sums = base.insuredSums();
    }

    /**
     * Sets the direct debit choice.
     *
     * @param value the choice
     * @return this
     */
    Builder directDebit(boolean value) {
      directDebit = value;
      return this;
    }

    /**
     * Sets the bank account.
     *
     * @param value the bank account
     * @return this
     */
    Builder bank(@Nullable BankAccountInput value) {
      bank = value;
      return this;
    }

    /**
     * Sets the start of insurance.
     *
     * @param value the date
     * @return this
     */
    Builder validFrom(String value) {
      validFrom = value;
      return this;
    }

    /**
     * Sets the membership date.
     *
     * @param value the date
     * @return this
     */
    Builder memberSince(String value) {
      memberSince = value;
      return this;
    }

    /**
     * Sets the handover date.
     *
     * @param value the date
     * @return this
     */
    Builder handover(String value) {
      handover = value;
      return this;
    }

    /**
     * Sets the public remark.
     *
     * @param value the remark
     * @return this
     */
    Builder publicNote(String value) {
      publicNote = value;
      return this;
    }

    /**
     * Sets the internal remark.
     *
     * @param value the remark
     * @return this
     */
    Builder internalNote(String value) {
      internalNote = value;
      return this;
    }

    /**
     * Sets the VAT choice.
     *
     * @param value the choice
     * @return this
     */
    Builder vat(@Nullable Boolean value) {
      vat = value;
      return this;
    }

    /**
     * Sets the sums.
     *
     * @param value the sums
     * @return this
     */
    Builder sums(InsuredSumsInput value) {
      sums = value;
      return this;
    }

    /**
     * Builds the input.
     *
     * @return the input
     */
    MandateInput build() {
      return new MandateInput(
          base.policyholder(),
          base.address(),
          directDebit,
          bank,
          validFrom,
          memberSince,
          handover,
          publicNote,
          internalNote,
          vat,
          sums);
    }
  }
}

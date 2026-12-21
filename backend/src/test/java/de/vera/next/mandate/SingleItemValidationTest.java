package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import de.vera.next.mandate.internal.PositionDraft;
import de.vera.next.mandate.internal.SingleItemDetails;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.MachineInput;
import de.vera.next.mandate.internal.web.PositionInput.SingleItemInput;
import de.vera.next.organisation.SingleItemRuleValues;
import de.vera.next.organisation.SingleItemRules;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks of a single item above the value limit (019 FR-001 to FR-007; research R7). */
class SingleItemValidationTest {

  private final PositionValidator validator =
      new PositionValidator(Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC));

  /**
   * Conditions and first depreciation as a single item in 2c needs them.
   *
   * @return the input
   */
  private static SingleItemInput item() {
    return new SingleItemInput(false, true, "2022-01-01", null, null, null, null, null, null);
  }

  /**
   * A position.
   *
   * @param kind the kind
   * @param sum the insured sum
   * @param amount the amount per piece
   * @param quantity the quantity
   * @param singleItem the single item details
   * @return the input
   */
  private static PositionInput position(
      String kind,
      String sum,
      String amount,
      @Nullable String quantity,
      @Nullable SingleItemInput singleItem) {
    MachineInput machine =
        "MACHINE".equals(kind) ? new MachineInput("Fendt", "Vario", null, null, null, null) : null;
    return new PositionInput(
        kind,
        sum,
        "Mähdrescher",
        amount,
        quantity,
        null,
        null,
        null,
        null,
        null,
        machine,
        null,
        null,
        null,
        singleItem);
  }

  /**
   * The field errors of a rejected input.
   *
   * @param input the input
   * @return the errors
   */
  private Iterable<FieldError> errors(PositionInput input) {
    try {
      validator.validate(input);
    } catch (ValidationFailedException failure) {
      return failure.errors();
    }
    throw new AssertionError("Input was accepted");
  }

  /** Ein Einzelstück in 2c über der Wertgrenze wird mit allen Angaben übernommen. */
  @Test
  @DisplayName("Einzelstück in 2c über der Wertgrenze: Angaben übernommen, Kennzeichen groß")
  void accepted() {
    SingleItemInput input =
        new SingleItemInput(
            true,
            false,
            "2022-01-01",
            "2020-05-04",
            "119000",
            "Bauart X",
            "2019",
            "ab-c 12",
            "wdb 123");
    PositionDraft draft =
        validator.validate(position("GENERAL", "deadStockSingleItems", "140000", "1", input));

    SingleItemDetails item = draft.singleItem();
    assertThat(item).isNotNull();
    assertThat(item.mostlyUsedOutside()).isTrue();
    assertThat(item.contractingCommunity()).isFalse();
    assertThat(item.firstDepreciationOn()).isEqualTo(LocalDate.of(2022, 1, 1));
    assertThat(item.acquiredOn()).isEqualTo(LocalDate.of(2020, 5, 4));
    assertThat(item.price()).isEqualByComparingTo("119000.00");
    assertThat(item.model()).isEqualTo("Bauart X");
    assertThat(item.yearOfManufacture()).isEqualTo(2019);
    assertThat(item.registrationPlate()).isEqualTo("AB-C 12");
    assertThat(item.serialNumber()).isEqualTo("WDB 123");
  }

  /** In 2a und 2b gibt es die Bedingungen, aber kein Datum der ersten Abschreibung. */
  @Test
  @DisplayName("2a/2b: Bedingungen ja, Datum der ersten Abschreibung nein")
  void deadStock() {
    SingleItemInput noDate =
        new SingleItemInput(true, false, null, null, null, null, null, null, null);
    assertThat(
            validator.validate(position("GENERAL", "deadStock", "70000", "2", noDate)).singleItem())
        .isNotNull();
    assertThat(errors(position("GENERAL", "deadStockCommercial", "70000", null, item())))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("singleItem.firstDepreciationOn", "NOT_ALLOWED"));
  }

  /** Außerhalb des Toten Inventars sind die Angaben unzulässig. */
  @Test
  @DisplayName("Außerhalb des Toten Inventars: NOT_ALLOWED")
  void notAllowed() {
    assertThat(errors(position("GENERAL", "livestock", "140000", null, item())))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("singleItem", "NOT_ALLOWED"));
    assertThat(errors(position("GENERAL", "harvestValue", "140000", null, item())))
        .extracting(FieldError::field, FieldError::code)
        .contains(tuple("singleItem", "NOT_ALLOWED"));
    assertThat(validator.validate(position("GENERAL", "deadStockSingleItems", "50000", "3", null)))
        .extracting(PositionDraft::singleItem)
        .isNull();
  }

  /** Unter der Wertgrenze dürfen gespeicherte Angaben bleiben, etwa nach einer Regeländerung. */
  @Test
  @DisplayName("Bis zur Wertgrenze: Angaben erlaubt, nicht Pflicht (Regeländerung, Umrechnung)")
  void belowLimitKept() {
    assertThat(
            validator.validate(position("GENERAL", "deadStockSingleItems", "50000", "1", item())))
        .extracting(PositionDraft::singleItem)
        .isNotNull();
  }

  /** Über der Wertgrenze im Toten Inventar sind die Angaben Pflicht. */
  @Test
  @DisplayName("Über der Wertgrenze im Toten Inventar: Angaben Pflicht")
  void required() {
    assertThat(errors(position("MACHINE", "deadStock", "50000.01", null, null)))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("singleItem", "REQUIRED"));
    SingleItemInput empty =
        new SingleItemInput(null, null, null, null, null, null, null, null, null);
    assertThat(errors(position("GENERAL", "deadStockSingleItems", "140000", null, empty)))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            tuple("singleItem.mostlyUsedOutside", "REQUIRED"),
            tuple("singleItem.contractingCommunity", "REQUIRED"),
            tuple("singleItem.firstDepreciationOn", "REQUIRED"));
  }

  /** Ein Einzelstück in 2c hat die Anzahl 1. */
  @Test
  @DisplayName("2c: Anzahl 2 → SINGLE_ITEM_QUANTITY")
  void quantity() {
    assertThat(errors(position("GENERAL", "deadStockSingleItems", "140000", "2", item())))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("quantity", "SINGLE_ITEM_QUANTITY"));
  }

  /**
   * Die erste Abschreibung ist ein 1. Januar von 1900 bis zum nächsten Jahr.
   *
   * @param date the date
   */
  @ParameterizedTest
  @ValueSource(strings = {"2022-01-02", "2022-12-31"})
  @DisplayName("Erste Abschreibung kein 1. Januar → NOT_JANUARY_FIRST")
  void notJanuaryFirst(String date) {
    SingleItemInput input =
        new SingleItemInput(false, false, date, null, null, null, null, null, null);
    assertThat(errors(position("GENERAL", "deadStockSingleItems", "140000", null, input)))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("singleItem.firstDepreciationOn", "NOT_JANUARY_FIRST"));
  }

  /**
   * Daten außerhalb des Bereichs und ungültige Formate.
   *
   * @param date the date
   */
  @ParameterizedTest
  @ValueSource(strings = {"1899-01-01", "2028-01-01"})
  @DisplayName("Erste Abschreibung vor 1900 oder nach dem nächsten Jahr → DATE_RANGE")
  void firstDepreciationRange(String date) {
    SingleItemInput input =
        new SingleItemInput(false, false, date, null, null, null, null, null, null);
    assertThat(errors(position("GENERAL", "deadStockSingleItems", "140000", null, input)))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("singleItem.firstDepreciationOn", "DATE_RANGE"));
    SingleItemInput next =
        new SingleItemInput(false, false, "2027-01-01", null, null, null, null, null, null);
    assertThat(
            validator.validate(position("GENERAL", "deadStockSingleItems", "140000", null, next)))
        .extracting(PositionDraft::singleItem)
        .isNotNull();
  }

  /** Ungültige Zusatzangaben werden je Feld abgewiesen. */
  @Test
  @DisplayName("Anschaffung in der Zukunft, Preis 0, Formate, Steuerzeichen → Feldfehler")
  void invalidDetails() {
    SingleItemInput input =
        new SingleItemInput(
            false,
            false,
            "2022-1-1",
            "2026-12-22",
            "0",
            "Typ\u0007",
            "1899",
            "AB<1>",
            "X".repeat(31));
    assertThat(errors(position("GENERAL", "deadStockSingleItems", "140000", null, input)))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            tuple("singleItem.firstDepreciationOn", "FORMAT"),
            tuple("singleItem.acquiredOn", "DATE_RANGE"),
            tuple("singleItem.price", "RANGE"),
            tuple("singleItem.model", "INVALID_CHARACTERS"),
            tuple("singleItem.yearOfManufacture", "RANGE"),
            tuple("singleItem.registrationPlate", "INVALID_CHARACTERS"),
            tuple("singleItem.serialNumber", "LENGTH"));
  }

  /** Kfz und Maschinen tragen Typ, Baujahr, Kennzeichen und Nummer in ihren eigenen Angaben. */
  @Test
  @DisplayName("Maschine: Zusatzangaben der Art Allgemein → NOT_ALLOWED")
  void descriptionOnlyGeneral() {
    SingleItemInput input =
        new SingleItemInput(false, false, "2022-01-01", null, null, "Typ", "2019", "AB 1", "N1");
    assertThat(errors(position("MACHINE", "deadStockSingleItems", "140000", null, input)))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            tuple("singleItem.model", "NOT_ALLOWED"),
            tuple("singleItem.yearOfManufacture", "NOT_ALLOWED"),
            tuple("singleItem.registrationPlate", "NOT_ALLOWED"),
            tuple("singleItem.serialNumber", "NOT_ALLOWED"));
  }

  /** Die Wertgrenze kommt aus den Einstellungen, nicht aus dem Code (SC-004). */
  @Test
  @DisplayName("Wertgrenze aus den Einstellungen: 80.000 € → 70.000 € ohne Angaben")
  void limitFromSettings() {
    SingleItemRuleValues higher =
        new SingleItemRuleValues(
            new BigDecimal("80000"),
            new BigDecimal("50"),
            new BigDecimal("10"),
            new BigDecimal("50000"));
    PositionValidator withRules =
        new PositionValidator(
            Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC),
            new SingleItemRules() {
              @Override
              public Optional<SingleItemRuleValues> validOn(LocalDate day) {
                return Optional.of(higher);
              }

              @Override
              public SingleItemRuleValues today() {
                return higher;
              }
            });
    assertThat(withRules.validate(position("GENERAL", "deadStockSingleItems", "70000", "2", null)))
        .extracting(PositionDraft::singleItem)
        .isNull();
  }
}

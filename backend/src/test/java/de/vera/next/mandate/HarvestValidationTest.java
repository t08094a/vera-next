package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.HarvestYieldUnit;
import de.vera.next.mandate.internal.PositionDraft;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.HarvestInput;
import de.vera.next.mandate.internal.web.PositionInput.MeasureInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks of a harvest value position (spec 014 FR-002 to FR-006). */
class HarvestValidationTest {

  private final PositionValidator validator =
      new PositionValidator(Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC));

  /**
   * A harvest value position.
   *
   * @param title the title
   * @param amount the amount
   * @param quantity the quantity
   * @param harvest the harvest inputs
   * @return the input
   */
  private static PositionInput harvest(
      @Nullable String title,
      @Nullable String amount,
      @Nullable String quantity,
      @Nullable HarvestInput harvest) {
    return new PositionInput(
        "HARVEST",
        "harvestValue",
        title,
        amount,
        quantity,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        harvest);
  }

  /**
   * Grain inputs.
   *
   * @param area the area
   * @param yieldPerHectare the yield per ha
   * @param price the price
   * @return the inputs
   */
  private static HarvestInput grain(
      @Nullable String area, @Nullable String yieldPerHectare, @Nullable String price) {
    return new HarvestInput("GRAIN", area, yieldPerHectare, null, null, price);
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

  /** Getreide: Betrag = Fläche × Ertrag × Preis, Titel aus der Kulturart. */
  @Test
  @DisplayName("Getreide: Betrag berechnet, Titel aus der Kulturart, Anzahl 1")
  void grainIsCalculated() {
    PositionDraft draft =
        validator.validate(harvest(null, null, null, grain("12.5", "70", "18.4")));
    assertThat(draft.kind()).isEqualTo(PositionKind.HARVEST);
    assertThat(draft.title()).isEqualTo("Getreide");
    assertThat(draft.amount()).isEqualByComparingTo("16100.00");
    assertThat(draft.quantity()).isEqualTo(1);
    assertThat(draft.harvest()).isNotNull();
    assertThat(draft.harvest().cropType()).isEqualTo(CropType.GRAIN);
  }

  /** Ein mitgeschickter Betrag wird bei berechneten Kulturarten ignoriert (FR-005). */
  @Test
  @DisplayName("Berechnete Kulturart: mitgeschickter Betrag wird ignoriert")
  void sentAmountIsIgnored() {
    PositionDraft draft = validator.validate(harvest("Weizen", "1", null, grain("10", "80", "20")));
    assertThat(draft.title()).isEqualTo("Weizen");
    assertThat(draft.amount()).isEqualByComparingTo("16000.00");
  }

  /** Sonderkultur braucht Titel und Einheit. */
  @Test
  @DisplayName("Sonderkultur: Titel und Einheit sind Pflicht")
  void specialCropNeedsTitleAndUnit() {
    assertThat(
            errors(
                harvest(
                    null,
                    null,
                    null,
                    new HarvestInput("SPECIAL_CROP", "2", "10", null, null, "3"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            tuple("harvest.yieldUnit", "REQUIRED"), tuple("title", "REQUIRED"));

    PositionDraft draft =
        validator.validate(
            harvest(
                "Hopfen",
                null,
                null,
                new HarvestInput("SPECIAL_CROP", "2", "1500", "KILOGRAM", null, "7.5")));
    assertThat(draft.amount()).isEqualByComparingTo("22500.00");
    assertThat(draft.harvest().yieldUnit()).isEqualTo(HarvestYieldUnit.KILOGRAM);
  }

  /** Einheit nur bei Sonderkultur. */
  @Test
  @DisplayName("Einheit ist nur bei Sonderkultur erlaubt")
  void unitOnlyForSpecialCrop() {
    assertThat(
            errors(
                harvest(null, null, null, new HarvestInput("GRAIN", "1", "1", "TONNE", null, "1"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("harvest.yieldUnit", "NOT_ALLOWED"));
  }

  /** Pflicht- und verbotene Eingaben je Kulturart (FR-002, FR-003). */
  @Test
  @DisplayName("Kulturart bestimmt Pflicht- und verbotene Eingaben")
  void inputsFollowCropType() {
    assertThat(errors(harvest(null, null, null, grain(null, "70", null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            tuple("harvest.area", "REQUIRED"), tuple("harvest.price", "REQUIRED"));
    assertThat(
            errors(
                harvest(
                    null,
                    null,
                    null,
                    new HarvestInput("PURCHASED_FEED", "1", null, null, "40", "25"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("harvest.area", "NOT_ALLOWED"));
    assertThat(
            errors(
                harvest(
                    null,
                    "5000",
                    null,
                    new HarvestInput("CLEARANCE_WORK", null, null, null, null, "2"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("harvest.price", "NOT_ALLOWED"));

    PositionDraft feed =
        validator.validate(
            harvest(
                null, null, null, new HarvestInput("SILAGE_MAIZE", null, null, null, "400", "45")));
    assertThat(feed.title()).isEqualTo("Silomais");
    assertThat(feed.amount()).isEqualByComparingTo("18000.00");
  }

  /** Vorräte und Aufräumarbeiten: Betrag wird eingegeben. */
  @Test
  @DisplayName("Vorräte aus alter Ernte: Betrag wird eingegeben")
  void stocksTakeTheAmount() {
    PositionDraft draft =
        validator.validate(
            harvest(
                null,
                "10700",
                null,
                new HarvestInput("OLD_HARVEST_STOCKS", null, null, null, null, null)));
    assertThat(draft.title()).isEqualTo("Vorräte aus alter Ernte");
    assertThat(draft.amount()).isEqualByComparingTo("10700");
    assertThat(
            errors(
                harvest(
                    null,
                    null,
                    null,
                    new HarvestInput("CLEARANCE_WORK", null, null, null, null, null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("amount", "REQUIRED"));
  }

  /**
   * Zahlen: nur Punkt, höchstens zwei Nachkommastellen, nicht negativ (FR-004).
   *
   * @param value the invalid area
   */
  @ParameterizedTest
  @ValueSource(strings = {"-1", "1e3", "1,5", "1.234", "<b>1</b>", "100000000", "01"})
  @DisplayName("Ungültige Zahlen werden mit FORMAT abgelehnt")
  void invalidNumbers(String value) {
    assertThat(errors(harvest(null, null, null, grain(value, "70", "18"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("harvest.area", "FORMAT"));
  }

  /** Null ist erlaubt. */
  @Test
  @DisplayName("Null ist ein erlaubter Wert")
  void zeroIsAllowed() {
    assertThat(validator.validate(harvest(null, null, null, grain("0", "70", "18"))).amount())
        .isEqualByComparingTo("0");
  }

  /** Anzahl ist immer 1 (FR-006). */
  @Test
  @DisplayName("Anzahl ungleich 1 wird abgelehnt")
  void quantityMustBeOne() {
    assertThat(validator.validate(harvest(null, null, "1", grain("1", "1", "1"))).quantity())
        .isEqualTo(1);
    assertThat(errors(harvest(null, null, "2", grain("1", "1", "1"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("quantity", "RANGE"));
  }

  /** Kulturart fehlt oder ist unbekannt. */
  @Test
  @DisplayName("Kulturart ist Pflicht und muss bekannt sein")
  void cropTypeRequired() {
    assertThat(errors(harvest(null, null, null, null)))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("harvest.cropType", "REQUIRED"));
    assertThat(
            errors(
                harvest(null, null, null, new HarvestInput("WEIN", null, null, null, null, null))))
        .extracting(FieldError::field)
        .containsExactly("harvest.cropType");
  }

  /** Zu großer Betrag (FR-004). */
  @Test
  @DisplayName("Zu großer berechneter Betrag wird abgelehnt")
  void tooLarge() {
    assertThat(errors(harvest(null, null, null, grain("99999999.99", "99999999.99", "2"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("amount", "TOO_LARGE"));
  }

  /** Erntewert-Angaben nur bei Positionsart Erntewert, keine Menge bei Erntewert. */
  @Test
  @DisplayName("Erntewert-Angaben nur bei Erntewert, Menge nicht bei Erntewert")
  void harvestOnlyForHarvestKind() {
    PositionInput general =
        new PositionInput(
            "GENERAL",
            "deadStock",
            "Mähwerk",
            "100",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            grain("1", "1", "1"));
    assertThat(errors(general))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("harvest", "NOT_ALLOWED"));

    PositionInput withMeasure =
        new PositionInput(
            "HARVEST",
            "harvestValue",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            new MeasureInput("5", "t"),
            grain("1", "1", "1"));
    assertThat(errors(withMeasure)).extracting(FieldError::field).contains("measure");
  }

  /** Nachkommastellen werden nur einmal am Ende gerundet. */
  @Test
  @DisplayName("Rundung nur am Ende, auf Cent")
  void roundsOnceAtTheEnd() {
    BigDecimal amount =
        validator.validate(harvest(null, null, null, grain("1.01", "1.01", "1.01"))).amount();
    assertThat(amount).isEqualByComparingTo("1.03");
  }
}

package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.PositionDraft;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.VehicleInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Checks of a position (spec 010 FR-002, FR-011; tasks.md T002, T003). */
class PositionValidationTest {

  private final PositionValidator validator =
      new PositionValidator(Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC));

  /**
   * A general position.
   *
   * @param amount the amount
   * @param quantity the quantity
   * @return the input
   */
  static PositionInput general(String amount, @Nullable String quantity) {
    return new PositionInput(
        "GENERAL", "deadStock", "Mähwerk", amount, quantity, null, null, null, null, null);
  }

  /**
   * A vehicle position.
   *
   * @param vehicle the details
   * @return the input
   */
  static PositionInput vehicle(@Nullable VehicleInput vehicle) {
    return new PositionInput(
        "VEHICLE", "deadStock", "Traktor", "45000", "1", "1", null, null, null, vehicle);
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

  /** Allgemeine Position: Anzahl fehlt bedeutet 1, Betrag mit zwei Nachkommastellen. */
  @Test
  @DisplayName("Allgemeine Position: Anzahl fehlt bedeutet 1, Betrag mit zwei Nachkommastellen")
  void generalPosition() {
    PositionDraft draft = validator.validate(general("12500.5", null));
    assertThat(draft.kind()).isEqualTo(PositionKind.GENERAL);
    assertThat(draft.quantity()).isEqualTo(1);
    assertThat(draft.amount()).isEqualByComparingTo(new BigDecimal("12500.50"));
    assertThat(draft.vehicle()).isNull();
  }

  /** Pflichtfelder, Format und Grenzen werden je Feld abgewiesen. */
  @Test
  @DisplayName("Pflichtfelder, Format und Grenzen werden je Feld abgewiesen")
  void fieldErrors() {
    PositionInput input =
        new PositionInput(null, "unknownSum", " ", "-1", "0", "10000", null, null, null, null);
    assertThat(errors(input))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("kind", "REQUIRED"),
            org.assertj.core.groups.Tuple.tuple("insuredSum", "FORMAT"),
            org.assertj.core.groups.Tuple.tuple("title", "REQUIRED"),
            org.assertj.core.groups.Tuple.tuple("amount", "FORMAT"),
            org.assertj.core.groups.Tuple.tuple("quantity", "RANGE"),
            org.assertj.core.groups.Tuple.tuple("sortOrder", "RANGE"));
  }

  /** Steuerzeichen und zu lange Texte werden abgewiesen. */
  @Test
  @DisplayName("Steuerzeichen und zu lange Texte werden abgewiesen")
  void texts() {
    PositionInput input =
        new PositionInput(
            "GENERAL",
            "deadStock",
            "Titel\u0007",
            "1",
            "1",
            null,
            "x".repeat(2001),
            null,
            "Zeile 1\nZeile 2",
            null);
    assertThat(errors(input))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("title", "INVALID_CHARACTERS"),
            org.assertj.core.groups.Tuple.tuple("description", "LENGTH"));
  }

  /** Kfz: Kennzeichen in Großbuchstaben, alle Angaben übernommen. */
  @Test
  @DisplayName("Kfz: Kennzeichen in Großbuchstaben, alle Angaben übernommen")
  void vehicle() {
    PositionDraft draft =
        validator.validate(
            vehicle(
                new VehicleInput(
                    "a-bc 123",
                    "Fendt",
                    "Vario 724",
                    "TRACTOR",
                    "2019-04-01",
                    "wdb 1234561a123456")));
    assertThat(draft.vehicle()).isNotNull();
    assertThat(draft.vehicle().registrationPlate()).isEqualTo("A-BC 123");
    assertThat(draft.vehicle().vehicleType()).isEqualTo(VehicleType.TRACTOR);
    assertThat(draft.vehicle().firstRegistration()).isEqualTo(LocalDate.of(2019, 4, 1));
    assertThat(draft.vehicle().vin()).isEqualTo("WDB1234561A123456");
  }

  /** Kfz: Kennzeichen oder FIN ist Pflicht. */
  @Test
  @DisplayName("Kfz: Kennzeichen oder FIN ist Pflicht")
  void plateOrVin() {
    assertThat(errors(vehicle(new VehicleInput(null, "Fendt", null, null, null, null))))
        .extracting(FieldError::code)
        .containsExactly("PLATE_OR_VIN_REQUIRED");
    assertThat(errors(vehicle(null)))
        .extracting(FieldError::code)
        .containsExactly("PLATE_OR_VIN_REQUIRED");
  }

  /** Kfz: Erstzulassung in der Zukunft und FIN mit I, O, Q werden abgewiesen. */
  @Test
  @DisplayName("Kfz: Erstzulassung in der Zukunft und FIN mit I, O, Q werden abgewiesen")
  void vehicleRules() {
    assertThat(
            errors(
                vehicle(
                    new VehicleInput(
                        "A-B 1", null, null, "SPACESHIP", "2026-12-14", "WDB1234561A12345O"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("vehicle.vehicleType", "FORMAT"),
            org.assertj.core.groups.Tuple.tuple("vehicle.firstRegistration", "DATE_RANGE"),
            org.assertj.core.groups.Tuple.tuple("vehicle.vin", "FORMAT"));
  }

  /** Kfz vor 1981: kurze Fahrgestellnummer erlaubt. */
  @Test
  @DisplayName("Kfz vor 1981: kurze Fahrgestellnummer erlaubt")
  void oldVin() {
    PositionDraft draft =
        validator.validate(
            vehicle(new VehicleInput(null, null, null, null, "1975-06-01", "12345")));
    assertThat(draft.vehicle().vin()).isEqualTo("12345");
    assertThatThrownBy(() ->
            validator.validate(vehicle(new VehicleInput(null, null, null, null, null, "12345"))))
        .isInstanceOf(ValidationFailedException.class);
  }

  /** Allgemeine Position mit Fahrzeugangaben wird abgewiesen. */
  @Test
  @DisplayName("Allgemeine Position mit Fahrzeugangaben wird abgewiesen")
  void generalWithVehicle() {
    PositionInput input =
        new PositionInput(
            "GENERAL",
            "deadStock",
            "Mähwerk",
            "1",
            "1",
            null,
            null,
            null,
            null,
            new VehicleInput("A-B 1", null, null, null, null, null));
    assertThat(errors(input)).extracting(FieldError::field).containsExactly("vehicle");
  }
}

package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MeasureUnit;
import de.vera.next.mandate.internal.PositionDraft;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.MachineInput;
import de.vera.next.mandate.internal.web.PositionInput.MeasureInput;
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

/** Checks of a position (spec 010 FR-002, FR-011; spec 011 FR-002, FR-020 to FR-022). */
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
        "GENERAL",
        "deadStock",
        "Mähwerk",
        amount,
        quantity,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  /**
   * A vehicle position.
   *
   * @param vehicle the details
   * @return the input
   */
  static PositionInput vehicle(@Nullable VehicleInput vehicle) {
    return new PositionInput(
        "VEHICLE",
        "deadStock",
        "Traktor",
        "45000",
        "1",
        "1",
        null,
        null,
        null,
        vehicle,
        null,
        null,
        null);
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
        new PositionInput(
            null, "unknownSum", " ", "-1", "0", "10000", null, null, null, null, null, null, null);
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
            null,
            null,
            null,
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
            new VehicleInput("A-B 1", null, null, null, null, null),
            null,
            null,
            null);
    assertThat(errors(input)).extracting(FieldError::field).containsExactly("vehicle");
  }

  /**
   * A machine position.
   *
   * @param machine the details
   * @param measure the measure
   * @return the input
   */
  static PositionInput machine(@Nullable MachineInput machine, @Nullable MeasureInput measure) {
    return new PositionInput(
        "MACHINE",
        "deadStock",
        "Mähdrescher",
        // Below the value limit of single items (019), so no single item details are needed.
        "45000",
        "1",
        null,
        null,
        null,
        null,
        null,
        machine,
        measure,
        null);
  }

  /** Maschine mit allen Angaben und Menge; Seriennummer in Großbuchstaben. */
  @Test
  @DisplayName("Maschine mit allen Angaben und Menge; Seriennummer in Großbuchstaben")
  void machinePosition() {
    PositionDraft draft =
        validator.validate(
            machine(
                new MachineInput(
                    " Claas ", "Lexion 760", "c1-23/45.a", "2026", "Raupe", "HARVESTER"),
                new MeasureInput("7.500", "METRE")));
    assertThat(draft.kind()).isEqualTo(PositionKind.MACHINE);
    assertThat(draft.machine()).isNotNull();
    assertThat(draft.machine().manufacturer()).isEqualTo("Claas");
    assertThat(draft.machine().serialNumber()).isEqualTo("C1-23/45.A");
    assertThat(draft.machine().yearOfManufacture()).isEqualTo(2026);
    assertThat(draft.machine().machineType()).isEqualTo(MachineType.HARVESTER);
    assertThat(draft.measure()).isNotNull();
    assertThat(draft.measure().value()).isEqualByComparingTo("7.5");
    assertThat(draft.measure().value().toPlainString()).isEqualTo("7.5");
    assertThat(draft.measure().unit()).isEqualTo(MeasureUnit.METRE);
  }

  /** Fabrikat ist Pflicht; Baujahr, Seriennummer und Maschinenart werden geprüft. */
  @Test
  @DisplayName("Fabrikat ist Pflicht; Baujahr, Seriennummer und Maschinenart werden geprüft")
  void machineErrors() {
    assertThat(errors(machine(null, null)))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(org.assertj.core.groups.Tuple.tuple("machine.manufacturer", "REQUIRED"));
    PositionInput input = machine(new MachineInput(" ", null, "A#1", "2027", null, "PLOUGH"), null);
    assertThat(errors(input))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("machine.manufacturer", "REQUIRED"),
            org.assertj.core.groups.Tuple.tuple("machine.serialNumber", "INVALID_CHARACTERS"),
            org.assertj.core.groups.Tuple.tuple("machine.yearOfManufacture", "RANGE"),
            org.assertj.core.groups.Tuple.tuple("machine.machineType", "FORMAT"));
    assertThat(errors(machine(new MachineInput("Claas", null, null, "1899", null, null), null)))
        .extracting(FieldError::code)
        .containsExactly("RANGE");
  }

  /** Menge und Einheit nur zusammen, größer 0, höchstens drei Nachkommastellen. */
  @Test
  @DisplayName("Menge und Einheit nur zusammen, größer 0, höchstens drei Nachkommastellen")
  void measureErrors() {
    MachineInput claas = new MachineInput("Claas", null, null, null, null, null);
    assertThat(errors(machine(claas, new MeasureInput("3000", null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(org.assertj.core.groups.Tuple.tuple("measure.unit", "REQUIRED"));
    assertThat(errors(machine(claas, new MeasureInput(" ", "LITRE"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(org.assertj.core.groups.Tuple.tuple("measure.value", "REQUIRED"));
    assertThat(errors(machine(claas, new MeasureInput("0", "LITRE"))))
        .extracting(FieldError::code)
        .containsExactly("RANGE");
    assertThat(errors(machine(claas, new MeasureInput("1.2345", "BARREL"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("measure.value", "FORMAT"),
            org.assertj.core.groups.Tuple.tuple("measure.unit", "FORMAT"));
    assertThat(validator.validate(machine(claas, new MeasureInput(null, " "))).measure()).isNull();
  }

  /** Menge an allgemeiner Position erlaubt, an Kfz nicht; Maschinenangaben nur bei Maschine. */
  @Test
  @DisplayName(
      "Menge an allgemeiner Position erlaubt, an Kfz nicht; Maschinenangaben nur bei Maschine")
  void measureAndMachineByKind() {
    PositionInput oil =
        new PositionInput(
            "GENERAL",
            "deadStock",
            "Heizöl",
            "3000",
            "1",
            null,
            null,
            null,
            null,
            null,
            null,
            new MeasureInput("3000", "LITRE"),
            null);
    assertThat(validator.validate(oil).measure()).isNotNull();

    PositionInput car =
        new PositionInput(
            "VEHICLE",
            "deadStock",
            "Pkw",
            "1",
            "1",
            null,
            null,
            null,
            null,
            new VehicleInput("A-B 1", null, null, null, null, null),
            new MachineInput("Claas", null, null, null, null, null),
            new MeasureInput("1", "LITRE"),
            null);
    assertThat(errors(car))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("machine", "NOT_ALLOWED"),
            org.assertj.core.groups.Tuple.tuple("measure", "NOT_ALLOWED"));
  }
}

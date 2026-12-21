package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Single item details in the change log and the kind rule (019 FR-004, FR-016). */
class SingleItemDetailsTest {

  private static final SingleItemDetails FULL =
      new SingleItemDetails(
          true,
          false,
          LocalDate.of(2022, 1, 1),
          LocalDate.of(2020, 5, 4),
          new BigDecimal("119000"),
          "Bauart X",
          2019,
          "AB-C 12",
          "WDB 123");

  /** All present values appear under {@code positions.<id>.singleItem.}. */
  @Test
  @DisplayName("Werte für das Änderungsprotokoll unter positions.<id>.singleItem.*")
  void values() {
    Position position = position(PositionKind.GENERAL, FULL);
    Map<String, String> values = new LinkedHashMap<>();
    position.putValues(values);

    assertThat(values)
        .containsEntry("positions.p1.singleItem.mostlyUsedOutside", "true")
        .containsEntry("positions.p1.singleItem.contractingCommunity", "false")
        .containsEntry("positions.p1.singleItem.firstDepreciationOn", "2022-01-01")
        .containsEntry("positions.p1.singleItem.acquiredOn", "2020-05-04")
        .containsEntry("positions.p1.singleItem.price", "119000.00")
        .containsEntry("positions.p1.singleItem.model", "Bauart X")
        .containsEntry("positions.p1.singleItem.yearOfManufacture", "2019")
        .containsEntry("positions.p1.singleItem.registrationPlate", "AB-C 12")
        .containsEntry("positions.p1.singleItem.serialNumber", "WDB 123");
    assertThat(FULL.toString()).doesNotContain("AB-C").doesNotContain("119000");
  }

  /** Model, year, plate and number belong to positions of kind GENERAL only. */
  @Test
  @DisplayName("Zusatzangaben nur bei Art Allgemein, Datum nur am 1. Januar")
  void kindRule() {
    assertThatThrownBy(() -> position(PositionKind.MACHINE, FULL))
        .isInstanceOf(IllegalArgumentException.class);
    SingleItemDetails conditionsOnly =
        new SingleItemDetails(false, true, null, null, null, null, null, null, null);
    assertThat(position(PositionKind.MACHINE, conditionsOnly).singleItem())
        .isEqualTo(conditionsOnly);
    assertThatThrownBy(() ->
            new SingleItemDetails(
                false, false, LocalDate.of(2022, 1, 2), null, null, null, null, null, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /**
   * A position in sum 2c.
   *
   * @param kind the kind
   * @param item the single item details
   * @return the position
   */
  private static Position position(PositionKind kind, SingleItemDetails item) {
    MachineDetails machine =
        kind == PositionKind.MACHINE
            ? new MachineDetails("Fendt", null, null, null, null, null)
            : null;
    return new Position(
        "p1",
        kind,
        "deadStockSingleItems",
        "Mähdrescher",
        new BigDecimal("140000"),
        1,
        null,
        null,
        null,
        null,
        null,
        null,
        machine,
        null,
        null,
        Instant.EPOCH,
        null,
        item);
  }
}

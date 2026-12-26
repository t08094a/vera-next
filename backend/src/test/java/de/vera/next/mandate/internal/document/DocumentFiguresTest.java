package de.vera.next.mandate.internal.document;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VehicleType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Lines „darunter“ and shares on page 1 (021 FR-004, FR-008; tasks.md T010). */
class DocumentFiguresTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");

  /** Old harvest stocks and clearance work from sum 1; combines and tractors from 2a and 2c. */
  @Test
  @DisplayName(
      "darunter: Vorräte, Aufräumarbeiten, Mähdrescher und Schlepper über Grenze aus 2a und 2c")
  void lines() {
    MandateContent content =
        content(
            List.of(
                harvest("h1", CropType.OLD_HARVEST_STOCKS, "1200"),
                harvest("h2", CropType.CLEARANCE_WORK, "800"),
                grain("h3", "5000"),
                machine("m1", "deadStock", MachineType.COMBINE_HARVESTER, "40000", 1),
                machine("m2", "deadStockSingleItems", MachineType.COMBINE_HARVESTER, "140000", 1),
                machine("m3", "deadStock", MachineType.HARVESTER, "9000", 1),
                tractor("t1", "deadStock", "60000", 2),
                tractor("t2", "deadStock", "50000", 1),
                tractor("t3", "deadStockSingleItems", "70000", 1)));

    DocumentFigures figures = DocumentFigures.of(content, new BigDecimal("50000"));

    assertThat(figures.oldHarvestStocks()).isEqualByComparingTo("1200");
    assertThat(figures.clearanceWork()).isEqualByComparingTo("800");
    assertThat(figures.combineHarvesters()).isEqualByComparingTo("180000");
    assertThat(figures.tractorsAboveLimit()).isEqualByComparingTo("190000");
  }

  /** Shares of precaution and clearance costs in the total, one decimal. */
  @Test
  @DisplayName("Anteile von Vorsorge und Aufräumungskosten an der Gesamtsumme")
  void shares() {
    MandateContent content =
        content(List.of())
            .withPositions(List.of(machine("m1", "deadStock", MachineType.WORKSHOP, "8000", 1)));
    DocumentFigures figures = DocumentFigures.of(content, new BigDecimal("50000"));
    // Total 8000 + 1000 + 500 + 500 = 10000: precaution 10 %, clearance 5 %.
    assertThat(figures.precautionPercent()).isEqualTo("10,0");
    assertThat(figures.clearancePercent()).isEqualTo("5,0");
  }

  /** Whole euros, rounded half up, with thousands separator; characters outside the font. */
  @Test
  @DisplayName("ganze Euro kaufmännisch gerundet; Zeichen außerhalb der Schrift werden „?“")
  void text() {
    assertThat(PdfText.euros(new BigDecimal("1234.49"))).isEqualTo("1.234");
    assertThat(PdfText.euros(new BigDecimal("1234.50"))).isEqualTo("1.235");
    assertThat(PdfText.euros(new BigDecimal("1000000"))).isEqualTo("1.000.000");
    assertThat(PdfText.printable("Müller € „Hof“ ß ł 漢")).isEqualTo("Müller € „Hof“ ß ? ?");
  }

  /**
   * A content with these positions and sums 1 and 7 for the percentages.
   *
   * @param positions the positions
   * @return the content
   */
  private static MandateContent content(List<Position> positions) {
    MandateContent empty =
        new MandateContent(
            new MandateContent.Policyholder(null, null, "Hof", null),
            new MandateContent.Address("Weg", "1", "80331", "München"),
            false,
            null,
            LocalDate.of(2026, 1, 1),
            null,
            null,
            null,
            null,
            new MandateContent.InsuredSums(
                ZERO,
                ZERO,
                ZERO,
                ZERO,
                ZERO,
                ZERO,
                new BigDecimal("1000"),
                new BigDecimal("500"),
                new BigDecimal("500")));
    return empty.withPositions(positions);
  }

  /**
   * A harvest position of a crop type.
   *
   * @param id the ID
   * @param crop the crop type
   * @param amount the amount
   * @return the position
   */
  private static Position harvest(String id, CropType crop, String amount) {
    return withHarvest(id, amount, new HarvestDetails(crop, null, null, null, null, null));
  }

  /**
   * A grain position with area, yield and price.
   *
   * @param id the ID
   * @param amount the amount
   * @return the position
   */
  private static Position grain(String id, String amount) {
    return withHarvest(
        id,
        amount,
        new HarvestDetails(
            CropType.GRAIN,
            new BigDecimal("10"),
            new BigDecimal("50"),
            null,
            null,
            new BigDecimal("10")));
  }

  /**
   * A position of sum 1 with harvest details.
   *
   * @param id the ID
   * @param amount the amount
   * @param harvest the details
   * @return the position
   */
  private static Position withHarvest(String id, String amount, HarvestDetails harvest) {
    return new Position(
        id,
        PositionKind.HARVEST,
        "harvestValue",
        "Ernte " + id,
        new BigDecimal(amount),
        1,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        harvest,
        Instant.EPOCH,
        null);
  }

  /**
   * A machine position.
   *
   * @param id the ID
   * @param sum the sum
   * @param type the machine type
   * @param amount the amount per piece
   * @param quantity the quantity
   * @return the position
   */
  private static Position machine(
      String id, String sum, MachineType type, String amount, int quantity) {
    return new Position(
        id,
        PositionKind.MACHINE,
        sum,
        "Maschine " + id,
        new BigDecimal(amount),
        quantity,
        null,
        null,
        null,
        null,
        null,
        null,
        new MachineDetails("Hersteller", "Typ", null, null, null, type),
        null,
        null,
        Instant.EPOCH,
        null);
  }

  /**
   * A tractor position.
   *
   * @param id the ID
   * @param sum the sum
   * @param amount the amount per piece
   * @param quantity the quantity
   * @return the position
   */
  private static Position tractor(String id, String sum, String amount, int quantity) {
    return new Position(
        id,
        PositionKind.VEHICLE,
        sum,
        "Schlepper " + id,
        new BigDecimal(amount),
        quantity,
        null,
        null,
        null,
        null,
        null,
        new VehicleDetails("AB-C 1", "Hersteller", "Typ", VehicleType.TRACTOR, null, null),
        null,
        null,
        null,
        Instant.EPOCH,
        null);
  }
}

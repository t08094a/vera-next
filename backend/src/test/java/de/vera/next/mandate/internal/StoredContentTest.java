package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the sums of stored content computed when it is read (spec 017 FR-006; data-model.md:
 * TotalSums.totalSumNew, TotalSums.totalSumPrevious; research R2; tasks.md T013).
 */
class StoredContentTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");
  private static final BigDecimal HUNDRED = new BigDecimal("100.00");

  /**
   * A general position of 250.00 € under Totes Inventar.
   *
   * @return the position
   */
  private static Position deadStockPosition() {
    return new Position(
        "P".repeat(22),
        PositionKind.GENERAL,
        "deadStock",
        "Mähwerk",
        new BigDecimal("125.00"),
        2,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        Instant.EPOCH,
        null);
  }

  /**
   * Content with the given sums and positions.
   *
   * @param sums the sums as stored
   * @param positions the positions
   * @return the content
   */
  private static MandateContent content(MandateContent.InsuredSums sums, List<Position> positions) {
    return new MandateContent(
        new MandateContent.Policyholder(null, null, "Erika Testhof", null),
        new MandateContent.Address("Musterweg", "1", "80331", "München"),
        false,
        null,
        LocalDate.of(2026, 1, 1),
        null,
        null,
        null,
        null,
        sums,
        positions,
        List.of());
  }

  /**
   * Nine sums: Totes Inventar and the three single values as given, the other sums 1 to 4 as given
   * in {@code others}.
   *
   * @param others value of the sums 1 to 4 except Totes Inventar
   * @param deadStock Totes Inventar
   * @param single value of each single value 5 to 7
   * @return the sums
   */
  private static MandateContent.InsuredSums sums(
      BigDecimal others, BigDecimal deadStock, BigDecimal single) {
    return new MandateContent.InsuredSums(
        others, deadStock, others, others, others, others, single, single, single);
  }

  /**
   * Summen 1 bis 4 ohne Positionen werden beim Lesen 0,00; Gesamtsumme neu folgt, alt =
   * gespeichert.
   */
  @Test
  @DisplayName("Summen ohne Positionen beim Lesen 0,00; neu berechnet, alt = gespeicherte neu")
  void sumsWithoutPositionsBecomeZero() {
    MandateContent stored = content(sums(HUNDRED, HUNDRED, HUNDRED), List.of());
    TotalSums totals = TotalSums.forCreation(stored.insuredSums());
    assertThat(totals.totalSumNew()).isEqualByComparingTo("900.00");

    StoredContent read = new StoredContent(stored, totals).withSumsFromPositions();

    for (String field : MandateContent.InsuredSums.POSITION_SUMS) {
      assertThat(read.content().insuredSums().byField().get(field)).as(field).isEqualTo(ZERO);
    }
    assertThat(read.content().insuredSums().precautionaryCover()).isEqualTo(HUNDRED);
    assertThat(read.content().insuredSums().fireBrigadeCosts()).isEqualTo(HUNDRED);
    assertThat(read.content().insuredSums().clearanceAndSalvageCosts()).isEqualTo(HUNDRED);
    assertThat(read.totals().totalSumNew()).isEqualByComparingTo("300.00");
    assertThat(read.totals().totalSumPrevious()).isEqualByComparingTo("900.00");
  }

  /** Eine Summe mit Positionen wird beim Lesen auf die Summe ihrer Positionen gesetzt. */
  @Test
  @DisplayName("Summe mit Positionen beim Lesen gleich der Summe ihrer Positionen")
  void sumWithPositionsFollowsThem() {
    MandateContent stored =
        content(sums(ZERO, new BigDecimal("999.00"), ZERO), List.of(deadStockPosition()));

    StoredContent read =
        new StoredContent(stored, TotalSums.forCreation(stored.insuredSums()))
            .withSumsFromPositions();

    assertThat(read.content().insuredSums().deadStock()).isEqualTo(new BigDecimal("250.00"));
    assertThat(read.totals().totalSumNew()).isEqualByComparingTo("250.00");
    assertThat(read.totals().totalSumPrevious()).isEqualByComparingTo("999.00");
  }

  /**
   * Ein bereits berechneter Inhalt bleibt gleich, auch die Gesamtsummen; das Änderungsprotokoll
   * sieht keinen Unterschied.
   */
  @Test
  @DisplayName("Berechneter Inhalt bleibt gleich; keine Scheineinträge im Protokoll")
  void computedContentStaysTheSame() {
    MandateContent stored =
        content(sums(ZERO, new BigDecimal("250.00"), HUNDRED), List.of(deadStockPosition()));
    StoredContent before =
        new StoredContent(
            stored, new TotalSums(new BigDecimal("550.00"), new BigDecimal("300.00")));

    StoredContent read = before.withSumsFromPositions();

    assertThat(read).isEqualTo(before);
    assertThat(read.content().values()).isEqualTo(before.content().values());
    assertThat(read.withSumsFromPositions()).isEqualTo(read);
  }

  /**
   * Ein reduziertes Mandat (004) behält Betrag und Anzahl seiner Positionen und damit seine Summen
   * 1 bis 4, auch nach dem Berechnen beim Lesen (plan.md T-S4).
   */
  @Test
  @DisplayName("Reduziertes Mandat behält seine Summen aus den Positionen")
  void reducedMandateKeepsSums() {
    MandateContent stored =
        content(sums(ZERO, new BigDecimal("250.00"), HUNDRED), List.of(deadStockPosition()));
    TotalSums totals = TotalSums.forCreation(stored.insuredSums());

    StoredContent reduced =
        new StoredContent(MandateRetentionService.withoutNotMandatory(stored), totals)
            .withSumsFromPositions();

    assertThat(reduced.content().insuredSums()).isEqualTo(stored.insuredSums());
    assertThat(reduced.totals()).isEqualTo(totals);
  }

  /** Die Kürzung nach X+4 behält Einzelstück-Angaben und „gewerblich“ (019 FR-016). */
  @Test
  @DisplayName("Kürzung behält Einzelstück-Angaben und gewerblich")
  void reductionKeepsSingleItems() {
    SingleItemDetails item =
        new SingleItemDetails(
            true, false, java.time.LocalDate.of(2022, 1, 1), null, null, "Typ", null, null, null);
    Position position =
        new Position(
            "p".repeat(22),
            PositionKind.GENERAL,
            "deadStockSingleItems",
            "Mähdrescher",
            new BigDecimal("140000"),
            1,
            null,
            "Beschreibung",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            java.time.Instant.EPOCH,
            null,
            item);
    MandateContent base = content(sums(ZERO, ZERO, HUNDRED), List.of(position));
    MandateContent stored =
        new MandateContent(
            base.policyholder(),
            base.address(),
            base.directDebit(),
            base.bankAccount(),
            base.validFrom(),
            base.memberSince(),
            base.publicNote(),
            base.internalNote(),
            base.vatDeductible(),
            base.insuredSums(),
            base.positions(),
            base.groups(),
            base.buildings(),
            Boolean.TRUE);

    MandateContent reduced = MandateRetentionService.withoutNotMandatory(stored);

    assertThat(reduced.commercialOperation()).isTrue();
    assertThat(reduced.positions().getFirst().singleItem()).isEqualTo(item);
    assertThat(reduced.positions().getFirst().description()).isNull();
  }
}

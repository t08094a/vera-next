package de.vera.next.mandate.internal.document;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VehicleType;
import java.math.BigDecimal;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Figures of page 1 derived from the positions (021 FR-004): the lines „darunter“ and the shares of
 * precaution and clearance costs in the total insured sum.
 *
 * @param oldHarvestStocks „1. Vorräte aus alter Ernte“
 * @param clearanceWork „1. Aufräumungsarbeiten“
 * @param combineHarvesters „davon Mähdrescher“ in 2a and 2c
 * @param tractorsAboveLimit „davon Schlepper über …“ in 2a and 2c
 * @param tractorLimit the limit of the tractors
 * @param precautionPercent share of the precaution in the total, one decimal
 * @param clearancePercent share of the clearance costs in the total, one decimal
 */
public record DocumentFigures(
    BigDecimal oldHarvestStocks,
    BigDecimal clearanceWork,
    BigDecimal combineHarvesters,
    BigDecimal tractorsAboveLimit,
    BigDecimal tractorLimit,
    String precautionPercent,
    String clearancePercent) {

  /** Sums of the dead stock whose machines and vehicles count (Jochen 2026-12-22: 2a and 2c). */
  private static final Set<String> DEAD_STOCK = Set.of("deadStock", "deadStockSingleItems");

  /**
   * Computes the figures.
   *
   * @param content the insurance certificate of the version
   * @param tractorLimit the limit of „Schlepper über …“ at closing
   * @return the figures
   */
  public static DocumentFigures of(MandateContent content, BigDecimal tractorLimit) {
    MandateContent.InsuredSums sums = content.insuredSums();
    BigDecimal total = sums.total();
    return new DocumentFigures(
        sum(content, p -> crop(p, CropType.OLD_HARVEST_STOCKS)),
        sum(content, p -> crop(p, CropType.CLEARANCE_WORK)),
        sum(content, p -> DEAD_STOCK.contains(p.insuredSum()) && combine(p)),
        sum(
            content,
            p ->
                DEAD_STOCK.contains(p.insuredSum())
                    && tractor(p)
                    && p.amount().compareTo(tractorLimit) > 0),
        tractorLimit,
        PdfText.percent(sums.precautionaryCover(), total),
        PdfText.percent(sums.clearanceAndSalvageCosts(), total));
  }

  /**
   * The sum of amount × quantity of the matching positions.
   *
   * @param content the content
   * @param matches which positions count
   * @return the sum
   */
  private static BigDecimal sum(MandateContent content, Predicate<Position> matches) {
    return content.positions().stream()
        .filter(matches)
        .map(p -> p.amount().multiply(BigDecimal.valueOf(p.quantity())))
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  /**
   * Whether a position is a harvest position of a crop type.
   *
   * @param position the position
   * @param type the crop type
   * @return whether it matches
   */
  private static boolean crop(Position position, CropType type) {
    return position.harvest() != null && position.harvest().cropType() == type;
  }

  /**
   * Whether a position is a combine harvester.
   *
   * @param position the position
   * @return whether it is one
   */
  private static boolean combine(Position position) {
    MachineDetails machine = position.machine();
    return machine != null && machine.machineType() == MachineType.COMBINE_HARVESTER;
  }

  /**
   * Whether a position is a tractor.
   *
   * @param position the position
   * @return whether it is one
   */
  private static boolean tractor(Position position) {
    VehicleDetails vehicle = position.vehicle();
    return vehicle != null && vehicle.vehicleType() == VehicleType.TRACTOR;
  }
}

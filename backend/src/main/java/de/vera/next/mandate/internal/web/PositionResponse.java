package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.DisplayOrder;
import de.vera.next.mandate.internal.HarvestCalculation;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Measure;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.SingleItemDetails;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.web.PositionInput.MachineInput;
import de.vera.next.mandate.internal.web.PositionInput.MeasureInput;
import de.vera.next.mandate.internal.web.PositionInput.VehicleInput;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A position of a mandate (contracts/openapi.yaml: Position, spec 010 FR-002).
 *
 * <p>Values have the shape of {@link PositionInput}, so the form can show them unchanged. {@link
 * #toString()} names no values.
 *
 * @param id the position ID
 * @param kind the kind
 * @param insuredSum the field name of the insured sum
 * @param title the title
 * @param amount the amount per piece, two decimal places
 * @param quantity the number of pieces
 * @param value amount times quantity, two decimal places
 * @param sortOrder the sort order
 * @param description the description
 * @param internalNote the internal remark
 * @param publicNote the remark for the policyholder
 * @param hasPhoto whether a photo is attached
 * @param vehicle the vehicle details
 * @param machine the machine details
 * @param measure the measure with unit
 * @param harvest the harvest value inputs (014)
 * @param groupId the ID of the group, if the position belongs to one (015)
 * @param singleItem the details of a single item above the value limit (019)
 * @param importReview whether the position comes from the old system and has not been saved since
 *     (024 FR-008)
 * @param templateId the ID of the template it was made from, if any (037)
 */
public record PositionResponse(
    String id,
    String kind,
    String insuredSum,
    String title,
    String amount,
    String quantity,
    String value,
    @Nullable String sortOrder,
    @Nullable String description,
    @Nullable String internalNote,
    @Nullable String publicNote,
    boolean hasPhoto,
    @Nullable VehicleInput vehicle,
    @Nullable MachineInput machine,
    @Nullable MeasureInput measure,
    @Nullable HarvestOutput harvest,
    @Nullable String groupId,
    @Nullable SingleItemOutput singleItem,
    boolean importReview,
    @Nullable String templateId) {

  /** Order of FR-006: with sort order first, ascending; then by title; then by creation. */
  private static final Comparator<Position> ORDER = DisplayOrder.POSITIONS;

  /**
   * Converts the positions in display order.
   *
   * @param positions the stored positions
   * @param vatDeductible whether the mandate is VAT-deductible (unrounded values of harvest values)
   * @return the answers
   */
  static List<PositionResponse> of(List<Position> positions, boolean vatDeductible) {
    return positions.stream().sorted(ORDER).map(p -> of(p, vatDeductible)).toList();
  }

  /**
   * Converts a position.
   *
   * @param p the position
   * @param vatDeductible whether the mandate is VAT-deductible
   * @return the answer
   */
  static PositionResponse of(Position p, boolean vatDeductible) {
    VehicleDetails v = p.vehicle();
    MachineDetails m = p.machine();
    Measure q = p.measure();
    return new PositionResponse(
        p.id(),
        p.kind().name(),
        p.insuredSum(),
        p.title(),
        MandateContent.plain(p.amount()),
        Integer.toString(p.quantity()),
        MandateContent.plain(p.value()),
        p.sortOrder() == null ? null : p.sortOrder().toString(),
        p.description(),
        p.internalNote(),
        p.publicNote(),
        p.photoId() != null,
        v == null
            ? null
            : new VehicleInput(
                v.registrationPlate(),
                v.manufacturer(),
                v.model(),
                v.vehicleType() == null ? null : v.vehicleType().name(),
                v.firstRegistration() == null ? null : v.firstRegistration().toString(),
                v.vin()),
        m == null
            ? null
            : new MachineInput(
                m.manufacturer(),
                m.model(),
                m.serialNumber(),
                m.yearOfManufacture() == null ? null : m.yearOfManufacture().toString(),
                m.variant(),
                m.machineType() == null ? null : m.machineType().name()),
        q == null ? null : new MeasureInput(q.value().toPlainString(), q.unit().name()),
        HarvestOutput.of(p.harvest(), vatDeductible),
        p.groupId(),
        SingleItemOutput.of(p.singleItem()),
        Boolean.TRUE.equals(p.importReview()),
        p.templateId());
  }

  /**
   * Details of a single item above the value limit in the answer (contracts/openapi.yaml:
   * SingleItem, 019).
   *
   * @param mostlyUsedOutside used more than the share of the rules outside the insured farm
   * @param contractingCommunity belongs to a contracting co-ownership
   * @param firstDepreciationOn the 1st of January of the first depreciation, ISO date
   * @param acquiredOn the day of acquisition, ISO date
   * @param price the price, two decimal places
   * @param model the type
   * @param yearOfManufacture the year of manufacture
   * @param registrationPlate the registration plate
   * @param serialNumber the machine or chassis number
   */
  public record SingleItemOutput(
      boolean mostlyUsedOutside,
      boolean contractingCommunity,
      @Nullable String firstDepreciationOn,
      @Nullable String acquiredOn,
      @Nullable String price,
      @Nullable String model,
      @Nullable String yearOfManufacture,
      @Nullable String registrationPlate,
      @Nullable String serialNumber) {

    /**
     * Converts the stored details.
     *
     * @param s the details, or null
     * @return the answer, or null
     */
    static @Nullable SingleItemOutput of(@Nullable SingleItemDetails s) {
      if (s == null) {
        return null;
      }
      return new SingleItemOutput(
          s.mostlyUsedOutside(),
          s.contractingCommunity(),
          s.firstDepreciationOn() == null ? null : s.firstDepreciationOn().toString(),
          s.acquiredOn() == null ? null : s.acquiredOn().toString(),
          s.price() == null ? null : MandateContent.plain(s.price()),
          s.model(),
          s.yearOfManufacture() == null ? null : s.yearOfManufacture().toString(),
          s.registrationPlate(),
          s.serialNumber());
    }

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "SingleItemOutput[redacted]";
    }
  }

  /**
   * Hides all values.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "PositionResponse[id=" + id + "]";
  }

  /**
   * Harvest value inputs in the answer (contracts/openapi.yaml: Harvest, 014).
   *
   * @param cropType the crop type
   * @param area the area in ha
   * @param yieldPerHectare the yield per ha
   * @param yieldUnit the unit of a Sonderkultur
   * @param quantity the quantity in dt or m³
   * @param price the price per unit
   * @param unroundedAmount the value before rounding up to 50 €, only for calculated harvest values
   *     of VAT-deductible mandates (FR-011)
   */
  public record HarvestOutput(
      String cropType,
      @Nullable String area,
      @Nullable String yieldPerHectare,
      @Nullable String yieldUnit,
      @Nullable String quantity,
      @Nullable String price,
      @Nullable String unroundedAmount) {

    /**
     * Converts the stored inputs.
     *
     * @param h the inputs, or null
     * @param vatDeductible whether the mandate is VAT-deductible
     * @return the answer, or null
     */
    static @Nullable HarvestOutput of(@Nullable HarvestDetails h, boolean vatDeductible) {
      if (h == null) {
        return null;
      }
      return new HarvestOutput(
          h.cropType().name(),
          plain(h.area()),
          plain(h.yieldPerHectare()),
          h.yieldUnit() == null ? null : h.yieldUnit().name(),
          plain(h.quantity()),
          plain(h.price()),
          vatDeductible && h.cropType().calculated()
              ? MandateContent.plain(HarvestCalculation.value(h))
              : null);
    }

    /**
     * Writes a decimal without exponent.
     *
     * @param value the value, or null
     * @return the text, or null
     */
    private static @Nullable String plain(@Nullable BigDecimal value) {
      return value == null ? null : value.toPlainString();
    }

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "HarvestOutput[redacted]";
    }
  }
}

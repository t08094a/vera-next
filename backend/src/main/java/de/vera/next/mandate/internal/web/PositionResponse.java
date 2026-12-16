package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Measure;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.web.PositionInput.MachineInput;
import de.vera.next.mandate.internal.web.PositionInput.MeasureInput;
import de.vera.next.mandate.internal.web.PositionInput.VehicleInput;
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
    @Nullable MeasureInput measure) {

  /** Order of FR-006: with sort order first, ascending; then by title; then by creation. */
  private static final Comparator<Position> ORDER =
      Comparator.comparingInt(
              (Position p) -> p.sortOrder() == null ? Integer.MAX_VALUE : p.sortOrder())
          .thenComparing(Position::title, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(Position::createdAt);

  /**
   * Converts the positions in display order.
   *
   * @param positions the stored positions
   * @return the answers
   */
  static List<PositionResponse> of(List<Position> positions) {
    return positions.stream().sorted(ORDER).map(PositionResponse::of).toList();
  }

  /**
   * Converts a position.
   *
   * @param p the position
   * @return the answer
   */
  static PositionResponse of(Position p) {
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
        q == null ? null : new MeasureInput(q.value().toPlainString(), q.unit().name()));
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
}

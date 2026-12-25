package de.vera.next.mandate.internal.search;

import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.SingleItemDetails;
import de.vera.next.mandate.internal.VehicleDetails;
import java.math.BigDecimal;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Positions for the tests of the search; all values are invented. */
final class TestPositions {

  /** Utility class. */
  private TestPositions() {}

  /**
   * A general position with texts.
   *
   * @param title the title
   * @param description the description, optional
   * @param internalNote the internal remark, optional
   * @param publicNote the external remark, optional
   * @return the position
   */
  static Position general(
      String title,
      @Nullable String description,
      @Nullable String internalNote,
      @Nullable String publicNote) {
    return position(
        PositionKind.GENERAL, title, description, internalNote, publicNote, null, null, null, null);
  }

  /**
   * A vehicle.
   *
   * @param title the title
   * @param vehicle the details
   * @return the position
   */
  static Position vehicle(String title, VehicleDetails vehicle) {
    return position(PositionKind.VEHICLE, title, null, null, null, vehicle, null, null, null);
  }

  /**
   * A machine.
   *
   * @param title the title
   * @param machine the details
   * @return the position
   */
  static Position machine(String title, MachineDetails machine) {
    return position(PositionKind.MACHINE, title, null, null, null, null, machine, null, null);
  }

  /**
   * A harvest value.
   *
   * @param title the title
   * @param harvest the inputs
   * @return the position
   */
  static Position harvest(String title, HarvestDetails harvest) {
    return position(PositionKind.HARVEST, title, null, null, null, null, null, harvest, null);
  }

  /**
   * A single item.
   *
   * @param title the title
   * @param item the details
   * @return the position
   */
  static Position singleItem(String title, SingleItemDetails item) {
    return position(PositionKind.GENERAL, title, null, null, null, null, null, null, item);
  }

  /**
   * Builds a position.
   *
   * @param kind the kind
   * @param title the title
   * @param description the description
   * @param internalNote the internal remark
   * @param publicNote the external remark
   * @param vehicle the vehicle details
   * @param machine the machine details
   * @param harvest the harvest inputs
   * @param item the single item details
   * @return the position
   */
  private static Position position(
      PositionKind kind,
      String title,
      @Nullable String description,
      @Nullable String internalNote,
      @Nullable String publicNote,
      @Nullable VehicleDetails vehicle,
      @Nullable MachineDetails machine,
      @Nullable HarvestDetails harvest,
      @Nullable SingleItemDetails item) {
    return new Position(
        "P".repeat(22),
        kind,
        "deadStock",
        title,
        new BigDecimal("4711.00"),
        1,
        null,
        description,
        internalNote,
        publicNote,
        null,
        vehicle,
        machine,
        null,
        harvest,
        Instant.EPOCH,
        null,
        item);
  }
}

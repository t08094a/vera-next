package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * An insurance position of a mandate (spec 010 FR-002, data-model.md: Position), part of the
 * encrypted content.
 *
 * <p>Texts are trimmed and non-empty; optional values are {@code null} when missing. The vehicle
 * details are present exactly for kind {@link PositionKind#VEHICLE}, the machine details exactly
 * for {@link PositionKind#MACHINE}; a measure only for {@code GENERAL} and {@code MACHINE} (spec
 * 011). {@link #toString()} names no values.
 *
 * @param id the ID, 22 characters Base64url
 * @param kind the kind
 * @param insuredSum the field name of the insured sum the position belongs to
 * @param title the title
 * @param amount the amount per piece, two decimal places
 * @param quantity the number of pieces, at least 1
 * @param sortOrder the sort order, optional
 * @param description the description, optional
 * @param internalNote the internal remark, optional
 * @param publicNote the remark for the policyholder, optional
 * @param photoId the ID of the photo, if one is attached
 * @param vehicle the vehicle details, exactly for kind {@code VEHICLE}
 * @param machine the machine details, exactly for kind {@code MACHINE}
 * @param measure the measure with unit, optional, not for kind {@code VEHICLE}
 * @param harvest the harvest value inputs, exactly for kind {@code HARVEST} (014)
 * @param createdAt time of creation, for the order on equal sort keys
 * @param groupId the ID of the group of the same sum the position belongs to, optional (015)
 * @param singleItem the details of a single item above the value limit, optional, not for kind
 *     {@code HARVEST}; model, year, plate and number only for kind {@code GENERAL} (019)
 * @param importReview {@code true} for a position taken over from the old system that the trusted
 *     person has not saved since (024 FR-008), otherwise {@code null}; it does not block closing
 * @param templateId the ID of the template it was made from or matched with at the import,
 *     otherwise {@code null}; never follows the catalog and never changes (037 FR-009)
 */
public record Position(
    String id,
    PositionKind kind,
    String insuredSum,
    String title,
    BigDecimal amount,
    int quantity,
    @Nullable Integer sortOrder,
    @Nullable String description,
    @Nullable String internalNote,
    @Nullable String publicNote,
    @Nullable String photoId,
    @Nullable VehicleDetails vehicle,
    @Nullable MachineDetails machine,
    @Nullable Measure measure,
    @Nullable HarvestDetails harvest,
    Instant createdAt,
    @Nullable String groupId,
    @Nullable SingleItemDetails singleItem,
    @Nullable Boolean importReview,
    @Nullable String templateId) {

  /**
   * Checks the kind rule and normalizes the amount.
   *
   * @throws IllegalArgumentException if kind and details or measure do not match or the quantity is
   *     below 1
   */
  public Position {
    if ((kind == PositionKind.VEHICLE) != (vehicle != null)) {
      throw new IllegalArgumentException("Vehicle details exactly for kind VEHICLE");
    }
    if ((kind == PositionKind.MACHINE) != (machine != null)) {
      throw new IllegalArgumentException("Machine details exactly for kind MACHINE");
    }
    if (kind == PositionKind.VEHICLE && measure != null) {
      throw new IllegalArgumentException("No measure for kind VEHICLE");
    }
    if ((kind == PositionKind.HARVEST) != (harvest != null)) {
      throw new IllegalArgumentException("Harvest details exactly for kind HARVEST");
    }
    if (kind == PositionKind.HARVEST && (measure != null || quantity != 1)) {
      throw new IllegalArgumentException("No measure and quantity 1 for kind HARVEST (014)");
    }
    if (quantity < 1) {
      throw new IllegalArgumentException("Quantity at least 1");
    }
    if (singleItem != null
        && (kind == PositionKind.HARVEST
            || (kind != PositionKind.GENERAL && singleItem.hasDescription()))) {
      throw new IllegalArgumentException("Single item details not for this kind (019 FR-004)");
    }
    amount = amount.setScale(2);
    importReview = Boolean.TRUE.equals(importReview) ? Boolean.TRUE : null;
  }

  /**
   * A position without template and without the mark of the import from the old system (024
   * FR-008).
   *
   * @param id the ID
   * @param kind the kind
   * @param insuredSum the field name of the insured sum
   * @param title the title
   * @param amount the amount per piece
   * @param quantity the number of pieces
   * @param sortOrder the sort order, optional
   * @param description the description, optional
   * @param internalNote the internal remark, optional
   * @param publicNote the remark for the policyholder, optional
   * @param photoId the ID of the photo, optional
   * @param vehicle the vehicle details
   * @param machine the machine details
   * @param measure the measure, optional
   * @param harvest the harvest value inputs
   * @param createdAt time of creation
   * @param groupId the group ID, optional
   * @param singleItem the single item details, optional
   */
  @SuppressWarnings("TooManyParameters") // the fields of a position
  public Position(
      String id,
      PositionKind kind,
      String insuredSum,
      String title,
      BigDecimal amount,
      int quantity,
      @Nullable Integer sortOrder,
      @Nullable String description,
      @Nullable String internalNote,
      @Nullable String publicNote,
      @Nullable String photoId,
      @Nullable VehicleDetails vehicle,
      @Nullable MachineDetails machine,
      @Nullable Measure measure,
      @Nullable HarvestDetails harvest,
      Instant createdAt,
      @Nullable String groupId,
      @Nullable SingleItemDetails singleItem) {
    this(
        id,
        kind,
        insuredSum,
        title,
        amount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        groupId,
        singleItem,
        null,
        null);
  }

  /**
   * A position without single item details, as before 019.
   *
   * @param id the ID
   * @param kind the kind
   * @param insuredSum the field name of the insured sum
   * @param title the title
   * @param amount the amount per piece
   * @param quantity the number of pieces
   * @param sortOrder the sort order, optional
   * @param description the description, optional
   * @param internalNote the internal remark, optional
   * @param publicNote the remark for the policyholder, optional
   * @param photoId the ID of the photo, optional
   * @param vehicle the vehicle details
   * @param machine the machine details
   * @param measure the measure, optional
   * @param harvest the harvest value inputs
   * @param createdAt time of creation
   * @param groupId the group ID, optional
   */
  @SuppressWarnings("TooManyParameters") // the fields of a position
  public Position(
      String id,
      PositionKind kind,
      String insuredSum,
      String title,
      BigDecimal amount,
      int quantity,
      @Nullable Integer sortOrder,
      @Nullable String description,
      @Nullable String internalNote,
      @Nullable String publicNote,
      @Nullable String photoId,
      @Nullable VehicleDetails vehicle,
      @Nullable MachineDetails machine,
      @Nullable Measure measure,
      @Nullable HarvestDetails harvest,
      Instant createdAt,
      @Nullable String groupId) {
    this(
        id,
        kind,
        insuredSum,
        title,
        amount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        groupId,
        null);
  }

  /**
   * A position without a group.
   *
   * @param id the ID
   * @param kind the kind
   * @param insuredSum the field name of the insured sum
   * @param title the title
   * @param amount the amount per piece
   * @param quantity the number of pieces
   * @param sortOrder the sort order, optional
   * @param description the description, optional
   * @param internalNote the internal remark, optional
   * @param publicNote the remark for the policyholder, optional
   * @param photoId the ID of the photo, optional
   * @param vehicle the vehicle details
   * @param machine the machine details
   * @param measure the measure, optional
   * @param harvest the harvest value inputs
   * @param createdAt time of creation
   */
  @SuppressWarnings("TooManyParameters") // the fields of a position
  public Position(
      String id,
      PositionKind kind,
      String insuredSum,
      String title,
      BigDecimal amount,
      int quantity,
      @Nullable Integer sortOrder,
      @Nullable String description,
      @Nullable String internalNote,
      @Nullable String publicNote,
      @Nullable String photoId,
      @Nullable VehicleDetails vehicle,
      @Nullable MachineDetails machine,
      @Nullable Measure measure,
      @Nullable HarvestDetails harvest,
      Instant createdAt) {
    this(
        id,
        kind,
        insuredSum,
        title,
        amount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        null);
  }

  /**
   * The value of the position: amount times quantity (FR-005).
   *
   * @return the value with two decimal places
   */
  public BigDecimal value() {
    return amount.multiply(BigDecimal.valueOf(quantity)).setScale(2);
  }

  /**
   * Returns the position with another photo.
   *
   * @param newPhotoId the photo ID, or null to remove it
   * @return the changed position
   */
  public Position withPhoto(@Nullable String newPhotoId) {
    return new Position(
        id,
        kind,
        insuredSum,
        title,
        amount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        newPhotoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        groupId,
        singleItem,
        importReview,
        templateId);
  }

  /**
   * Returns the position with another amount.
   *
   * @param newAmount the amount per piece
   * @return the changed position
   */
  public Position withAmount(BigDecimal newAmount) {
    return new Position(
        id,
        kind,
        insuredSum,
        title,
        newAmount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        groupId,
        singleItem,
        importReview,
        templateId);
  }

  /**
   * Returns the harvest value position with other inputs and the amount that follows from them (014
   * FR-010).
   *
   * @param newHarvest the inputs
   * @param newAmount the amount
   * @return the changed position
   */
  public Position withHarvest(HarvestDetails newHarvest, BigDecimal newAmount) {
    return new Position(
        id,
        kind,
        insuredSum,
        title,
        newAmount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        newHarvest,
        createdAt,
        groupId,
        singleItem,
        importReview,
        templateId);
  }

  /**
   * Returns the position with other single item details (019).
   *
   * @param newSingleItem the details
   * @return the changed position
   */
  public Position withSingleItem(SingleItemDetails newSingleItem) {
    return new Position(
        id,
        kind,
        insuredSum,
        title,
        amount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        groupId,
        newSingleItem,
        importReview,
        templateId);
  }

  /**
   * Returns the position in another group or without one (015 FR-007).
   *
   * @param newGroupId the group ID, or null
   * @return the changed position
   */
  public Position withGroup(@Nullable String newGroupId) {
    return new Position(
        id,
        kind,
        insuredSum,
        title,
        amount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        newGroupId,
        singleItem,
        importReview,
        templateId);
  }

  /**
   * Returns the position with the template it was made from (037 FR-009, FR-017).
   *
   * @param newTemplateId the template ID, or null
   * @return the changed position
   */
  public Position withTemplate(@Nullable String newTemplateId) {
    return new Position(
        id,
        kind,
        insuredSum,
        title,
        amount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        groupId,
        singleItem,
        importReview,
        newTemplateId);
  }

  /**
   * Adds the values for the change log (data-model.md: Änderungsprotokoll); the photo appears only
   * as {@code PRESENT}.
   *
   * @param values the target
   */
  void putValues(Map<String, String> values) {
    String prefix = "positions." + id + ".";
    values.put(prefix + "kind", kind.name());
    values.put(prefix + "insuredSum", insuredSum);
    values.put(prefix + "title", title);
    values.put(prefix + "amount", MandateContent.plain(amount));
    values.put(prefix + "quantity", Integer.toString(quantity));
    if (sortOrder != null) {
      values.put(prefix + "sortOrder", sortOrder.toString());
    }
    if (description != null) {
      values.put(prefix + "description", description);
    }
    if (internalNote != null) {
      values.put(prefix + "internalNote", internalNote);
    }
    if (publicNote != null) {
      values.put(prefix + "publicNote", publicNote);
    }
    if (photoId != null) {
      values.put(prefix + "photo", photoId);
    }
    if (vehicle != null) {
      vehicle.putValues(values, prefix + "vehicle.");
    }
    if (machine != null) {
      machine.putValues(values, prefix + "machine.");
    }
    if (measure != null) {
      measure.putValues(values, prefix + "measure.");
    }
    if (harvest != null) {
      harvest.putValues(values, prefix + "harvest.");
    }
    if (groupId != null) {
      values.put(prefix + "groupId", groupId);
    }
    if (singleItem != null) {
      singleItem.putValues(values, prefix + "singleItem.");
    }
    if (importReview != null) {
      values.put(prefix + "importReview", "true");
    }
    if (templateId != null) {
      values.put(prefix + "templateId", templateId);
    }
  }

  /**
   * The position marked for review after the import from the old system (024 FR-008).
   *
   * @return the marked position
   */
  public Position markedForReview() {
    return new Position(
        id,
        kind,
        insuredSum,
        title,
        amount,
        quantity,
        sortOrder,
        description,
        internalNote,
        publicNote,
        photoId,
        vehicle,
        machine,
        measure,
        harvest,
        createdAt,
        groupId,
        singleItem,
        Boolean.TRUE,
        templateId);
  }

  /**
   * Hides all values.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "Position[id=" + id + "]";
  }
}

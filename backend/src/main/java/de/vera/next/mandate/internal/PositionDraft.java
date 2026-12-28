package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * The checked fields of a position as entered (spec 010 FR-002, FR-011), without the values kept by
 * the system.
 *
 * @param kind the kind
 * @param insuredSum the field name of the insured sum
 * @param title the title
 * @param amount the amount per piece
 * @param quantity the number of pieces
 * @param sortOrder the sort order, optional
 * @param description the description, optional
 * @param internalNote the internal remark, optional
 * @param publicNote the remark for the policyholder, optional
 * @param vehicle the vehicle details, exactly for kind {@code VEHICLE}
 * @param machine the machine details, exactly for kind {@code MACHINE}
 * @param measure the measure with unit, optional, not for kind {@code VEHICLE}
 * @param harvest the harvest value inputs, exactly for kind {@code HARVEST} (014); for calculated
 *     crops the amount is the value without rounding to 50 €
 * @param groupId the ID of the group the position is assigned to, optional (015 FR-003); checked
 *     against the groups of the mandate when applied
 * @param singleItem the details of a single item above the value limit, optional (019)
 * @param templateId the ID of the template the position is made from, optional (037 FR-009);
 *     checked against the catalog when adding and against the stored position when changing
 */
public record PositionDraft(
    PositionKind kind,
    String insuredSum,
    String title,
    BigDecimal amount,
    int quantity,
    @Nullable Integer sortOrder,
    @Nullable String description,
    @Nullable String internalNote,
    @Nullable String publicNote,
    @Nullable VehicleDetails vehicle,
    @Nullable MachineDetails machine,
    @Nullable Measure measure,
    @Nullable HarvestDetails harvest,
    @Nullable String groupId,
    @Nullable SingleItemDetails singleItem,
    @Nullable String templateId) {

  /**
   * Builds the stored position with the template of the input.
   *
   * @param id the position ID
   * @param photoId the photo ID, if any
   * @param createdAt time of creation
   * @return the position
   */
  public Position toPosition(String id, @Nullable String photoId, Instant createdAt) {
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
        null,
        templateId);
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "PositionDraft[redacted]";
  }
}

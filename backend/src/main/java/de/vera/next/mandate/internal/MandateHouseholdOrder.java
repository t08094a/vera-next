package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.HouseholdOrderInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Changes the order of the household contents of an own active mandate by drag and drop: the
 * buildings and, per building, its rooms (spec 016 FR-006a, FR-006b, FR-008; research R13).
 *
 * <p>The change goes through {@link MandateService#changeContent}, so ownership, status, version,
 * encryption and change log are the same as for positions and groups (FR-012). Only a complete list
 * of the own buildings and rooms is accepted (threat T-B5).
 */
@Service
public class MandateHouseholdOrder {

  private final MandateService mandates;
  private final PositionValidator validator;

  /**
   * Creates the service.
   *
   * @param mandates the mandate service
   * @param validator check of inputs
   */
  MandateHouseholdOrder(MandateService mandates, PositionValidator validator) {
    this.mandates = mandates;
    this.validator = validator;
  }

  /**
   * Sets the new order.
   *
   * @param mandateId the public ID of the mandate
   * @param version the version the change is based on
   * @param input the unchecked new order
   * @return the mandate after the change
   * @throws ValidationFailedException field {@code buildings} or {@code rooms} with {@code
   *     NOT_A_PERMUTATION} if the order does not name exactly the buildings or the rooms of the
   *     mandate
   */
  public MandateView reorder(String mandateId, long version, HouseholdOrderInput input) {
    HouseholdOrder order = validator.validateHouseholdOrder(input);
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          requirePermutation(
              "buildings",
              order.buildings().stream().map(HouseholdOrder.BuildingRooms::buildingId).toList(),
              content.buildings().stream().map(Building::id).toList());
          requirePermutation(
              "rooms",
              order.buildings().stream().flatMap(entry -> entry.roomIds().stream()).toList(),
              content.groups().stream()
                  .filter(PositionGroup::isRoom)
                  .map(PositionGroup::id)
                  .toList());
          // Rooms may share a name in a building (016 FR-007); the page shows the conflict.
          return content.withHouseholdOrder(order);
        });
  }

  /**
   * Requires that a list names every expected ID exactly once and nothing else.
   *
   * @param field the field of the error
   * @param named the IDs of the order
   * @param expected the IDs of the mandate
   * @throws ValidationFailedException with {@code NOT_A_PERMUTATION}
   */
  private static void requirePermutation(String field, List<String> named, List<String> expected) {
    Set<String> unique = new HashSet<>(named);
    if (unique.size() != named.size() || !unique.equals(new HashSet<>(expected))) {
      throw new ValidationFailedException(List.of(new FieldError(field, "NOT_A_PERMUTATION")));
    }
  }
}

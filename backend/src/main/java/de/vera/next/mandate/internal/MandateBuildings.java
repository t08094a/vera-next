package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.BuildingInput;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Creates, renames and removes the buildings under the household contents of an own active mandate
 * (spec 016 FR-002, FR-006, FR-009, FR-013; research R4).
 *
 * <p>Each operation changes the content through {@link MandateService#changeContent}, so ownership,
 * status, version, encryption and change log are the same as for positions and groups (FR-012). A
 * new building comes last and gets its two standard groups in the same change; the last building
 * can never be removed (threat T-B3).
 */
@Service
public class MandateBuildings {

  /** Bytes of a building ID: 128 random bits. */
  private static final int ID_BYTES = 16;

  private final MandateService mandates;
  private final PositionValidator validator;
  private final MandatePhotoStore photos;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param mandates the mandate service
   * @param validator check of inputs
   * @param photos removal of photos of removed positions
   */
  MandateBuildings(MandateService mandates, PositionValidator validator, MandatePhotoStore photos) {
    this.mandates = mandates;
    this.validator = validator;
    this.photos = photos;
  }

  /**
   * Adds a building at the end, with its two standard groups (016 FR-002, FR-006a).
   *
   * @param mandateId the public ID of the mandate
   * @param version the version the change is based on
   * @param input the unchecked building
   * @return the mandate after the change
   * @throws ValidationFailedException field {@code buildings} with {@code TOO_MANY} beyond 20
   *     buildings, field {@code name} with {@code DUPLICATE}
   */
  public MandateView add(String mandateId, long version, BuildingInput input) {
    String name = validator.validateBuilding(input);
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          if (content.buildings().size() >= Building.MAX_BUILDINGS) {
            throw new ValidationFailedException(List.of(new FieldError("buildings", "TOO_MANY")));
          }
          requireUniqueName(content.buildings(), name, null);
          Building building = new Building(newId(), name, now);
          List<Building> buildings = new ArrayList<>(content.buildings());
          buildings.add(building);
          List<PositionGroup> groups = new ArrayList<>(content.groups());
          groups.add(PositionGroup.standard(building.id(), GroupKind.HOUSEHOLD_MISC));
          groups.add(PositionGroup.standard(building.id(), GroupKind.HOUSEHOLD_NON_OWNER));
          return content.withBuildings(buildings, groups, content.positions());
        });
  }

  /**
   * Renames a building.
   *
   * @param mandateId the public ID of the mandate
   * @param buildingId the building
   * @param version the version the change is based on
   * @param input the unchecked building
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the building does not exist
   * @throws ValidationFailedException field {@code name} with {@code DUPLICATE}
   */
  public MandateView update(
      String mandateId, String buildingId, long version, BuildingInput input) {
    String name = validator.validateBuilding(input);
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          List<Building> buildings = new ArrayList<>(content.buildings());
          int index = indexOf(buildings, buildingId);
          requireUniqueName(buildings, name, buildingId);
          buildings.set(index, buildings.get(index).withName(name));
          return content.withBuildings(buildings, content.groups(), content.positions());
        });
  }

  /**
   * Removes a building with its rooms, standard groups, their positions and the photos of those
   * (016 FR-009). The last building stays; a building with positions is removed only after the
   * confirmation.
   *
   * @param mandateId the public ID of the mandate
   * @param buildingId the building
   * @param version the version the change is based on
   * @param contentsDeletionConfirmed whether the user confirmed that rooms and positions are
   *     deleted
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the building does not exist
   * @throws ValidationFailedException with {@code LAST_BUILDING} for the last building, with {@code
   *     CONFIRMATION_REQUIRED} for a building with positions without confirmation
   */
  public MandateView remove(
      String mandateId, String buildingId, long version, boolean contentsDeletionConfirmed) {
    Set<String> removedPhotos = new HashSet<>();
    MandateView view =
        mandates.changeContent(
            mandateId,
            version,
            (content, document, now) -> {
              List<Building> buildings = new ArrayList<>(content.buildings());
              buildings.remove(indexOf(buildings, buildingId));
              if (buildings.isEmpty()) {
                throw new ValidationFailedException(
                    List.of(new FieldError("buildings", "LAST_BUILDING")));
              }
              Set<String> groupIds = new HashSet<>();
              content.groups().stream()
                  .filter(group -> buildingId.equals(group.buildingId()))
                  .forEach(group -> groupIds.add(group.id()));
              List<Position> removed =
                  content.positions().stream()
                      .filter(position -> groupIds.contains(position.groupId()))
                      .toList();
              if (!removed.isEmpty() && !contentsDeletionConfirmed) {
                throw new ValidationFailedException(
                    List.of(new FieldError("building", "CONFIRMATION_REQUIRED")));
              }
              removedPhotos.clear();
              removed.stream()
                  .map(Position::photoId)
                  .filter(Objects::nonNull)
                  .forEach(removedPhotos::add);
              return content.withBuildings(
                  buildings,
                  content.groups().stream()
                      .filter(group -> !groupIds.contains(group.id()))
                      .toList(),
                  content.positions().stream()
                      .filter(position -> !groupIds.contains(position.groupId()))
                      .toList());
            });
    // Only after the change is stored, so a failed change keeps the photos (threat T-B2).
    if (!removedPhotos.isEmpty()) {
      photos.remove(Set.copyOf(removedPhotos));
    }
    return view;
  }

  /**
   * Rejects a name that another building of the mandate has, without regard to case.
   *
   * @param buildings the buildings
   * @param name the checked name
   * @param ownId the ID of the renamed building, or null when adding
   * @throws ValidationFailedException field {@code name} with {@code DUPLICATE}
   */
  private static void requireUniqueName(
      List<Building> buildings, String name, @Nullable String ownId) {
    String lower = name.toLowerCase(Locale.ROOT);
    if (buildings.stream()
        .anyMatch(b -> !b.id().equals(ownId) && b.name().toLowerCase(Locale.ROOT).equals(lower))) {
      throw new ValidationFailedException(List.of(new FieldError("name", "DUPLICATE")));
    }
  }

  /**
   * Finds a building by ID.
   *
   * @param buildings the buildings
   * @param buildingId the ID
   * @return the index
   * @throws ResourceNotAccessibleException if there is none
   */
  private static int indexOf(List<Building> buildings, String buildingId) {
    for (int i = 0; i < buildings.size(); i++) {
      if (buildings.get(i).id().equals(buildingId)) {
        return i;
      }
    }
    throw new ResourceNotAccessibleException();
  }

  /**
   * Creates a new random ID.
   *
   * @return 22 characters Base64url
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}

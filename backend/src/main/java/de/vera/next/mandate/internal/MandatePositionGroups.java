package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.PositionGroupInput;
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
 * Creates, changes and removes the position groups of an own active mandate, such as rooms and
 * stables (spec 015 FR-001, FR-002, FR-007, FR-010; research R3, R5, R6).
 *
 * <p>Each operation changes the content through {@link MandateService#changeContent}, so ownership,
 * status, version, encryption and change log are the same as for positions (FR-008).
 */
@Service
public class MandatePositionGroups {

  /** Bytes of a group ID: 128 random bits. */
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
  MandatePositionGroups(
      MandateService mandates, PositionValidator validator, MandatePhotoStore photos) {
    this.mandates = mandates;
    this.validator = validator;
    this.photos = photos;
  }

  /**
   * Adds a group.
   *
   * @param mandateId the public ID of the mandate
   * @param version the version the change is based on
   * @param input the unchecked group
   * @return the mandate after the change
   */
  public MandateView add(String mandateId, long version, PositionGroupInput input) {
    GroupDraft draft = validator.validateGroup(input);
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          if (ownGroups(content.groups()) >= PositionGroup.MAX_GROUPS) {
            throw new ValidationFailedException(List.of(new FieldError("groups", "TOO_MANY")));
          }
          requireBuilding(content, draft);
          requireUniqueName(content.groups(), draft, null);
          List<PositionGroup> groups = new ArrayList<>(content.groups());
          // Appended, so a new room comes last among the rooms of its building (016 FR-006b).
          groups.add(draft.toGroup(newId(), now));
          return content.withGroups(groups, content.positions());
        });
  }

  /**
   * Changes the kind, name or sort order of a group, or the building of a room; its sum stays. A
   * room in another building moves there with its positions and comes last among its rooms (016
   * FR-006b, FR-008).
   *
   * @param mandateId the public ID of the mandate
   * @param groupId the ID of the group
   * @param version the version the change is based on
   * @param input the unchecked group
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the group does not exist
   * @throws ValidationFailedException field {@code group} with {@code STANDARD_GROUP} for a
   *     standard group (016)
   */
  public MandateView update(
      String mandateId, String groupId, long version, PositionGroupInput input) {
    GroupDraft draft = validator.validateGroup(input);
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          List<PositionGroup> groups = new ArrayList<>(content.groups());
          int index = indexOf(groups, groupId);
          PositionGroup old = groups.get(index);
          requireNoStandardGroup(old);
          if (!old.insuredSum().equals(draft.insuredSum())) {
            throw new ValidationFailedException(List.of(new FieldError("insuredSum", "IMMUTABLE")));
          }
          requireBuilding(content, draft);
          requireUniqueName(groups, draft, groupId);
          PositionGroup changed = draft.toGroup(old.id(), old.createdAt());
          if (Objects.equals(old.buildingId(), changed.buildingId())) {
            groups.set(index, changed);
          } else {
            groups.remove(index);
            groups.add(changed);
          }
          return content.withGroups(groups, content.positions());
        });
  }

  /**
   * Removes a group together with its positions and their photos (FR-007 as decided on 2026-12-17).
   * A group with positions is removed only after the confirmation.
   *
   * @param mandateId the public ID of the mandate
   * @param groupId the ID of the group
   * @param version the version the change is based on
   * @param positionsDeletionConfirmed whether the user confirmed that the positions of the group
   *     are deleted too
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the group does not exist
   * @throws ValidationFailedException field {@code group} with {@code STANDARD_GROUP} for a
   *     standard group (016)
   */
  public MandateView remove(
      String mandateId, String groupId, long version, boolean positionsDeletionConfirmed) {
    Set<String> removedPhotos = new HashSet<>();
    MandateView view =
        mandates.changeContent(
            mandateId,
            version,
            (content, document, now) -> {
              List<PositionGroup> groups = new ArrayList<>(content.groups());
              requireNoStandardGroup(groups.remove(indexOf(groups, groupId)));
              List<Position> removed =
                  content.positions().stream().filter(p -> groupId.equals(p.groupId())).toList();
              if (!removed.isEmpty() && !positionsDeletionConfirmed) {
                throw new ValidationFailedException(
                    List.of(new FieldError("group", "CONFIRMATION_REQUIRED")));
              }
              removedPhotos.clear();
              removed.stream()
                  .map(Position::photoId)
                  .filter(Objects::nonNull)
                  .forEach(removedPhotos::add);
              List<Position> positions =
                  content.positions().stream().filter(p -> !groupId.equals(p.groupId())).toList();
              return content.withGroups(groups, positions);
            });
    if (!removedPhotos.isEmpty()) {
      photos.remove(Set.copyOf(removedPhotos));
    }
    return view;
  }

  /**
   * Requires that the building of a room exists in the mandate (016 FR-007).
   *
   * @param content the content
   * @param draft the checked input
   * @throws ValidationFailedException field {@code buildingId} with {@code UNKNOWN_BUILDING}
   */
  private static void requireBuilding(MandateContent content, GroupDraft draft) {
    String buildingId = draft.buildingId();
    if (buildingId != null
        && content.buildings().stream().noneMatch(building -> building.id().equals(buildingId))) {
      throw new ValidationFailedException(
          List.of(new FieldError("buildingId", "UNKNOWN_BUILDING")));
    }
  }

  /**
   * Rejects a name that is taken, without regard to case (research R5): under the household
   * contents only the names of the standard groups of the same building are taken, because rooms
   * may share a name (016 FR-007; the page shows the name conflict, FR-007a); under every other sum
   * the name of another group of the sum (015).
   *
   * @param groups the groups of the mandate
   * @param draft the checked input
   * @param ownId the ID of the changed group, or null when adding
   * @throws ValidationFailedException field {@code name} with {@code DUPLICATE}
   */
  private static void requireUniqueName(
      List<PositionGroup> groups, GroupDraft draft, @Nullable String ownId) {
    String name = draft.name().toLowerCase(Locale.ROOT);
    boolean household = InsuredSums.HOUSEHOLD_CONTENTS.equals(draft.insuredSum());
    boolean taken =
        groups.stream()
            .filter(group -> !group.id().equals(ownId))
            .filter(group -> group.insuredSum().equals(draft.insuredSum()))
            .filter(group -> !household || isStandardOfBuilding(group, draft.buildingId()))
            .anyMatch(group -> group.name().toLowerCase(Locale.ROOT).equals(name));
    if (taken) {
      throw new ValidationFailedException(List.of(new FieldError("name", "DUPLICATE")));
    }
  }

  /**
   * Rejects changing or removing a standard group (016 FR-003, SC-006).
   *
   * @param group the group to change or remove
   * @throws ValidationFailedException field {@code group} with {@code STANDARD_GROUP}
   */
  private static void requireNoStandardGroup(PositionGroup group) {
    if (group.kind().isStandard()) {
      throw new ValidationFailedException(List.of(new FieldError("group", "STANDARD_GROUP")));
    }
  }

  /**
   * Counts the groups that count towards the limit: all but the standard groups (016 FR-013).
   *
   * @param groups the groups of the mandate
   * @return the number
   */
  private static long ownGroups(List<PositionGroup> groups) {
    return groups.stream().filter(group -> !group.kind().isStandard()).count();
  }

  /**
   * Whether a group is a standard group of a building.
   *
   * @param group the group
   * @param buildingId the building
   * @return true for its two standard groups
   */
  private static boolean isStandardOfBuilding(PositionGroup group, @Nullable String buildingId) {
    return group.kind().isStandard() && Objects.equals(group.buildingId(), buildingId);
  }

  /**
   * Finds a group by ID.
   *
   * @param groups the groups
   * @param groupId the ID
   * @return the index
   * @throws ResourceNotAccessibleException if there is none
   */
  private static int indexOf(List<PositionGroup> groups, String groupId) {
    for (int i = 0; i < groups.size(); i++) {
      if (groups.get(i).id().equals(groupId)) {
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

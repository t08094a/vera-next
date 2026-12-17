package de.vera.next.mandate.internal;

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
          if (content.groups().size() >= PositionGroup.MAX_GROUPS) {
            throw new ValidationFailedException(List.of(new FieldError("groups", "TOO_MANY")));
          }
          requireUniqueName(content.groups(), draft, null);
          List<PositionGroup> groups = new ArrayList<>(content.groups());
          groups.add(draft.toGroup(newId(), now));
          return content.withGroups(groups, content.positions());
        });
  }

  /**
   * Changes the kind, name or sort order of a group; its sum stays.
   *
   * @param mandateId the public ID of the mandate
   * @param groupId the ID of the group
   * @param version the version the change is based on
   * @param input the unchecked group
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the group does not exist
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
          if (!old.insuredSum().equals(draft.insuredSum())) {
            throw new ValidationFailedException(List.of(new FieldError("insuredSum", "IMMUTABLE")));
          }
          requireUniqueName(groups, draft, groupId);
          groups.set(index, draft.toGroup(old.id(), old.createdAt()));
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
              groups.remove(indexOf(groups, groupId));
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
   * Rejects a name that another group of the same sum has, without regard to case (research R6).
   *
   * @param groups the groups of the mandate
   * @param draft the checked input
   * @param ownId the ID of the changed group, or null when adding
   * @throws ValidationFailedException field {@code name} with {@code DUPLICATE}
   */
  private static void requireUniqueName(
      List<PositionGroup> groups, GroupDraft draft, @Nullable String ownId) {
    String name = draft.name().toLowerCase(Locale.ROOT);
    boolean taken =
        groups.stream()
            .anyMatch(group ->
                !group.id().equals(ownId)
                    && group.insuredSum().equals(draft.insuredSum())
                    && group.name().toLowerCase(Locale.ROOT).equals(name));
    if (taken) {
      throw new ValidationFailedException(List.of(new FieldError("name", "DUPLICATE")));
    }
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

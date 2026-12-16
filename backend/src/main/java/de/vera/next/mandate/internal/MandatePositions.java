package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Creates, changes and removes the positions of an own active mandate (spec 010 FR-001 to FR-012,
 * research R3).
 *
 * <p>Each operation changes the mandate content through {@link MandateService#changeContent}, so
 * ownership, status, version, usage limit, encryption and change log are the same as for a change
 * of the mandate. The sums with positions follow from them (FR-005).
 */
@Service
public class MandatePositions {

  /** Bytes of a position ID: 128 random bits. */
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
  MandatePositions(MandateService mandates, PositionValidator validator, MandatePhotoStore photos) {
    this.mandates = mandates;
    this.validator = validator;
    this.photos = photos;
  }

  /**
   * Adds a position.
   *
   * @param mandateId the public ID of the mandate
   * @param version the version the change is based on
   * @param input the unchecked position
   * @return the mandate after the change
   */
  public MandateView add(String mandateId, long version, PositionInput input) {
    PositionDraft draft = validator.validate(input);
    requireNoSingleValue(draft.insuredSum());
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          if (content.positions().size() >= MandateContent.MAX_POSITIONS) {
            throw new ValidationFailedException(List.of(new FieldError("positions", "TOO_MANY")));
          }
          List<Position> positions = new ArrayList<>(content.positions());
          positions.add(draft.toPosition(newId(), null, now));
          return withCheckedPositions(content, positions);
        });
  }

  /**
   * Changes a position. A change of the kind that removes details needs the confirmation (FR-012).
   * A position cannot be assigned to a single value (012 FR-005); a position stored under one
   * before 012 can therefore only be moved to another sum or removed (012 FR-006).
   *
   * @param mandateId the public ID of the mandate
   * @param positionId the ID of the position
   * @param version the version the change is based on
   * @param input the unchecked position
   * @param detailsRemovalConfirmed whether the removal of the details was confirmed
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the position does not exist
   */
  public MandateView update(
      String mandateId,
      String positionId,
      long version,
      PositionInput input,
      boolean detailsRemovalConfirmed) {
    PositionDraft draft = validator.validate(input);
    requireNoSingleValue(draft.insuredSum());
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          List<Position> positions = new ArrayList<>(content.positions());
          int index = indexOf(positions, positionId);
          Position old = positions.get(index);
          if (removesDetails(old, draft) && !detailsRemovalConfirmed) {
            throw new ValidationFailedException(
                List.of(new FieldError("kind", "CONFIRMATION_REQUIRED")));
          }
          positions.set(index, draft.toPosition(old.id(), old.photoId(), old.createdAt()));
          return withCheckedPositions(content, positions);
        });
  }

  /**
   * Removes a position and its photo.
   *
   * @param mandateId the public ID of the mandate
   * @param positionId the ID of the position
   * @param version the version the change is based on
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the position does not exist
   */
  public MandateView remove(String mandateId, String positionId, long version) {
    PhotoHolder photoId = new PhotoHolder();
    MandateView view =
        mandates.changeContent(
            mandateId,
            version,
            (content, document, now) -> {
              List<Position> positions = new ArrayList<>(content.positions());
              Position removed = positions.remove(indexOf(positions, positionId));
              photoId.value = removed.photoId();
              return content.withPositions(positions);
            });
    String removedPhoto = photoId.value;
    if (removedPhoto != null) {
      photos.remove(Set.of(removedPhoto));
    }
    return view;
  }

  /**
   * Sets or removes the photo reference of a position.
   *
   * @param mandateId the public ID of the mandate
   * @param positionId the ID of the position
   * @param version the version the change is based on
   * @param photoId the new photo ID, or null to remove
   * @return the mandate after the change and the replaced photo ID, if any
   */
  PhotoChange setPhoto(
      String mandateId, String positionId, long version, @Nullable String photoId) {
    PhotoHolder replaced = new PhotoHolder();
    MandateView view =
        mandates.changeContent(
            mandateId,
            version,
            (content, document, now) -> {
              List<Position> positions = new ArrayList<>(content.positions());
              int index = indexOf(positions, positionId);
              if (photoId != null) {
                requireNoSingleValue(positions.get(index).insuredSum());
              }
              replaced.value = positions.get(index).photoId();
              positions.set(index, positions.get(index).withPhoto(photoId));
              return content.withPositions(positions);
            });
    return new PhotoChange(view, replaced.value);
  }

  /** Takes the photo ID out of a content change. */
  private static final class PhotoHolder {
    private @Nullable String value;
  }

  /**
   * Result of {@link #setPhoto}.
   *
   * @param mandate the mandate after the change
   * @param replacedPhotoId the photo that was attached before, if any
   */
  record PhotoChange(MandateView mandate, @Nullable String replacedPhotoId) {}

  /**
   * Applies the positions after checking the totals of the sums.
   *
   * @param content the stored content
   * @param positions the new positions
   * @return the new content
   * @throws ValidationFailedException with {@code SUM_TOO_LARGE} if a total exceeds the limit
   */
  private static MandateContent withCheckedPositions(
      MandateContent content, List<Position> positions) {
    if (!PositionSums.exceeding(positions).isEmpty()) {
      throw new ValidationFailedException(List.of(new FieldError("amount", "SUM_TOO_LARGE")));
    }
    return content.withPositions(positions);
  }

  /**
   * Rejects a position under a sum that is a single value (012 FR-005).
   *
   * @param insuredSum the field name of the sum
   * @throws ValidationFailedException field {@code insuredSum} with {@code SINGLE_VALUE}
   */
  static void requireNoSingleValue(String insuredSum) {
    if (InsuredSums.SINGLE_VALUES.contains(insuredSum)) {
      throw new ValidationFailedException(List.of(new FieldError("insuredSum", "SINGLE_VALUE")));
    }
  }

  /**
   * Whether a change of the kind removes details that the new kind does not have (010 FR-012, 011
   * FR-030): vehicle or machine details, or a measure when the new kind is a vehicle.
   *
   * @param old the stored position
   * @param draft the change
   * @return true if details would be removed
   */
  private static boolean removesDetails(Position old, PositionDraft draft) {
    return (old.vehicle() != null && draft.vehicle() == null)
        || (old.machine() != null && draft.machine() == null)
        || (old.measure() != null && draft.kind() == PositionKind.VEHICLE);
  }

  /**
   * Finds a position by ID.
   *
   * @param positions the positions
   * @param positionId the ID
   * @return the index
   * @throws ResourceNotAccessibleException if there is none
   */
  private static int indexOf(List<Position> positions, String positionId) {
    for (int i = 0; i < positions.size(); i++) {
      if (positions.get(i).id().equals(positionId)) {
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

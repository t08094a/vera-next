package de.vera.next.mandate.internal;

import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Photos of the positions (spec 010 FR-020 to FR-023, research R2, R4, R5).
 *
 * <p>An upload is checked and written anew before anything is stored; the photo is then stored
 * encrypted and the position refers to it with a new version of the mandate. A replaced photo is
 * removed afterwards. Only the trusted person of the mandate can upload, read or remove a photo.
 */
@Service
public class MandatePhotos {

  private final MandateService mandates;
  private final MandatePositions positions;
  private final MandatePhotoStore store;
  private final UsageLimiter limiter;
  private final TrustedPersons trustedPersons;
  private final UploadSlots slots;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mandates the mandate service
   * @param positions the positions
   * @param store the photo collection
   * @param limiter usage limits
   * @param trustedPersons check of the caller
   * @param slots limit of files checked at the same time
   * @param clock time source
   */
  MandatePhotos(
      MandateService mandates,
      MandatePositions positions,
      MandatePhotoStore store,
      UsageLimiter limiter,
      TrustedPersons trustedPersons,
      UploadSlots slots,
      Clock clock) {
    this.mandates = mandates;
    this.positions = positions;
    this.store = store;
    this.limiter = limiter;
    this.trustedPersons = trustedPersons;
    this.slots = slots;
    this.clock = clock;
  }

  /**
   * Attaches a photo to a position, replacing an existing one.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param version the version of the mandate the change is based on
   * @param upload the uploaded bytes
   * @return the mandate after the change
   * @throws ValidationFailedException field {@code photo} with {@code SIZE}, {@code FORMAT}, {@code
   *     DIMENSIONS} or {@code UNREADABLE}
   */
  public MandateView upload(String mandateId, String positionId, long version, byte[] upload) {
    MandateView mandate = mandates.findOwn(mandateId);
    if (mandate.status() != MandateStatus.ACTIVE) {
      throw new StateConflictException("ARCHIVED");
    }
    requirePosition(mandate, positionId);
    limiter.consume(trustedPersons.current(), UsageKind.PHOTO_UPLOAD);
    PhotoProcessing.Processed processed = process(upload);
    String photoId = RandomIds.next();
    store.insert(
        photoId, mandateId, positionId, mandate.document().dataKey(), processed, clock.instant());
    MandatePositions.PhotoChange change;
    try {
      change = positions.setPhoto(mandateId, positionId, version, photoId);
    } catch (RuntimeException failed) {
      store.remove(Set.of(photoId));
      throw failed;
    }
    String replaced = change.replacedPhotoId();
    if (replaced != null) {
      store.remove(Set.of(replaced));
    }
    return change.mandate();
  }

  /**
   * Removes the photo of a position.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param version the version of the mandate the change is based on
   * @return the mandate after the change
   */
  public MandateView remove(String mandateId, String positionId, long version) {
    MandatePositions.PhotoChange change = positions.setPhoto(mandateId, positionId, version, null);
    String replaced = change.replacedPhotoId();
    if (replaced != null) {
      store.remove(Set.of(replaced));
    }
    return change.mandate();
  }

  /**
   * Reads the photo of a position.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param thumbnail whether the thumbnail is wanted
   * @return the JPEG bytes
   * @throws ResourceNotAccessibleException if there is no such mandate, position or photo
   */
  public byte[] read(String mandateId, String positionId, boolean thumbnail) {
    MandateView mandate = mandates.findOwn(mandateId);
    Position position = requirePosition(mandate, positionId);
    String photoId = position.photoId();
    if (photoId == null) {
      throw new ResourceNotAccessibleException();
    }
    return store
        .read(photoId, mandateId, mandate.document().dataKey(), thumbnail)
        .orElseThrow(ResourceNotAccessibleException::new);
  }

  /**
   * Processes an upload, at most two at the same time.
   *
   * @param upload the bytes
   * @return the processed photo
   */
  private PhotoProcessing.Processed process(byte[] upload) {
    try {
      return slots.run(() -> PhotoProcessing.process(upload));
    } catch (PhotoProcessing.PhotoRejectedException rejected) {
      throw new ValidationFailedException(List.of(new FieldError("photo", rejected.code())));
    }
  }

  /**
   * Finds the position of a mandate.
   *
   * @param mandate the mandate
   * @param positionId the position ID
   * @return the position
   * @throws ResourceNotAccessibleException if there is none
   */
  private static Position requirePosition(MandateView mandate, String positionId) {
    return mandate.stored().content().positions().stream()
        .filter(position -> position.id().equals(positionId))
        .findFirst()
        .orElseThrow(ResourceNotAccessibleException::new);
  }
}

package de.vera.next.mandate.internal.web;

import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.mandate.internal.MandatePhotos;
import de.vera.next.mandate.internal.MandatePositions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the positions and their photos (contracts/openapi.yaml, tag positions; spec 010).
 *
 * <p>Only translates between HTTP and the services; they check caller, input, ownership, status,
 * version and limits. Every change answers with the whole mandate and its new version.
 */
@RestController
@RequestMapping(path = "/api/mandates/{mandateId}/positions")
class PositionController {

  private final MandatePositions positions;
  private final MandatePhotos photos;
  private final BankDirectory banks;
  private final MandateDepreciation depreciation;

  /**
   * Creates the controller.
   *
   * @param positions the positions
   * @param photos the photos
   * @param banks the bank sort code directory in use, for the answer
   * @param depreciation the depreciation plans of single items, for the answer (019)
   */
  PositionController(
      MandatePositions positions,
      MandatePhotos photos,
      ObjectProvider<BankDirectory> banks,
      MandateDepreciation depreciation) {
    this.positions = positions;
    this.photos = photos;
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
    this.depreciation = depreciation;
  }

  /**
   * Operation {@code createPosition}.
   *
   * @param mandateId the mandate
   * @param body version and position
   * @return the mandate after the change
   */
  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse create(
      @PathVariable String mandateId, @Valid @RequestBody CreatePositionRequest body) {
    return MandateResponse.of(
        positions.add(mandateId, body.version(), body.position()), banks, depreciation);
  }

  /**
   * Operation {@code updatePosition}.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param body version, position and the confirmation to remove details
   * @return the mandate after the change
   */
  @PutMapping(
      path = "/{positionId}",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse update(
      @PathVariable String mandateId,
      @PathVariable String positionId,
      @Valid @RequestBody UpdatePositionRequest body) {
    return MandateResponse.of(
        positions.update(
            mandateId,
            positionId,
            body.version(),
            body.position(),
            Boolean.TRUE.equals(body.confirmDetailsRemoval())),
        banks,
        depreciation);
  }

  /**
   * Operation {@code deletePosition}; removes the photo as well.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param version the version the change is based on
   * @return the mandate after the change
   */
  @DeleteMapping(path = "/{positionId}", produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse delete(
      @PathVariable String mandateId,
      @PathVariable String positionId,
      @RequestParam @Min(0) long version) {
    return MandateResponse.of(
        positions.remove(mandateId, positionId, version), banks, depreciation);
  }

  /**
   * Operation {@code uploadPositionPhoto}: the raw JPEG or PNG bytes, at most 10 MB.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param version the version the change is based on
   * @param image the image bytes
   * @return the mandate after the change
   */
  @PutMapping(
      path = "/{positionId}/photo",
      consumes = {MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE},
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse uploadPhoto(
      @PathVariable String mandateId,
      @PathVariable String positionId,
      @RequestParam @Min(0) long version,
      @RequestBody byte[] image) {
    return MandateResponse.of(
        photos.upload(mandateId, positionId, version, image), banks, depreciation);
  }

  /**
   * Operation {@code deletePositionPhoto}.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param version the version the change is based on
   * @return the mandate after the change
   */
  @DeleteMapping(path = "/{positionId}/photo", produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse deletePhoto(
      @PathVariable String mandateId,
      @PathVariable String positionId,
      @RequestParam @Min(0) long version) {
    return MandateResponse.of(photos.remove(mandateId, positionId, version), banks, depreciation);
  }

  /**
   * Operation {@code getPositionPhoto}: the photo as JPEG.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param size {@code FULL} (default) or {@code THUMBNAIL}
   * @return the JPEG
   */
  @GetMapping(path = "/{positionId}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
  ResponseEntity<byte[]> photo(
      @PathVariable String mandateId,
      @PathVariable String positionId,
      @RequestParam(defaultValue = "FULL") PhotoSize size) {
    byte[] jpeg = photos.read(mandateId, positionId, size == PhotoSize.THUMBNAIL);
    return ResponseEntity.ok()
        .contentType(MediaType.IMAGE_JPEG)
        .header("Content-Disposition", "inline")
        .body(jpeg);
  }

  /** Sizes of a photo. */
  enum PhotoSize {
    /** The stored image. */
    FULL,
    /** The thumbnail. */
    THUMBNAIL
  }

  /**
   * Body of {@code createPosition}.
   *
   * @param version the version of the mandate
   * @param position the position
   */
  record CreatePositionRequest(@NotNull @Min(0) Long version, @NotNull PositionInput position) {}

  /**
   * Body of {@code updatePosition}.
   *
   * @param version the version of the mandate
   * @param position the position
   * @param confirmDetailsRemoval confirms the removal of the vehicle details (FR-012)
   */
  record UpdatePositionRequest(
      @NotNull @Min(0) Long version,
      @NotNull PositionInput position,
      @Nullable Boolean confirmDetailsRemoval) {}
}

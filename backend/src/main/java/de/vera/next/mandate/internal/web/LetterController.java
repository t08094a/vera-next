package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.LetterKind;
import de.vera.next.mandate.internal.MandateLetters;
import de.vera.next.shared.ResourceNotAccessibleException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Arrays;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the letters of terminations and revocations (contracts/openapi.yaml: getLetter,
 * storeLetter, deleteLetter; 030).
 *
 * <p>Only translates between HTTP and {@link MandateLetters}, which checks caller, ownership,
 * status, version, limits and the file itself.
 */
@RestController
@RequestMapping(path = "/api/mandates/{mandateId}/terminations/{number}/letters/{kind}")
class LetterController {

  /** Largest number of a termination (contracts/openapi.yaml). */
  private static final int MAX_NUMBER = 9999;

  private final MandateLetters letters;
  private final MandateResponses responses;

  /**
   * Creates the controller.
   *
   * @param letters the letters
   * @param responses the answers with mandate
   */
  LetterController(MandateLetters letters, MandateResponses responses) {
    this.letters = letters;
    this.responses = responses;
  }

  /**
   * Operation {@code storeLetter}: the raw bytes of a PDF, JPEG or PNG, at most 10 MB. The declared
   * type only selects this endpoint; the content decides about the format.
   *
   * @param mandateId the mandate
   * @param number the number of the termination
   * @param kind {@code termination} or {@code revocation}
   * @param version the version the change is based on
   * @param confirmed the confirmation needed at an archived mandate
   * @param file the bytes
   * @return the mandate after the change
   */
  @PutMapping(
      consumes = {
        MediaType.APPLICATION_PDF_VALUE,
        MediaType.IMAGE_JPEG_VALUE,
        MediaType.IMAGE_PNG_VALUE
      },
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse store(
      @PathVariable String mandateId,
      @PathVariable @Min(1) @Max(MAX_NUMBER) int number,
      @PathVariable String kind,
      @RequestParam @Min(0) long version,
      @RequestParam(defaultValue = "false") boolean confirmed,
      @RequestBody byte[] file) {
    return responses.of(letters.store(place(mandateId, number, kind), version, confirmed, file));
  }

  /**
   * Operation {@code deleteLetter}.
   *
   * @param mandateId the mandate
   * @param number the number of the termination
   * @param kind {@code termination} or {@code revocation}
   * @param version the version the change is based on
   * @return the mandate after the change
   */
  @DeleteMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse delete(
      @PathVariable String mandateId,
      @PathVariable @Min(1) @Max(MAX_NUMBER) int number,
      @PathVariable String kind,
      @RequestParam @Min(0) long version) {
    return responses.of(letters.remove(place(mandateId, number, kind), version));
  }

  /**
   * Operation {@code getLetter}: always as attachment, so the browser never shows an uploaded file
   * inside VERA (030 FR-022, plan T-K4).
   *
   * @param mandateId the mandate
   * @param number the number of the termination
   * @param kind {@code termination} or {@code revocation}
   * @return the letter, never cached
   */
  @GetMapping
  ResponseEntity<byte[]> read(
      @PathVariable String mandateId,
      @PathVariable @Min(1) @Max(MAX_NUMBER) int number,
      @PathVariable String kind) {
    MandateLetters.LetterFile letter = letters.read(place(mandateId, number, kind));
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(letter.mediaType().value()))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(letter.fileName()).build().toString())
        .cacheControl(CacheControl.noStore())
        .body(letter.content());
  }

  /**
   * The place named by the path.
   *
   * @param mandateId the mandate
   * @param number the number of the termination
   * @param kind the kind as path segment
   * @return the place
   * @throws ResourceNotAccessibleException for an unknown kind, as for every unknown path
   */
  private static MandateLetters.Place place(String mandateId, int number, String kind) {
    LetterKind known =
        Arrays.stream(LetterKind.values())
            .filter(candidate -> candidate.path().equals(kind))
            .findFirst()
            .orElseThrow(ResourceNotAccessibleException::new);
    return new MandateLetters.Place(mandateId, number, known);
  }
}

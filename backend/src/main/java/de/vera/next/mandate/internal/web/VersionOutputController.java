package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.VersionOutputs;
import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputKind;
import de.vera.next.trustedperson.OutputProfiles;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The documents of a closed version, put together by a profile of the trusted person or one by one
 * (036 contracts/api.md, 041 contracts/api.md). {@link VersionOutputs} checks ownership and
 * checksum and records the read, exactly as for the stored document.
 */
@RestController
@RequestMapping("/api/mandates/{mandateId}/versions/{number}/output")
class VersionOutputController {

  /** Largest version number accepted in a path. */
  private static final int MAX_NUMBER = 100_000;

  private final OutputProfiles profiles;
  private final VersionOutputs outputs;

  /**
   * Creates the controller.
   *
   * @param profiles the profiles of the logged in trusted person
   * @param outputs creates the outputs
   */
  VersionOutputController(OutputProfiles profiles, VersionOutputs outputs) {
    this.profiles = profiles;
    this.outputs = outputs;
  }

  /**
   * Operation {@code getVersionOutput}. The profile is looked up first, so a profile that no longer
   * exists neither reads the mandate nor tells anything about it.
   *
   * @param mandateId the mandate
   * @param number the version number
   * @param kind the list of the profile
   * @param profile the ID of the profile
   * @return the PDF as attachment, never cached and never stored
   */
  @GetMapping(produces = MediaType.APPLICATION_PDF_VALUE)
  ResponseEntity<byte[]> output(
      @PathVariable String mandateId,
      @PathVariable @Min(1) @Max(MAX_NUMBER) int number,
      @RequestParam OutputKind kind,
      @RequestParam @Pattern(regexp = "[a-z0-9-]{1,64}") String profile) {
    return attachment(outputs.byProfile(mandateId, number, profiles.require(kind, profile)));
  }

  /**
   * Operation {@code getVersionOutputDocument}: a single document (041 FR-023).
   *
   * @param mandateId the mandate
   * @param number the version number
   * @param document the document
   * @return the PDF as attachment, never cached and never stored
   */
  @GetMapping(path = "/{document}", produces = MediaType.APPLICATION_PDF_VALUE)
  ResponseEntity<byte[]> document(
      @PathVariable String mandateId,
      @PathVariable @Min(1) @Max(MAX_NUMBER) int number,
      @PathVariable OutputDocument document) {
    return attachment(outputs.single(mandateId, number, document));
  }

  /**
   * Delivers an output.
   *
   * @param output file name and PDF
   * @return the PDF as attachment, never cached
   */
  private static ResponseEntity<byte[]> attachment(VersionOutputs.Output output) {
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(output.fileName()).build().toString())
        .cacheControl(CacheControl.noStore())
        .body(output.pdf());
  }
}

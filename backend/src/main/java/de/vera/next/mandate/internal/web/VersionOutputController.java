package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateVersions;
import de.vera.next.mandate.internal.MandateVersions.StoredPdf;
import de.vera.next.mandate.internal.document.OutputComposer;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.trustedperson.OutputKind;
import de.vera.next.trustedperson.OutputProfile;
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
 * The insurance certificate of a closed version put together by a profile of the trusted person
 * (036 contracts/api.md, FR-031). {@link MandateVersions} checks ownership and checksum and records
 * the read, exactly as for the stored document.
 */
@RestController
@RequestMapping("/api/mandates/{mandateId}/versions/{number}/output")
class VersionOutputController {

  /** Largest version number accepted in a path. */
  private static final int MAX_NUMBER = 100_000;

  private final OutputProfiles profiles;
  private final MandateVersions versions;
  private final OutputComposer composer;

  /**
   * Creates the controller.
   *
   * @param profiles the profiles of the logged in trusted person
   * @param versions the versions with their stored documents
   * @param composer puts the pages together
   */
  VersionOutputController(
      OutputProfiles profiles, MandateVersions versions, OutputComposer composer) {
    this.profiles = profiles;
    this.versions = versions;
    this.composer = composer;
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
    OutputProfile chosen = profiles.require(kind, profile);
    StoredPdf stored =
        versions.document(mandateId, number).orElseThrow(ResourceNotAccessibleException::new);
    String name =
        "Versicherungsschein-" + stored.mandateNumber() + "-V" + stored.versionNumber() + ".pdf";
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(name).build().toString())
        .cacheControl(CacheControl.noStore())
        .body(composer.compose(stored.pdf(), chosen));
  }
}

package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.HandoverCorrections;
import de.vera.next.mandate.internal.HandoverCorrections.CorrectionRange;
import de.vera.next.mandate.internal.HandoverCorrections.Entered;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for correcting the handover of policy and statutes (039 contracts/api.md). Only
 * translates between HTTP and {@link HandoverCorrections}, which checks caller, ownership, version,
 * values and limits.
 */
@RestController
@RequestMapping(
    path = "/api/mandates/{mandateId}/handover/correction",
    produces = MediaType.APPLICATION_JSON_VALUE)
class HandoverController {

  /** Form of a calendar day; the service checks whether the day exists. */
  private static final String ISO_DATE = "[0-9]{4}-[0-9]{2}-[0-9]{2}";

  /** Highest accepted number of a version, a technical limit. */
  private static final int MAX_VERSION_NUMBER = 100_000;

  private final HandoverCorrections corrections;
  private final MandateResponses responses;

  /**
   * Creates the controller.
   *
   * @param corrections the corrections
   * @param responses the answers with mandate
   */
  HandoverController(HandoverCorrections corrections, MandateResponses responses) {
    this.corrections = corrections;
    this.responses = responses;
  }

  /**
   * Operation {@code getHandoverCorrection}: the allowed days for the dialog; changes nothing.
   *
   * @param mandateId the public ID
   * @param versionNumber the version whose handover is meant (042 FR-010), 1 if missing
   * @return the allowed days, today and the length of the objection period
   */
  @GetMapping
  RangeAnswer getHandoverCorrection(
      @PathVariable String mandateId,
      @RequestParam(defaultValue = "1") @Min(1) @Max(MAX_VERSION_NUMBER) int versionNumber) {
    CorrectionRange range = corrections.range(mandateId, versionNumber);
    return new RangeAnswer(
        range.earliest(), range.latest(), range.today(), range.objectionPeriodDays());
  }

  /**
   * Operation {@code correctHandover}: corrects the date after confirmation (039 FR-001).
   *
   * @param mandateId the public ID
   * @param body version, confirmation, correct date and reason
   * @return the mandate with the correct date
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse correctHandover(
      @PathVariable String mandateId, @Valid @RequestBody Correction body) {
    return responses.of(
        corrections.correct(
            mandateId,
            body.version(),
            new Entered(
                body.versionNumber() == null ? 1 : body.versionNumber(),
                body.documentsHandedOverOn(),
                body.reason())));
  }

  /**
   * Answer of {@code getHandoverCorrection} (contracts/openapi.yaml: HandoverCorrectionRange).
   *
   * @param earliest the first allowed day
   * @param latest the last allowed day
   * @param today today in Europe/Berlin
   * @param objectionPeriodDays the days after the handover in which an objection can be recorded
   */
  record RangeAnswer(
      LocalDate earliest, LocalDate latest, LocalDate today, int objectionPeriodDays) {}

  /**
   * Body of {@code correctHandover}; the confirmation must be given explicitly (039 FR-004). A
   * missing date or reason is answered by the service at its field.
   *
   * @param version the version the correction is based on
   * @param confirmed must be {@code true}
   * @param documentsHandedOverOn the correct date as ISO date
   * @param reason the reason
   * @param versionNumber the version whose handover is meant (042 FR-010), 1 if missing
   */
  record Correction(
      @NotNull @Min(0) Long version,
      @NotNull @AssertTrue Boolean confirmed,
      @Nullable @Pattern(regexp = ISO_DATE) String documentsHandedOverOn,
      @Nullable String reason,
      @Nullable @Min(1) @Max(MAX_VERSION_NUMBER) Integer versionNumber) {}
}

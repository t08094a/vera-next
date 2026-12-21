package de.vera.next.mandate.internal.web;

import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.mandate.internal.MandateService;
import de.vera.next.mandate.internal.MandateService.Creation;
import de.vera.next.mandate.internal.MandateService.Listing;
import de.vera.next.mandate.internal.MandateStatus;
import de.vera.next.mandate.internal.TerminationRules;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the mandates (contracts/openapi.yaml, tag mandates).
 *
 * <p>Only translates between HTTP and {@link MandateService}; the service checks caller, input,
 * ownership and limits. Errors are answered by the common problem answers of module {@code web}.
 */
@RestController
@RequestMapping(path = "/api/mandates", produces = MediaType.APPLICATION_JSON_VALUE)
class MandateController {

  /** Largest page number (contracts/openapi.yaml: listMandates). */
  private static final int MAX_PAGE = 100_000;

  /** Largest page size (contracts/openapi.yaml: listMandates). */
  private static final int MAX_SIZE = 100;

  private final MandateService service;
  private final BankDirectory banks;
  private final MandateDepreciation depreciation;

  /**
   * Creates the controller.
   *
   * @param service the mandate service
   * @param banks the bank sort code directory in use, for the bank of the IBAN (007 FR-008); only
   *     the web application has one, processes without web server name no bank
   * @param depreciation the depreciation plans of single items, for the answer (019)
   */
  MandateController(
      MandateService service,
      ObjectProvider<BankDirectory> banks,
      MandateDepreciation depreciation) {
    this.service = service;
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
    this.depreciation = depreciation;
  }

  /**
   * Operation {@code createMandate}: 201 for a new mandate, 200 for a repeated submission.
   *
   * @param body ID of the form and content
   * @return the mandate
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<MandateResponse> create(@Valid @RequestBody CreateMandateRequest body) {
    Creation creation = service.create(body.creationRequestId(), body.content());
    MandateResponse response = MandateResponse.of(creation.mandate(), banks, depreciation);
    if (!creation.created()) {
      return ResponseEntity.ok(response);
    }
    return ResponseEntity.created(URI.create("/api/mandates/" + response.id())).body(response);
  }

  /**
   * Operation {@code listMandates}: own mandates by effective status, sorted by number.
   *
   * @param status {@code ACTIVE} (default) or {@code ARCHIVED}
   * @param page the page, from 0 to 100000
   * @param size the page size, from 1 to 100
   * @return the page
   */
  @GetMapping
  MandatePageResponse list(
      @RequestParam(defaultValue = "ACTIVE") ListedStatus status,
      @RequestParam(defaultValue = "0") @Min(0) @Max(MAX_PAGE) int page,
      @RequestParam(defaultValue = "50") @Min(1) @Max(MAX_SIZE) int size) {
    Listing listing = service.list(status.stored(), page, size);
    return new MandatePageResponse(
        listing.items().stream().map(MandateSummaryResponse::of).toList(),
        page,
        size,
        listing.total());
  }

  /**
   * Operation {@code getMandate}: an own mandate with all fields; otherwise 404 (FR-013).
   *
   * @param mandateId the public ID
   * @return the mandate
   */
  @GetMapping("/{mandateId}")
  MandateResponse get(@PathVariable String mandateId) {
    return MandateResponse.of(service.get(mandateId), banks, depreciation);
  }

  /**
   * Operation {@code updateMandate}: replaces all fields entered by the trusted person.
   *
   * @param mandateId the public ID
   * @param body the version the change is based on and the content
   * @return the mandate after the change
   */
  @PutMapping(path = "/{mandateId}", consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse update(
      @PathVariable String mandateId, @Valid @RequestBody UpdateMandateRequest body) {
    return MandateResponse.of(
        service.update(mandateId, body.version(), body.content(), body.positionsVatRate()),
        banks,
        depreciation);
  }

  /**
   * Operation {@code previewTermination}: end of the contract and immediate archiving; changes
   * nothing.
   *
   * @param mandateId the public ID
   * @param body kind and dates
   * @return the preview
   */
  @PostMapping(
      path = "/{mandateId}/termination/preview",
      consumes = MediaType.APPLICATION_JSON_VALUE)
  TerminationRequests.PreviewAnswer previewTermination(
      @PathVariable String mandateId, @Valid @RequestBody TerminationRequests.Preview body) {
    TerminationRules.Decision decision =
        service.previewTermination(mandateId, body.kind(), body.receivedOn(), body.endsOn());
    return new TerminationRequests.PreviewAnswer(
        decision.termination().endsOn(), decision.archivesImmediately());
  }

  /**
   * Operation {@code terminateMandate}: termination or exclusion after confirmation.
   *
   * @param mandateId the public ID
   * @param body version, confirmation, kind and dates
   * @return the mandate after the termination
   */
  @PostMapping(path = "/{mandateId}/termination", consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse terminate(
      @PathVariable String mandateId, @Valid @RequestBody TerminationRequests.Terminate body) {
    return MandateResponse.of(
        service.terminate(mandateId, body.version(), body.kind(), body.receivedOn(), body.endsOn()),
        banks,
        depreciation);
  }

  /**
   * Operation {@code revokeTermination}.
   *
   * @param mandateId the public ID
   * @param body the version
   * @return the mandate without termination
   */
  @PostMapping(
      path = "/{mandateId}/termination/revocation",
      consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse revokeTermination(
      @PathVariable String mandateId, @Valid @RequestBody TerminationRequests.Revoke body) {
    return MandateResponse.of(
        service.revokeTermination(mandateId, body.version()), banks, depreciation);
  }

  /**
   * Operation {@code deleteErroneousMandate}: deletion as mistaken creation after confirmation.
   *
   * @param mandateId the public ID
   * @param body version and confirmation
   * @return 204
   */
  @PostMapping(path = "/{mandateId}/deletion", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Void> deleteErroneous(
      @PathVariable String mandateId, @Valid @RequestBody TerminationRequests.Deletion body) {
    service.deleteErroneous(mandateId, body.version());
    return ResponseEntity.noContent().build();
  }

  /**
   * Operation {@code recordObjection}: objection after confirmation; the mandate is deleted.
   *
   * @param mandateId the public ID
   * @param body version, confirmation and receipt
   * @return 204
   */
  @PostMapping(path = "/{mandateId}/objection", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Void> recordObjection(
      @PathVariable String mandateId, @Valid @RequestBody TerminationRequests.Objection body) {
    service.recordObjection(mandateId, body.version(), body.receivedOn());
    return ResponseEntity.noContent().build();
  }

  /** Statuses a list can be asked for; deleted mandates are never listed. */
  enum ListedStatus {
    /** Active mandates, also terminated ones until their archiving. */
    ACTIVE(MandateStatus.ACTIVE),
    /** Archived mandates. */
    ARCHIVED(MandateStatus.ARCHIVED);

    private final MandateStatus stored;

    /**
     * Creates the value.
     *
     * @param stored the status of the module
     */
    ListedStatus(MandateStatus stored) {
      this.stored = stored;
    }

    /**
     * Returns the status of the module.
     *
     * @return the status
     */
    MandateStatus stored() {
      return stored;
    }
  }

  /**
   * Body of {@code createMandate}.
   *
   * @param creationRequestId ID created when the form was opened (FR-021)
   * @param content the content
   */
  record CreateMandateRequest(@NotNull UUID creationRequestId, @NotNull MandateInput content) {}

  /**
   * Body of {@code updateMandate}.
   *
   * @param version the version the change is based on (FR-026)
   * @param content the content
   * @param positionsVatRate the rate the positions are converted with when the mandate becomes
   *     VAT-deductible (spec 010 FR-030); missing keeps the amounts
   */
  record UpdateMandateRequest(
      @NotNull @Min(0) Long version,
      @NotNull MandateInput content,
      @Nullable String positionsVatRate) {}
}

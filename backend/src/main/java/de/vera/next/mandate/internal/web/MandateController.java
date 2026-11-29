package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateService;
import de.vera.next.mandate.internal.MandateService.Creation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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

  private final MandateService service;

  /**
   * Creates the controller.
   *
   * @param service the mandate service
   */
  MandateController(MandateService service) {
    this.service = service;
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
    MandateResponse response = MandateResponse.of(creation.mandate());
    if (!creation.created()) {
      return ResponseEntity.ok(response);
    }
    return ResponseEntity.created(URI.create("/api/mandates/" + response.id())).body(response);
  }

  /**
   * Body of {@code createMandate}.
   *
   * @param creationRequestId ID created when the form was opened (FR-021)
   * @param content the content
   */
  record CreateMandateRequest(@NotNull UUID creationRequestId, @NotNull MandateInput content) {}
}

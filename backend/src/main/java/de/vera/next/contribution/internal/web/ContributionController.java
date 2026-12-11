package de.vera.next.contribution.internal.web;

import de.vera.next.contribution.internal.ContributionService;
import de.vera.next.contribution.internal.ContributionService.File;
import de.vera.next.contribution.internal.ContributionService.Overview;
import de.vera.next.contribution.internal.FiscalYear;
import de.vera.next.contribution.internal.ReauthenticationRequiredException;
import de.vera.next.contribution.internal.SepaText;
import de.vera.next.contribution.internal.web.ContributionRequests.CheckedChoice;
import de.vera.next.contribution.internal.web.ContributionRequests.ChoiceInput;
import de.vera.next.contribution.internal.web.ContributionRequests.ReviewInput;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The contribution collection for holders of the role „Lastschrift“ (009 US1, US2, US5; FR-001,
 * FR-012 to FR-021). The filter chain lets only this role with both factors through ({@code
 * /api/contribution/**}); the service checks the role once more.
 */
@ConditionalOnWebApplication
@RestController
@RequestMapping("/api/contribution")
class ContributionController {

  /** Example mandate number of the remittance text. */
  private static final int EXAMPLE_NUMBER = 12345;

  /** Longest remittance text. */
  private static final int REMITTANCE_MAX = 140;

  private final ContributionService service;

  /**
   * Creates the controller.
   *
   * @param service the collection
   */
  ContributionController(ContributionService service) {
    this.service = service;
  }

  /**
   * Returns what applies today: fiscal years, rates, format versions, earlier files, creditor.
   *
   * @return 200 with the overview
   */
  @GetMapping
  ResponseEntity<Map<String, Object>> overview() {
    Overview overview = service.overview();
    FiscalYear running = overview.years().getFirst().year();
    String example =
        SepaText.of(
            overview.settings().settings().remittanceFor(running, EXAMPLE_NUMBER), REMITTANCE_MAX);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ContributionViews.overview(overview, example));
  }

  /**
   * Computes a preview with the list for invoices.
   *
   * @param input the choice
   * @return 200 with the preview; 409 with the reason if not possible
   */
  @PostMapping(path = "/preview", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Map<String, Object>> preview(@RequestBody ChoiceInput input) {
    CheckedChoice choice = ContributionRequests.check(input);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(
            ContributionViews.preview(
                service.preview(choice.fiscalYear(), choice.formatVersion(), choice.dueDate())));
  }

  /**
   * Creates the direct debit file and returns it at once; it is not stored.
   *
   * @param input the choice with the confirmation of a repeat
   * @param request the request
   * @return 200 with the XML as attachment
   */
  @PostMapping(path = "/file", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<byte[]> file(@RequestBody ChoiceInput input, HttpServletRequest request) {
    CheckedChoice choice = ContributionRequests.check(input);
    File file =
        service.create(
            choice.fiscalYear(),
            choice.formatVersion(),
            choice.dueDate(),
            choice.confirmRepeat(),
            request);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .contentType(MediaType.APPLICATION_XML)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(file.fileName()).build().toString())
        .header("X-Vera-Checksum", file.run().sha256())
        .body(file.xml().getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Confirms that the holder checked changed creditor details (009 FR-007).
   *
   * @param input the creditor version seen
   * @return 204; 409 {@code STALE_VERSION} if it changed again
   */
  @PostMapping(path = "/creditor-review", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Void> review(@RequestBody ReviewInput input) {
    service.confirmCreditor(ContributionRequests.check(input));
    return ResponseEntity.noContent().build();
  }

  /**
   * Answers a missing renewed login.
   *
   * @param refused the refusal
   * @return 403 {@code REAUTHENTICATION_REQUIRED}
   */
  @ExceptionHandler(ReauthenticationRequiredException.class)
  ResponseEntity<Map<String, Object>> reauthenticationRequired(
      ReauthenticationRequiredException refused) {
    return ContributionProblems.reauthenticationRequired();
  }
}

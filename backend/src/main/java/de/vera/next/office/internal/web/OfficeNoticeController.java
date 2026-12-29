package de.vera.next.office.internal.web;

import de.vera.next.mandate.ReportedCertificate;
import de.vera.next.office.internal.NoticeFilter;
import de.vera.next.office.internal.NoticeView;
import de.vera.next.office.internal.OfficeNotices;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the notices (046 contracts/api.md), only for the roles of the office. Only
 * translates between HTTP and {@link OfficeNotices}, which checks role, values, state and limits.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(path = "/api/office/notices", produces = MediaType.APPLICATION_JSON_VALUE)
class OfficeNoticeController {

  /**
   * Longest text accepted at all; a technical limit above the 2,000 characters of a query, whose
   * excess the service answers at the field.
   */
  private static final int MAX_RAW_TEXT = 8000;

  private final OfficeNotices notices;

  /**
   * Creates the controller.
   *
   * @param notices the notices
   */
  OfficeNoticeController(OfficeNotices notices) {
    this.notices = notices;
  }

  /**
   * Operation {@code listOfficeNotices}.
   *
   * @param status open or completed ones
   * @param page the page, starting at 0
   * @return the page
   */
  @GetMapping
  NoticeView.Page listOfficeNotices(
      @RequestParam(defaultValue = "OPEN") NoticeFilter status,
      @RequestParam(defaultValue = "0") int page) {
    return notices.list(status, page);
  }

  /**
   * Operation {@code countOfficeNotices}: the number in the menu.
   *
   * @return the number of new notices
   */
  @GetMapping("/count")
  Count countOfficeNotices() {
    return new Count(notices.countNew());
  }

  /**
   * Operation {@code getOfficeNotice}; opening marks a new notice as seen for a Geschäftsführer.
   *
   * @param noticeId the notice
   * @return the notice with changes, termination and queries
   */
  @GetMapping("/{noticeId}")
  NoticeView.Details getOfficeNotice(@PathVariable String noticeId) {
    return notices.open(noticeId);
  }

  /**
   * Operation {@code completeOfficeNotice}.
   *
   * @param noticeId the notice
   * @return its progress
   */
  @PostMapping("/{noticeId}/completion")
  NoticeView.Progress completeOfficeNotice(@PathVariable String noticeId) {
    return notices.complete(noticeId);
  }

  /**
   * Operation {@code reopenOfficeNotice}.
   *
   * @param noticeId the notice
   * @return its progress
   */
  @DeleteMapping("/{noticeId}/completion")
  NoticeView.Progress reopenOfficeNotice(@PathVariable String noticeId) {
    return notices.reopen(noticeId);
  }

  /**
   * Operation {@code askOfficeQuery}.
   *
   * @param noticeId the notice
   * @param body the text
   * @return the progress of the notice
   */
  @PostMapping(path = "/{noticeId}/queries", consumes = MediaType.APPLICATION_JSON_VALUE)
  NoticeView.Progress askOfficeQuery(
      @PathVariable String noticeId, @Valid @RequestBody QueryText body) {
    return notices.ask(noticeId, body.text());
  }

  /**
   * Operation {@code getOfficeCertificate}.
   *
   * @param noticeId the notice
   * @return the certificate page as attachment, never cached
   */
  @GetMapping(path = "/{noticeId}/certificate", produces = MediaType.APPLICATION_PDF_VALUE)
  ResponseEntity<byte[]> getOfficeCertificate(@PathVariable String noticeId) {
    ReportedCertificate certificate = notices.certificate(noticeId);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(certificate.fileName()).build().toString())
        .cacheControl(CacheControl.noStore())
        .body(certificate.pdf());
  }

  /**
   * Operation {@code getOfficeSignedCertificate}: always as attachment, so the browser never shows
   * an uploaded file inside VERA (044 FR-011).
   *
   * @param noticeId the notice
   * @param documentId the document
   * @return the file as stored, never cached
   */
  @GetMapping(path = "/{noticeId}/signed-certificates/{documentId}", produces = MediaType.ALL_VALUE)
  ResponseEntity<byte[]> getOfficeSignedCertificate(
      @PathVariable String noticeId, @PathVariable String documentId) {
    OfficeNotices.SignedFile signed = notices.signedCertificate(noticeId, documentId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(signed.file().mediaType()))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(signed.name()).build().toString())
        .cacheControl(CacheControl.noStore())
        .body(signed.file().content());
  }

  /**
   * Answer of {@code countOfficeNotices} (contracts/openapi.yaml: OfficeNoticeCount).
   *
   * @param newItems the number of new notices
   */
  record Count(long newItems) {}

  /**
   * Body of {@code askOfficeQuery}; a missing text is answered by the service at its field.
   *
   * @param text the text of the query
   */
  record QueryText(@Nullable @Size(max = MAX_RAW_TEXT) String text) {

    /**
     * Hides the text.
     *
     * @return the name only
     */
    @Override
    public String toString() {
      return "QueryText[redacted]";
    }
  }
}

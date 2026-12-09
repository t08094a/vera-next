package de.vera.next.export.internal;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the export (contracts/openapi.yaml, tag export; 005 US1, US3). Every answer has
 * {@code Cache-Control: no-store}; the password appears only in the answer of {@code POST}.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/exports")
class ExportController {

  private static final CacheControl NO_STORE = CacheControl.noStore();

  private static final MediaType ZIP = MediaType.parseMediaType("application/zip");

  private final ExportService exports;
  private final Clock clock;

  /**
   * Creates the controller.
   *
   * @param exports the service
   * @param clock time source
   */
  ExportController(ExportService exports, Clock clock) {
    this.exports = exports;
    this.clock = clock;
  }

  /**
   * The own exports.
   *
   * @return the exports, newest first
   */
  @GetMapping
  ResponseEntity<List<Map<String, Object>>> list() {
    Instant now = clock.instant();
    List<Map<String, Object>> views =
        exports.list(Requester.current().id()).stream().map(e -> view(e, now)).toList();
    return ResponseEntity.ok().cacheControl(NO_STORE).body(views);
  }

  /**
   * Requests an export.
   *
   * @param input the body
   * @param request the request
   * @return 202 with the export and the password
   */
  @PostMapping
  ResponseEntity<Map<String, Object>> request(
      @RequestBody ExportInput input, HttpServletRequest request) {
    Requester requester = Requester.current();
    ExportService.Accepted accepted =
        exports.request(requester.id(), requester.name(), input, request);
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("export", view(accepted.export(), clock.instant()));
    body.put("password", accepted.password());
    return ResponseEntity.status(HttpStatus.ACCEPTED).cacheControl(NO_STORE).body(body);
  }

  /**
   * Whether the full export is offered.
   *
   * @return the options
   */
  @GetMapping("/options")
  ResponseEntity<Map<String, Object>> options() {
    return ResponseEntity.ok()
        .cacheControl(NO_STORE)
        .body(Map.of("fullExportEnabled", exports.fullEnabled()));
  }

  /**
   * The trusted persons for the scope of one person.
   *
   * @return account ID and user name
   */
  @GetMapping("/trusted-persons")
  ResponseEntity<List<Map<String, Object>>> trustedPersons() {
    List<Map<String, Object>> persons =
        exports.trustedPersons().stream()
            .map(account ->
                Map.<String, Object>of(
                    "accountId", account.id().value().toString(),
                    "username", account.username()))
            .toList();
    return ResponseEntity.ok().cacheControl(NO_STORE).body(persons);
  }

  /**
   * The state of an own export.
   *
   * @param exportId the export
   * @return the export
   */
  @GetMapping("/{exportId}")
  ResponseEntity<Map<String, Object>> get(@PathVariable String exportId) {
    Document export = exports.get(Requester.current().id(), exportId);
    return ResponseEntity.ok().cacheControl(NO_STORE).body(view(export, clock.instant()));
  }

  /**
   * The encrypted file of an own export.
   *
   * @param exportId the export
   * @return the ZIP archive
   */
  @GetMapping("/{exportId}/file")
  ResponseEntity<Resource> download(@PathVariable String exportId) {
    ExportService.Download download = exports.download(Requester.current().id(), exportId);
    return ResponseEntity.ok()
        .cacheControl(NO_STORE)
        .contentType(ZIP)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(download.fileName()).build().toString())
        .body(new FileSystemResource(download.file()));
  }

  /**
   * Answers a refusal with its own code.
   *
   * @param refused the refusal
   * @return the problem
   */
  @ExceptionHandler(ExportService.Refused.class)
  ResponseEntity<Map<String, Object>> refused(ExportService.Refused refused) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", refused.status().value());
    body.put("code", refused.code());
    String correlationId = CorrelationIds.current();
    if (correlationId != null) {
      body.put("correlationId", correlationId);
    }
    return ResponseEntity.status(refused.status())
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(body);
  }

  /**
   * The view of an export (contracts/openapi.yaml: Export); never password or contents. A ready
   * export after its end shows as expired even before the cleanup ran.
   *
   * @param export the stored export
   * @param now the current time
   * @return the view
   */
  static Map<String, Object> view(Document export, Instant now) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", export.get("_id", UUID.class).toString());
    view.put("kind", export.getString("kind"));
    Document scope = export.get("scope", Document.class);
    Map<String, Object> scopeView = new LinkedHashMap<>();
    scopeView.put("type", scope.getString("type"));
    for (String key : List.of("username", "from", "to")) {
      if (scope.getString(key) != null) {
        scopeView.put(key, scope.getString(key));
      }
    }
    view.put("scope", scopeView);
    String status = export.getString("status");
    Date expiresAt = export.getDate("expiresAt");
    if (ExportCollections.READY.equals(status)
        && expiresAt != null
        && !expiresAt.toInstant().isAfter(now)) {
      status = ExportCollections.EXPIRED;
    }
    view.put("status", status);
    view.put("requestedAt", export.getDate("requestedAt").toInstant().toString());
    putInstant(view, "finishedAt", export.getDate("finishedAt"));
    putInstant(view, "expiresAt", expiresAt);
    Document counts = export.get("counts", Document.class);
    if (counts != null) {
      view.put(
          "counts",
          Map.of(
              "mandates", counts.getInteger("mandates"),
              "history", counts.getInteger("history"),
              "insuredSumTotal", counts.getString("insuredSumTotal")));
    }
    if (export.getString("sha256") != null) {
      view.put("sha256", export.getString("sha256"));
    }
    return view;
  }

  /**
   * Adds a time if present.
   *
   * @param view the view
   * @param name the name
   * @param date the time, or null
   */
  private static void putInstant(Map<String, Object> view, String name, @Nullable Date date) {
    if (date != null) {
      view.put(name, date.toInstant().toString());
    }
  }

  /**
   * The person of the current request.
   *
   * @param id the account
   * @param name the user name
   */
  record Requester(UserId id, String name) {

    /**
     * Returns the person of the current request.
     *
     * @return the person
     * @throws AccessDeniedException without an authenticated account
     */
    static Requester current() {
      Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
      if (authentication == null
          || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
        throw new AccessDeniedException("no account");
      }
      return new Requester(user.id(), authentication.getName());
    }
  }
}

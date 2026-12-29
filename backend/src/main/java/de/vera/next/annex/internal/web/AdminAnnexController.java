package de.vera.next.annex.internal.web;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.internal.AnnexSamples;
import de.vera.next.annex.internal.AnnexText;
import de.vera.next.annex.internal.AnnexTextValidation;
import de.vera.next.annex.internal.AnnexTexts;
import de.vera.next.annex.internal.ReauthenticationRequiredException;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Maintenance of the texts of the annexes (041 US1; contracts/api.md). The filter chain lets only
 * administrators with both factors through ({@code /api/admin/**}, FR-010); publishing checks role
 * and renewed login once more.
 */
@RestController
@RequestMapping("/api/admin/annexes")
class AdminAnnexController {

  /** Largest version number accepted in a path. */
  private static final int MAX_NUMBER = 100_000;

  private final AnnexTexts texts;
  private final AnnexSamples samples;

  /**
   * Creates the controller.
   *
   * @param texts reading and publishing
   * @param samples samples with invented details
   */
  AdminAnnexController(AnnexTexts texts, AnnexSamples samples) {
    this.texts = texts;
    this.samples = samples;
  }

  /**
   * The input of a publication.
   *
   * @param version the number of the version read before, 0 without
   * @param text the text
   */
  record PublicationInput(@Nullable Long version, @Nullable String text) {}

  /**
   * The input of a sample.
   *
   * @param text the text
   */
  record SampleInput(@Nullable String text) {}

  /**
   * Operation {@code getAnnexTexts}: all annexes, also those without text.
   *
   * @return the states in the order of {@link AnnexKind}
   */
  @GetMapping
  Map<String, Object> all() {
    return Map.of(
        "annexes",
        Arrays.stream(AnnexKind.values())
            .map(texts::state)
            .map(AdminAnnexController::view)
            .toList());
  }

  /**
   * Operation {@code getAnnexTextVersion}.
   *
   * @param kind the annex
   * @param number the number
   * @return the version with its text
   */
  @GetMapping("/{kind}/versions/{number}")
  Map<String, Object> version(
      @PathVariable AnnexKind kind, @PathVariable @Min(1) @Max(MAX_NUMBER) int number) {
    return view(texts.version(kind, number).orElseThrow(ResourceNotAccessibleException::new));
  }

  /**
   * Operation {@code publishAnnexText}.
   *
   * @param kind the annex
   * @param input version and text
   * @param request the request, for the renewed login
   * @return the state afterwards
   */
  @PostMapping(path = "/{kind}/versions", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, @Nullable Object> publish(
      @PathVariable AnnexKind kind,
      @RequestBody PublicationInput input,
      HttpServletRequest request) {
    String text = AnnexTextValidation.forPublishing(input.version(), input.text());
    return view(texts.publish(kind, text, Objects.requireNonNull(input.version()), request));
  }

  /**
   * Operation {@code createAnnexSample}; nothing is stored.
   *
   * @param kind the annex
   * @param input the text
   * @return the PDF as attachment, never cached
   */
  @PostMapping(
      path = "/{kind}/sample",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_PDF_VALUE)
  ResponseEntity<byte[]> sample(@PathVariable AnnexKind kind, @RequestBody SampleInput input) {
    String text = AnnexTextValidation.text(input.text());
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename("Probedokument-" + kind.fileName() + ".pdf")
                .build()
                .toString())
        .cacheControl(CacheControl.noStore())
        .body(samples.create(kind, text));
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
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", HttpStatus.FORBIDDEN.value());
    body.put("code", "REAUTHENTICATION_REQUIRED");
    String correlationId = CorrelationIds.current();
    if (correlationId != null) {
      body.put("correlationId", correlationId);
    }
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(body);
  }

  /**
   * The state of an annex as in the contract.
   *
   * @param state the state
   * @return the fields; {@code current} is {@code null} without text
   */
  private static Map<String, @Nullable Object> view(AnnexTexts.State state) {
    Map<String, @Nullable Object> view = new LinkedHashMap<>();
    AnnexText current = state.current();
    view.put("kind", state.kind());
    view.put("current", current == null ? null : view(current));
    view.put(
        "versions",
        state.versions().stream()
            .map(
                version -> Map.of("number", version.number(), "publishedAt", version.publishedAt()))
            .toList());
    return view;
  }

  /**
   * A version as in the contract.
   *
   * @param text the version
   * @return the fields
   */
  private static Map<String, Object> view(AnnexText text) {
    return Map.of("number", text.number(), "publishedAt", text.publishedAt(), "text", text.text());
  }
}

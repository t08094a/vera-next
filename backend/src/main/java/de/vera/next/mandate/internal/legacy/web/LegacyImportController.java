package de.vera.next.mandate.internal.legacy.web;

import de.vera.next.mandate.internal.TrustedPersons;
import de.vera.next.mandate.internal.legacy.LegacyImportService;
import de.vera.next.mandate.internal.legacy.LegacyImportService.Action;
import de.vera.next.mandate.internal.legacy.LegacyImportService.Assignment;
import de.vera.next.mandate.internal.legacy.LegacyImportService.Decision;
import de.vera.next.mandate.internal.legacy.LegacyImportService.Preview;
import de.vera.next.mandate.internal.legacy.LegacyImportService.PreviewEntry;
import de.vera.next.mandate.internal.legacy.LegacyImportService.Result;
import de.vera.next.mandate.internal.legacy.LegacyMandate.Message;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Preview and import of files of the old system for trusted persons (024 contracts/api.md). The
 * file comes as multipart part {@code file}, decisions and entered numbers as JSON parts. Errors
 * name codes and fields only, never contents.
 */
@RestController
@RequestMapping(path = "/api/legacy-import", produces = MediaType.APPLICATION_JSON_VALUE)
class LegacyImportController {

  private static final String HEX = "0123456789abcdef";
  private static final int SHA256_HEX = 64;
  private static final int EARLIEST_YEAR = 1900;
  private static final int LATEST_YEAR = 2100;

  private final LegacyImportService service;
  private final TrustedPersons trustedPersons;

  /**
   * Creates the controller.
   *
   * @param service the import
   * @param trustedPersons the logged in trusted person
   */
  LegacyImportController(LegacyImportService service, TrustedPersons trustedPersons) {
    this.service = service;
    this.trustedPersons = trustedPersons;
  }

  /**
   * Whether the import is available (024 FR-001).
   *
   * @return {@code enabled}
   */
  @GetMapping("/status")
  Map<String, Object> status() {
    trustedPersons.current();
    return Map.of("enabled", service.enabled());
  }

  /**
   * Shows what the upload would take over; stores nothing (024 FR-003).
   *
   * @param file the package or single file
   * @param assignments numbers entered for files without valid number, optional
   * @return the preview
   */
  @PostMapping(path = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  Map<String, Object> preview(
      @RequestPart("file") MultipartFile file,
      @RequestPart(name = "assignments", required = false)
          @Nullable List<AssignmentInput> assignments) {
    trustedPersons.current();
    List<Assignment> checked = new ArrayList<>();
    if (assignments != null) {
      for (AssignmentInput input : assignments) {
        checked.add(input.checked());
      }
    }
    Preview preview = service.preview(bytes(file), name(file), checked);
    List<Map<String, Object>> entries = new ArrayList<>();
    preview.entries().forEach(entry -> entries.add(view(entry)));
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("entries", entries);
    body.put("skipped", preview.skipped());
    return body;
  }

  /**
   * Takes over the chosen files (024 FR-005, FR-007, FR-010).
   *
   * @param file the same file as in the preview
   * @param decisions one decision per file
   * @return the result per file
   */
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  Map<String, Object> importFiles(
      @RequestPart("file") MultipartFile file,
      @RequestPart("decisions") List<DecisionInput> decisions) {
    trustedPersons.current();
    List<Decision> checked = new ArrayList<>();
    for (int i = 0; i < decisions.size(); i++) {
      checked.add(decisions.get(i).checked(i));
    }
    List<Map<String, Object>> results = new ArrayList<>();
    for (Result result : service.importFiles(bytes(file), name(file), checked)) {
      Map<String, Object> view = new LinkedHashMap<>();
      view.put("entryId", result.entryId());
      view.put("outcome", result.outcome().name());
      if (result.mandateId() != null) {
        view.put("mandateId", result.mandateId());
      }
      view.put("errors", messages(result.errors()));
      results.add(view);
    }
    return Map.of("results", results);
  }

  /**
   * The bytes of the uploaded part, held in memory.
   *
   * @param file the part
   * @return the bytes
   */
  private static byte[] bytes(MultipartFile file) {
    try {
      return file.getBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * The name of the uploaded file, only for the preview.
   *
   * @param file the part
   * @return the name, or „Datei“
   */
  private static String name(MultipartFile file) {
    String name = file.getOriginalFilename();
    return name == null || name.isBlank() ? "Datei" : name;
  }

  /**
   * The answer of one file of the preview.
   *
   * @param entry the file
   * @return the view
   */
  private static Map<String, Object> view(PreviewEntry entry) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("entryId", entry.entryId());
    view.put("entryName", entry.entryName());
    view.put("status", entry.status().name());
    view.put("needsMandateNumber", entry.needsMandateNumber());
    view.put("needsValidFrom", entry.needsValidFrom());
    view.put("mandateNumber", entry.mandateNumber());
    view.put("policyholderName", entry.policyholderName());
    view.put("totalSumNew", amount(entry.totalSumNew()));
    view.put("lastPrintTotal", amount(entry.lastPrintTotal()));
    view.put("validFrom", entry.validFrom() == null ? null : entry.validFrom().toString());
    view.put("positionCount", entry.positionCount());
    view.put("notes", messages(entry.notes()));
    view.put("errors", messages(entry.errors()));
    return view;
  }

  /**
   * An amount with two decimal places.
   *
   * @param amount the amount
   * @return the text, or {@code null}
   */
  private static @Nullable String amount(@Nullable BigDecimal amount) {
    return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  /**
   * Hints or errors of the answer.
   *
   * @param messages the messages
   * @return the views
   */
  private static List<Map<String, Object>> messages(List<Message> messages) {
    List<Map<String, Object>> views = new ArrayList<>();
    for (Message message : messages) {
      Map<String, Object> view = new LinkedHashMap<>();
      view.put("code", message.code());
      if (message.detail() != null) {
        view.put("detail", message.detail());
      }
      views.add(view);
    }
    return views;
  }

  /**
   * Whether a value is a SHA-256 in hexadecimal.
   *
   * @param value the value
   * @return {@code true} for 64 lower-case hexadecimal digits
   */
  private static boolean validEntryId(@Nullable String value) {
    return value != null
        && value.length() == SHA256_HEX
        && value.chars().allMatch(c -> HEX.indexOf(c) >= 0);
  }

  /**
   * An entered number (024 contracts/api.md: assignments).
   *
   * @param entryId the file
   * @param mandateNumber the number
   */
  record AssignmentInput(@Nullable String entryId, @Nullable Integer mandateNumber) {

    /**
     * Checks the input.
     *
     * @return the entered number
     */
    Assignment checked() {
      Integer number = mandateNumber;
      if (!validEntryId(entryId) || number == null) {
        throw new ValidationFailedException(List.of(new FieldError("assignments", "FORMAT")));
      }
      return new Assignment(java.util.Objects.requireNonNull(entryId), number);
    }
  }

  /**
   * A decision (024 data-model.md: LegacyDecision).
   *
   * @param entryId the file
   * @param action {@code IMPORT}, {@code SKIP} or {@code REPLACE}
   * @param validFrom „gültig ab“ as ISO date
   * @param mandateNumber the assigned number
   * @param newNumber whether VERA gives a new number
   */
  record DecisionInput(
      @Nullable String entryId,
      @Nullable String action,
      @Nullable String validFrom,
      @Nullable Integer mandateNumber,
      @Nullable Boolean newNumber) {

    /**
     * Checks the input.
     *
     * @param index the place in the list, for the field of an error
     * @return the decision
     */
    Decision checked(int index) {
      String field = "decisions[" + index + "]";
      List<FieldError> errors = new ArrayList<>();
      if (!validEntryId(entryId)) {
        errors.add(new FieldError(field + ".entryId", "FORMAT"));
      }
      Action chosen = null;
      for (Action candidate : Action.values()) {
        if (candidate.name().equals(action)) {
          chosen = candidate;
        }
      }
      if (chosen == null) {
        errors.add(new FieldError(field + ".action", "FORMAT"));
      }
      LocalDate date = null;
      if (validFrom != null) {
        try {
          date = LocalDate.parse(validFrom);
          if (date.getYear() < EARLIEST_YEAR || date.getYear() > LATEST_YEAR) {
            errors.add(new FieldError(field + ".validFrom", "DATE_RANGE"));
          }
        } catch (DateTimeException e) {
          errors.add(new FieldError(field + ".validFrom", "FORMAT"));
        }
      }
      if (!errors.isEmpty() || chosen == null || entryId == null) {
        throw new ValidationFailedException(errors);
      }
      return new Decision(entryId, chosen, date, mandateNumber, Boolean.TRUE.equals(newNumber));
    }
  }
}

package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.internal.FaqEntry;
import de.vera.next.organisation.internal.FaqInput;
import de.vera.next.organisation.internal.FaqService;
import de.vera.next.organisation.internal.FaqService.StoredFaq;
import de.vera.next.organisation.internal.FaqValidation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The frequently asked questions (038 contracts/api.md). The filter chain of {@code identity} lets
 * only trusted persons read below {@code /api/organisation} and only administrators below {@code
 * /api/admin} (plan T-F2).
 */
@RestController
class FaqController {

  private final FaqService service;

  /**
   * Creates the controller.
   *
   * @param service the questions
   */
  FaqController(FaqService service) {
    this.service = service;
  }

  /**
   * Returns the questions for trusted persons, without author or time of the last change.
   *
   * @return 200 with the entries in the order of the administrators
   */
  @GetMapping("/api/organisation/faq")
  Map<String, Object> entries() {
    return Map.of("entries", service.current().entries());
  }

  /**
   * Returns the questions for the administration.
   *
   * @return 200 with entries, version and last change
   */
  @GetMapping("/api/admin/organisation/faq")
  Map<String, Object> read() {
    return view(service.current());
  }

  /**
   * Replaces the questions, with renewed login.
   *
   * @param input all entries with the version read before
   * @param request the request, for the renewed login
   * @return 200 with the stored questions
   */
  @PutMapping(path = "/api/admin/organisation/faq", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> change(@RequestBody FaqInput input, HttpServletRequest request) {
    List<FaqEntry> entries = FaqValidation.forChange(input);
    return view(service.change(entries, Objects.requireNonNull(input.version()), request));
  }

  /**
   * The view of the administration (AdminFaq).
   *
   * @param stored the stored questions
   * @return the view; without last change while the shipped questions apply
   */
  private static Map<String, Object> view(StoredFaq stored) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("entries", stored.entries());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }
}

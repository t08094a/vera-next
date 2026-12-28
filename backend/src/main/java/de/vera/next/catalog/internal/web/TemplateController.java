package de.vera.next.catalog.internal.web;

import de.vera.next.catalog.internal.TemplateStore;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The catalog for trusted persons (037 US1, FR-005, FR-012). The filter chain lets only trusted
 * persons with both factors through ({@code /api/**}). Withdrawn templates are included with a
 * mark, so that a position can name the title of its origin (FR-010).
 */
@RestController
class TemplateController {

  private final TemplateStore store;

  /**
   * Creates the controller.
   *
   * @param store the templates
   */
  TemplateController(TemplateStore store) {
    this.store = store;
  }

  /**
   * Returns the whole catalog.
   *
   * @return the templates by sum, group and title
   */
  @GetMapping("/api/position-templates")
  Map<String, Object> templates() {
    return Map.of("templates", store.all().stream().map(TemplateViews::template).toList());
  }
}

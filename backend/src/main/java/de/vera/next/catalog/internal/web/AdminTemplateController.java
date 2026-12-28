package de.vera.next.catalog.internal.web;

import de.vera.next.catalog.internal.StoredTemplate;
import de.vera.next.catalog.internal.TemplateAdministration;
import de.vera.next.catalog.internal.TemplateHistory;
import de.vera.next.catalog.internal.TemplateStore;
import de.vera.next.mandate.TemplateProperties;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administration of the catalog (037 US2, US3; contracts/api.md). The filter chain lets only
 * administrators with both factors through ({@code /api/admin/**}, FR-012); the service checks the
 * role again and every input.
 */
@RestController
@RequestMapping("/api/admin/position-templates")
class AdminTemplateController {

  private final TemplateAdministration administration;
  private final TemplateStore store;
  private final TemplateHistory history;

  /**
   * Creates the controller.
   *
   * @param administration the changes
   * @param store the templates
   * @param history the history of changes
   */
  AdminTemplateController(
      TemplateAdministration administration, TemplateStore store, TemplateHistory history) {
    this.administration = administration;
    this.store = store;
    this.history = history;
  }

  /**
   * Returns the whole catalog with versions.
   *
   * @return the templates and whether the list of the old system is complete
   */
  @GetMapping
  Map<String, Object> templates() {
    List<StoredTemplate> templates = store.all();
    return Map.of(
        "templates",
        templates.stream().map(TemplateViews::adminTemplate).toList(),
        "legacyListComplete",
        administration.legacyListComplete(templates));
  }

  /**
   * Creates a template.
   *
   * @param input the unchecked properties
   * @return 201 with the template
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  Map<String, Object> create(@RequestBody TemplateProperties input) {
    return TemplateViews.adminTemplate(administration.create(input));
  }

  /**
   * Changes a template.
   *
   * @param id the ID
   * @param input the unchecked properties with the version
   * @return the template
   */
  @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> change(@PathVariable String id, @RequestBody TemplateRequests.Change input) {
    return TemplateViews.adminTemplate(
        administration.change(id, input.version(), input.properties()));
  }

  /**
   * Withdraws a template.
   *
   * @param id the ID
   * @param input the version
   * @return the template
   */
  @PostMapping(path = "/{id}/withdrawal", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> withdraw(
      @PathVariable String id, @RequestBody TemplateRequests.Version input) {
    return TemplateViews.adminTemplate(administration.withdraw(id, input.version()));
  }

  /**
   * Offers a withdrawn template again.
   *
   * @param id the ID
   * @param input the version
   * @return the template
   */
  @PostMapping(path = "/{id}/restoration", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> restore(
      @PathVariable String id, @RequestBody TemplateRequests.Version input) {
    return TemplateViews.adminTemplate(administration.restore(id, input.version()));
  }

  /**
   * Adopts the missing templates of the old system (US3).
   *
   * @return the number of new templates
   */
  @PostMapping("/legacy-list")
  Map<String, Object> adoptLegacyList() {
    return Map.of("added", administration.adoptLegacyList());
  }

  /**
   * Lists the change history.
   *
   * @return the newest entries
   */
  @GetMapping("/history")
  List<Map<String, @Nullable Object>> history() {
    return history.newest();
  }
}

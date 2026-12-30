package de.vera.next.catalog.internal.web;

import de.vera.next.catalog.internal.OtherPositions;
import de.vera.next.mandate.TemplateProperties;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Evaluation and assignment of positions without a template (048 US3, US4, contracts/api.md). The
 * filter chain lets only Geschäftsführer and administrators with both factors through; the service
 * checks it again and every input.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/office/other-positions")
class OtherPositionsController {

  private final OtherPositions positions;

  /**
   * Creates the controller.
   *
   * @param positions evaluation and assignment
   */
  OtherPositionsController(OtherPositions positions) {
    this.positions = positions;
  }

  /**
   * Rows to assign to a template that exists or is created; every value is unchecked.
   *
   * @param rows the rows
   * @param templateId the template
   * @param template the properties of a new template
   */
  record Assignment(
      @Nullable List<OtherPositions.@Nullable RowKey> rows,
      @Nullable String templateId,
      @Nullable TemplateProperties template) {}

  /**
   * A row whose assignments are removed; every value is unchecked.
   *
   * @param row the row
   * @param templateId its template
   */
  record Removal(OtherPositions.@Nullable RowKey row, @Nullable String templateId) {}

  /**
   * Operation {@code evaluateOtherPositions}.
   *
   * @param assigned whether to show the assigned positions instead of the free ones
   * @return the rows
   */
  @GetMapping
  OtherPositions.Evaluation evaluate(@RequestParam(defaultValue = "false") boolean assigned) {
    return positions.evaluate(assigned);
  }

  /**
   * Operation {@code assignOtherPositions}.
   *
   * @param input rows and template
   * @return the number of positions assigned
   */
  @PostMapping(path = "/assignments", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Integer> assign(@RequestBody Assignment input) {
    return Map.of("assigned", positions.assign(input.rows(), input.templateId(), input.template()));
  }

  /**
   * Operation {@code removeAssignments}.
   *
   * @param input the row with its template
   * @return the number of assignments removed
   */
  @PostMapping(path = "/assignment-removals", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Integer> remove(@RequestBody Removal input) {
    return Map.of("removed", positions.removeAssignments(input.row(), input.templateId()));
  }
}

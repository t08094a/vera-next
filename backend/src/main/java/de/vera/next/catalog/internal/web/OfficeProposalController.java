package de.vera.next.catalog.internal.web;

import de.vera.next.catalog.internal.ProposalDecisions;
import de.vera.next.mandate.TemplateProperties;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Decisions on proposals (048 US2, contracts/api.md). The filter chain lets only Geschäftsführer
 * and administrators with both factors through; the service checks it again and every input.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/office/position-proposals")
class OfficeProposalController {

  private final ProposalDecisions decisions;

  /**
   * Creates the controller.
   *
   * @param decisions the decisions
   */
  OfficeProposalController(ProposalDecisions decisions) {
    this.decisions = decisions;
  }

  /**
   * The template a proposal is merged with.
   *
   * @param templateId the unchecked ID
   */
  record Merge(@Nullable String templateId) {}

  /**
   * The reason of a rejection.
   *
   * @param reason the unchecked reason
   */
  record Rejection(@Nullable String reason) {

    /**
     * Hides the reason.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Rejection[redacted]";
    }
  }

  /**
   * Operation {@code listProposals}.
   *
   * @param status open or decided ones
   * @param page the page, from 0
   * @return the page
   */
  @GetMapping
  ProposalDecisions.Page list(
      @RequestParam ProposalDecisions.Filter status, @RequestParam(defaultValue = "0") int page) {
    return decisions.list(status, page);
  }

  /**
   * Operation {@code countOpenProposals}: the number in the menu.
   *
   * @return the number of open proposals
   */
  @GetMapping("/count")
  Map<String, Long> count() {
    return Map.of("open", decisions.countOpen());
  }

  /**
   * Operation {@code listAssignableTemplates}.
   *
   * @return the valid templates
   */
  @GetMapping("/templates")
  Map<String, List<Map<String, Object>>> templates() {
    return Map.of(
        "templates",
        decisions.assignableTemplates().stream().map(TemplateViews::template).toList());
  }

  /**
   * Operation {@code acceptProposal}.
   *
   * @param id the proposal
   * @param input the unchecked properties of the new template
   * @return the decided proposal
   */
  @PostMapping(path = "/{id}/acceptance", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> accept(@PathVariable String id, @RequestBody TemplateProperties input) {
    return decisions.accept(id, input);
  }

  /**
   * Operation {@code mergeProposal}.
   *
   * @param id the proposal
   * @param input the template
   * @return the decided proposal
   */
  @PostMapping(path = "/{id}/merge", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> merge(@PathVariable String id, @RequestBody Merge input) {
    return decisions.merge(id, input.templateId());
  }

  /**
   * Operation {@code rejectProposal}.
   *
   * @param id the proposal
   * @param input the reason
   * @return the decided proposal
   */
  @PostMapping(path = "/{id}/rejection", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> reject(@PathVariable String id, @RequestBody Rejection input) {
    return decisions.reject(id, input.reason());
  }
}

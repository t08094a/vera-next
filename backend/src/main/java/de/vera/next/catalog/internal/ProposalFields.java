package de.vera.next.catalog.internal;

import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** The fields of a proposal that may be shown (048 contracts/api.md); missing ones are left out. */
final class ProposalFields {

  /** Not instantiable. */
  private ProposalFields() {}

  /**
   * What everybody who may see the proposal sees: neither mandate nor position, nor who decided.
   *
   * @param proposal the proposal
   * @param titles template ID to title
   * @return the fields for the answer
   */
  static Map<String, Object> of(Proposal proposal, Map<String, String> titles) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", proposal.id());
    TemplateFields.of(proposal.properties()).forEach((field, value) -> put(view, field, value));
    view.put("status", proposal.status().name());
    view.put("proposedAt", proposal.proposedAt().toString());
    Proposal.Decision decision = proposal.decision();
    if (decision != null) {
      view.put("decidedAt", decision.at().toString());
      put(view, "reason", decision.reason());
      if (decision.templateId() != null) {
        put(view, "templateTitle", titles.get(decision.templateId()));
      }
    }
    return view;
  }

  /**
   * Adds a value unless it is missing.
   *
   * @param view the fields
   * @param field the field
   * @param value the value, or {@code null}
   */
  private static void put(Map<String, Object> view, String field, @Nullable String value) {
    if (value != null) {
      view.put(field, value);
    }
  }
}

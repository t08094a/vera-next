package de.vera.next.catalog.internal;

import de.vera.next.mandate.PositionTemplates;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Tells {@code mandate} which templates exist and how they are called (037 FR-009, FR-010, FR-017);
 * no other property. Also which template a position was assigned to later and whether it is
 * proposed (048 FR-003, FR-019). Reads the catalog on every call, so a change applies at once.
 */
@ConditionalOnWebApplication
@Component
class TemplateDirectory implements PositionTemplates {

  private final TemplateStore store;
  private final AssignmentStore assignments;
  private final ProposalStore proposals;

  /**
   * Creates the directory.
   *
   * @param store the templates
   * @param assignments the positions assigned later (048)
   * @param proposals the proposals (048)
   */
  TemplateDirectory(TemplateStore store, AssignmentStore assignments, ProposalStore proposals) {
    this.store = store;
    this.assignments = assignments;
    this.proposals = proposals;
  }

  @Override
  public boolean exists(String templateId) {
    return store.find(templateId).isPresent();
  }

  @Override
  public Map<String, String> idsByLegacyArticle(Set<String> articleIds) {
    return store.idsByLegacyArticle(articleIds);
  }

  @Override
  public Map<String, String> titles(Set<String> templateIds) {
    return store.titles(templateIds);
  }

  @Override
  public Map<String, String> assigned(Set<String> positionIds) {
    return assignments.of(positionIds);
  }

  @Override
  public boolean proposed(String positionId) {
    return proposals.isOpen(positionId);
  }
}

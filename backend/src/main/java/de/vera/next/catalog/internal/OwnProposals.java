package de.vera.next.catalog.internal;

import de.vera.next.shared.RandomIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UserId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * What trusted persons see of their proposals (048 FR-004, FR-011): never those of others, and
 * never who decided.
 */
@Service
public class OwnProposals {

  /** Most proposals in one answer. */
  static final int MAX_PROPOSALS = 200;

  private final ProposalStore proposals;
  private final TemplateStore templates;

  /**
   * Creates the service.
   *
   * @param proposals the proposals
   * @param templates the titles of the templates
   */
  OwnProposals(ProposalStore proposals, TemplateStore templates) {
    this.proposals = proposals;
    this.templates = templates;
  }

  /**
   * Lists the own proposals.
   *
   * @return the newest first, at most {@value #MAX_PROPOSALS}
   */
  public List<Map<String, Object>> list() {
    List<Proposal> own = proposals.own(Author.trustedPerson().id(), MAX_PROPOSALS);
    Map<String, String> titles = titles(templates, own);
    return own.stream().map(proposal -> ProposalFields.of(proposal, titles)).toList();
  }

  /**
   * Counts the decisions not seen yet.
   *
   * @return the number
   */
  public long countUnseen() {
    return proposals.countUnseen(Author.trustedPerson().id());
  }

  /** Marks the decisions as seen. */
  public void markSeen() {
    proposals.markSeen(Author.trustedPerson().id());
  }

  /**
   * Withdraws an open proposal; the position stays.
   *
   * @param id the ID
   * @throws ResourceNotAccessibleException if it does not exist or belongs to somebody else
   * @throws StateConflictException {@code PROPOSAL_DECIDED}
   */
  public void withdraw(String id) {
    UserId owner = Author.trustedPerson().id();
    if (!RandomIds.wellFormed(id)) {
      throw new ResourceNotAccessibleException();
    }
    if (proposals.removeOpen(id, owner)) {
      return;
    }
    if (proposals.find(id).filter(found -> found.proposedBy().equals(owner)).isEmpty()) {
      throw new ResourceNotAccessibleException();
    }
    throw new StateConflictException(ProposalDecisions.PROPOSAL_DECIDED);
  }

  /**
   * Reads the current titles of the templates of decided proposals.
   *
   * @param templates the templates
   * @param proposals the proposals
   * @return template ID to title
   */
  static Map<String, String> titles(TemplateStore templates, List<Proposal> proposals) {
    return templates.titles(
        proposals.stream()
            .map(OwnProposals::templateId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet()));
  }

  /**
   * The template of a proposal.
   *
   * @param proposal the proposal
   * @return its ID, or {@code null} while open and after a rejection
   */
  private static @Nullable String templateId(Proposal proposal) {
    return proposal.decision() == null ? null : proposal.decision().templateId();
  }
}

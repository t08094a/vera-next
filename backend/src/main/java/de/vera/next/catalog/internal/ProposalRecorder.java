package de.vera.next.catalog.internal;

import de.vera.next.mandate.PositionProposed;
import de.vera.next.shared.RandomIds;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * Stores a proposal in the transaction that stores its position (048 FR-001, FR-003; research R2).
 * Every refusal here keeps the position from being stored too.
 */
@Component
@ConditionalOnWebApplication
class ProposalRecorder {

  /** Conflict code for a second open proposal of a position. */
  private static final String ALREADY_PROPOSED = "ALREADY_PROPOSED";

  private final ProposalStore proposals;
  private final AssignmentStore assignments;
  private final UsageLimiter limiter;

  /**
   * Creates the component.
   *
   * @param proposals the proposals
   * @param assignments the assigned positions
   * @param limiter the daily limit
   */
  ProposalRecorder(ProposalStore proposals, AssignmentStore assignments, UsageLimiter limiter) {
    this.proposals = proposals;
    this.assignments = assignments;
    this.limiter = limiter;
  }

  /**
   * Stores a proposal.
   *
   * @param proposed the event
   * @throws StateConflictException {@code ALREADY_PROPOSED} or {@code ALREADY_ASSIGNED}
   */
  @EventListener
  void on(PositionProposed proposed) {
    if (!assignments.of(List.of(proposed.positionId())).isEmpty()) {
      throw new StateConflictException("ALREADY_ASSIGNED");
    }
    if (proposals.isOpen(proposed.positionId())) {
      throw new StateConflictException(ALREADY_PROPOSED);
    }
    limiter.consume(proposed.proposedBy(), UsageKind.TEMPLATE_PROPOSAL);
    try {
      proposals.insert(
          new Proposal(
              RandomIds.create(),
              proposed.template(),
              proposed.proposedBy(),
              proposed.proposedAt(),
              proposed.mandateId(),
              proposed.positionId(),
              ProposalStatus.OPEN,
              null));
    } catch (DuplicateKeyException atTheSameTime) {
      throw new StateConflictException(ALREADY_PROPOSED);
    }
  }
}

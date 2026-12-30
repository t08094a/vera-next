package de.vera.next.catalog.internal.web;

import de.vera.next.catalog.internal.OwnProposals;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The own proposals of a trusted person (048 US1, contracts/api.md). The filter chain lets only
 * trusted persons with both factors through ({@code /api/**}); the service checks it again.
 */
@RestController
@RequestMapping("/api/position-proposals")
class OwnProposalController {

  private final OwnProposals proposals;

  /**
   * Creates the controller.
   *
   * @param proposals the own proposals
   */
  OwnProposalController(OwnProposals proposals) {
    this.proposals = proposals;
  }

  /**
   * Operation {@code listOwnProposals}.
   *
   * @return the proposals, newest first
   */
  @GetMapping
  Map<String, List<Map<String, Object>>> list() {
    return Map.of("proposals", proposals.list());
  }

  /**
   * Operation {@code countUnseenProposals}.
   *
   * @return the number of decisions not seen yet
   */
  @GetMapping("/unseen-count")
  Map<String, Long> countUnseen() {
    return Map.of("unseen", proposals.countUnseen());
  }

  /** Operation {@code markProposalsSeen}. */
  @PostMapping("/seen")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void markSeen() {
    proposals.markSeen();
  }

  /**
   * Operation {@code withdrawProposal}.
   *
   * @param id the proposal
   */
  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void withdraw(@PathVariable String id) {
    proposals.withdraw(id);
  }
}

package de.vera.next.catalog.internal;

import de.vera.next.mandate.FreePositions;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Removes the assignments of positions whose mandate was reduced or deleted (048 FR-026, research
 * R9). The assignment of a position removed from a living mandate stays, because discarding the
 * open version can bring the position back.
 */
@Component
@ConditionalOnWebApplication
class AssignmentCleanup {

  private static final Logger LOG = LoggerFactory.getLogger(AssignmentCleanup.class);

  private final AssignmentStore assignments;
  private final FreePositions positions;

  /**
   * Creates the run.
   *
   * @param assignments the assignments
   * @param positions tells which mandates still have positions
   */
  AssignmentCleanup(AssignmentStore assignments, FreePositions positions) {
    this.assignments = assignments;
    this.positions = positions;
  }

  /** Runs every night. */
  @Scheduled(cron = "0 35 4 * * *", zone = "Europe/Berlin")
  void nightly() {
    run();
  }

  /**
   * Removes the assignments without a mandate.
   *
   * @return the number removed
   */
  long run() {
    List<String> mandates = assignments.mandates();
    Set<String> kept = positions.kept(mandates);
    List<String> ended = mandates.stream().filter(mandate -> !kept.contains(mandate)).toList();
    long removed = ended.isEmpty() ? 0 : assignments.removeMandates(ended);
    if (removed > 0) {
      LOG.info("Removed {} assignments of ended mandates", removed);
    }
    return removed;
  }
}

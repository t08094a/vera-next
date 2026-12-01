package de.vera.next.maintenance;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.SessionTermination;
import de.vera.next.mandate.MandateKeyMaintenance;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The maintenance procedures of the operator (FR-046, FR-055).
 *
 * <p>Each procedure is recorded as security event without user; the technical log names only
 * numbers. A failure to record makes the procedure fail visibly, so it is noticed.
 */
@Component
public class MaintenanceOperations {

  private static final Logger LOG = LoggerFactory.getLogger(MaintenanceOperations.class);

  private final SessionTermination sessions;
  private final MandateKeyMaintenance keys;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the operations.
   *
   * @param sessions ending of sessions
   * @param keys re-encryption of mandates
   * @param events security events
   * @param clock time source
   */
  MaintenanceOperations(
      SessionTermination sessions,
      MandateKeyMaintenance keys,
      SecurityEventLog events,
      Clock clock) {
    this.sessions = sessions;
    this.keys = keys;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Runs a command.
   *
   * @param command the command
   * @return a summary without content for the operator
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the procedure cannot be
   *     recorded
   */
  public String run(MaintenanceCommand command) {
    return switch (command.kind()) {
      case SESSIONS_OF_USER -> {
        String user = command.user() == null ? "" : command.user();
        int ended = sessions.terminateFor(user);
        record(SecurityEventType.SESSIONS_TERMINATED);
        LOG.info("maintenance_sessions_ended scope=user count={}", ended);
        yield "Beendete Sitzungen: " + ended;
      }
      case ALL_SESSIONS -> {
        int ended = sessions.terminateAll();
        record(SecurityEventType.SESSIONS_TERMINATED);
        LOG.info("maintenance_sessions_ended scope=all count={}", ended);
        yield "Beendete Sitzungen: " + ended;
      }
      case REENCRYPT -> {
        MandateKeyMaintenance.Report report = keys.reencryptAll();
        record(SecurityEventType.KEY_MAINTENANCE_PERFORMED);
        LOG.info(
            "maintenance_reencrypted mandates={} changeLogEntries={} skipped={}",
            report.mandates(),
            report.changeLogEntries(),
            report.skipped());
        yield "Neu verschlüsselt: "
            + report.mandates()
            + " Mandate, "
            + report.changeLogEntries()
            + " Protokolleinträge; übersprungen (bitte wiederholen): "
            + report.skipped();
      }
    };
  }

  /**
   * Records a procedure as security event of the operator.
   *
   * @param type the event type
   */
  private void record(SecurityEventType type) {
    events.record(new SecurityEvent(clock.instant(), type, null, null, null, List.of(), null));
  }
}

package de.vera.next.maintenance;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.AccountAdministration;
import de.vera.next.identity.AccountProvisioning;
import de.vera.next.identity.AccountRole;
import de.vera.next.identity.SessionTermination;
import de.vera.next.identity.SetupCodes;
import de.vera.next.mandate.MandateKeyMaintenance;
import de.vera.next.question.QuestionKeyMaintenance;
import de.vera.next.trustedperson.TrustedPersonKeyMaintenance;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The maintenance procedures of the operator (FR-046, FR-055; 002 FR-023, FR-026; 003 FR-014).
 *
 * <p>Each procedure is recorded as security event without user; the technical log names only
 * numbers. A failure to record makes the procedure fail visibly, so it is noticed.
 */
@Component
public class MaintenanceOperations {

  private static final Logger LOG = LoggerFactory.getLogger(MaintenanceOperations.class);

  private final SessionTermination sessions;
  private final MandateKeyMaintenance keys;
  private final TrustedPersonKeyMaintenance detailKeys;
  private final QuestionKeyMaintenance questionKeys;
  private final SetupCodes setupCodes;
  private final AccountProvisioning provisioning;
  private final AccountAdministration administration;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the operations.
   *
   * @param sessions ending of sessions
   * @param keys re-encryption of mandates
   * @param detailKeys re-encryption of the details of trusted persons (023)
   * @param questionKeys re-encryption of the questions to the office (050)
   * @param setupCodes setup codes for the first administrator (002)
   * @param provisioning roles as emergency path (002)
   * @param administration locks and resets of accounts (003)
   * @param events security events
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // one collaborator per kind of procedure
  MaintenanceOperations(
      SessionTermination sessions,
      MandateKeyMaintenance keys,
      TrustedPersonKeyMaintenance detailKeys,
      QuestionKeyMaintenance questionKeys,
      SetupCodes setupCodes,
      AccountProvisioning provisioning,
      AccountAdministration administration,
      SecurityEventLog events,
      Clock clock) {
    this.sessions = sessions;
    this.keys = keys;
    this.detailKeys = detailKeys;
    this.questionKeys = questionKeys;
    this.setupCodes = setupCodes;
    this.provisioning = provisioning;
    this.administration = administration;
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
      case REENCRYPT -> reencrypt();
      case SETUP_CODE -> {
        // The value is only in the answer printed on the console of the tool, never logged.
        String code = setupCodes.create();
        LOG.info("maintenance_setup_code_created");
        yield "Einrichtungscode (24 Stunden gültig, wird nur jetzt angezeigt): " + code;
      }
      case ADMIN_GRANT -> {
        provisioning.grantRole(user(command), AccountRole.ADMINISTRATOR);
        LOG.info("maintenance_role_granted role=ADMINISTRATOR");
        yield "Rolle Administrator vergeben.";
      }
      case ADMIN_REVOKE -> {
        provisioning.revokeRole(user(command), AccountRole.ADMINISTRATOR);
        LOG.info("maintenance_role_revoked role=ADMINISTRATOR");
        yield "Rolle Administrator entzogen.";
      }
      case LOCK -> lock(command);
      case RESET_CODE -> resetCode(command);
      case UNLOCK -> unlock(command);
    };
  }

  /**
   * Encrypts everything with new data keys after a compromised key (FR-055).
   *
   * @return the summary
   */
  private String reencrypt() {
    MandateKeyMaintenance.Report report = keys.reencryptAll();
    TrustedPersonKeyMaintenance.Report details = detailKeys.reencryptAll();
    QuestionKeyMaintenance.Report questions = questionKeys.reencryptAll();
    record(SecurityEventType.KEY_MAINTENANCE_PERFORMED);
    LOG.info(
        "maintenance_reencrypted mandates={} changeLogEntries={} drafts={} skipped={} details={}"
            + " detailsSkipped={} questions={} questionsSkipped={}",
        report.mandates(),
        report.changeLogEntries(),
        report.drafts(),
        report.skipped(),
        details.reencrypted(),
        details.skipped(),
        questions.reencrypted(),
        questions.skipped());
    return "Neu verschlüsselt: "
        + report.mandates()
        + " Mandate, "
        + report.changeLogEntries()
        + " Protokolleinträge, "
        + report.drafts()
        + " Entwürfe, "
        + details.reencrypted()
        + " Angaben von Vertrauenspersonen, "
        + questions.reencrypted()
        + " Fragen an die Geschäftsstelle; übersprungen (bitte wiederholen): "
        + (report.skipped() + details.skipped() + questions.skipped());
  }

  /**
   * Creates a reset code as the operator (003 FR-014, research R12). The value is only in the
   * answer printed on the console of the tool, never logged.
   *
   * @param command the command
   * @return the summary with the code
   * @throws IllegalStateException if no approved account has the user name
   */
  private String resetCode(MaintenanceCommand command) {
    AccountAdministration.ResetCodeResult result = administration.createResetCode(user(command));
    LOG.info("maintenance_reset_code created={}", result.created());
    if (!result.created()) {
      throw new IllegalStateException("Kein freigeschaltetes Konto mit dieser Kennung.");
    }
    return "Rücksetzcode (gültig bis "
        + result.expiresAt()
        + ", wird nur jetzt angezeigt; zusammen mit der Benutzerkennung persönlich oder"
        + " telefonisch übergeben): "
        + result.code();
  }

  /**
   * Ends the lock of an account as the operator (003 FR-009, FR-014).
   *
   * @param command the command
   * @return the summary
   * @throws IllegalStateException with the reason if nothing was unlocked
   */
  private String unlock(MaintenanceCommand command) {
    AccountAdministration.UnlockResult result = administration.unlock(user(command));
    LOG.info("maintenance_unlock result={}", result);
    return switch (result) {
      case UNLOCKED ->
          "Konto entsperrt; die Person sieht bei der nächsten Anmeldung einen Hinweis.";
      case NOT_FOUND ->
          throw new IllegalStateException("Kein freigeschaltetes Konto mit dieser Kennung.");
      case NOT_LOCKED -> throw new IllegalStateException("Das Konto ist nicht gesperrt.");
    };
  }

  /**
   * Locks an account as the operator (003 FR-014, research R12).
   *
   * @param command the command with note and confirmation
   * @return the summary
   * @throws IllegalStateException with the reason if nothing was locked
   */
  private String lock(MaintenanceCommand command) {
    String note = command.note() == null ? "" : command.note();
    AccountAdministration.LockResult result =
        administration.lock(user(command), note, command.confirmLastAdministrator());
    LOG.info("maintenance_lock result={}", result);
    return switch (result) {
      case LOCKED -> "Konto gesperrt; Sitzungen beendet, bekannte Geräte vergessen.";
      case NOT_FOUND ->
          throw new IllegalStateException("Kein freigeschaltetes Konto mit dieser Kennung.");
      case ALREADY_LOCKED -> throw new IllegalStateException("Das Konto ist bereits gesperrt.");
      case LAST_ADMINISTRATOR ->
          throw new IllegalStateException(
              "Letzter handlungsfähiger Administrator: nur mit --confirm-last-administrator.");
    };
  }

  /**
   * Returns the user name of a command with {@code --user}.
   *
   * @param command the command
   * @return the user name
   */
  private static String user(MaintenanceCommand command) {
    return command.user() == null ? "" : command.user();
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

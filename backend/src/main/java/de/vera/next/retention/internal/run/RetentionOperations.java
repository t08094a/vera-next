package de.vera.next.retention.internal.run;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.retention.internal.GuardedTransactions;
import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.retention.internal.RestoreState;
import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionCommand;
import de.vera.next.retention.internal.RetentionEvents;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.TreeMap;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * The procedures behind the commands of the retention process (004 contracts/modules.md).
 *
 * <p>The overview for the operator contains numbers, times and constants only: no mandate numbers,
 * no notes of holds and no contents (spec 004 FR-009, FR-017, SC-004). There is no command that
 * sets a hold or approves a run (FR-005a, FR-011a). {@code restored} marks the database as restored
 * from a backup before the web application starts (FR-016, research R12).
 */
@Component
@ConditionalOnProperty(name = RetentionCommand.PROCESS, havingValue = "true")
class RetentionOperations {

  /** Age after which an open approval is pointed out to the operator (FR-005a). */
  private static final long APPROVAL_REMINDER_DAYS = 7;

  private final RetentionRun run;
  private final RunRecorder recorder;
  private final RetentionApprovals approvals;
  private final RestoreState restoreState;
  private final RetentionEvents events;
  private final HoldGuard guard;
  private final GuardedTransactions transactions;
  private final MongoTemplate mongo;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param run the retention run
   * @param recorder the records of the runs
   * @param approvals the approvals
   * @param restoreState the state after a restore
   * @param events the security events
   * @param guard the guard
   * @param transactionManager the MongoDB transaction manager
   * @param mongo database access
   * @param clock time source
   */
  @SuppressWarnings("ParameterNumber") // the commands bring the parts of the run together
  RetentionOperations(
      RetentionRun run,
      RunRecorder recorder,
      RetentionApprovals approvals,
      RestoreState restoreState,
      RetentionEvents events,
      HoldGuard guard,
      PlatformTransactionManager transactionManager,
      MongoTemplate mongo,
      Clock clock) {
    this.run = run;
    this.recorder = recorder;
    this.approvals = approvals;
    this.restoreState = restoreState;
    this.events = events;
    this.guard = guard;
    this.transactions = new GuardedTransactions(transactionManager);
    this.mongo = mongo;
    this.clock = clock;
  }

  /**
   * Runs one command.
   *
   * @param kind the command
   * @return the outcome with a summary without mandate numbers, notes or contents
   */
  Outcome run(RetentionCommand.Kind kind) {
    return switch (kind) {
      case RUN -> {
        RunResult result = run.execute();
        yield new Outcome(result.outcome() != RunResult.Outcome.FAILED, summary(result));
      }
      case STATUS -> new Outcome(true, status());
      case RESTORED -> new Outcome(true, restored());
    };
  }

  /**
   * Marks the database as restored: until the holds are confirmed and the due deletions are done,
   * the web application gives out no mandates (FR-016).
   *
   * @return the text for the operator
   */
  private String restored() {
    Instant now = clock.instant();
    // With the guard, so a run working at this moment sees the restore before its next deletion.
    transactions.execute(() -> {
      guard.touch();
      restoreState.start(now);
      return Boolean.TRUE;
    });
    events.operator(SecurityEventType.RETENTION_RESTORE_STARTED);
    return "Wiederherstellung seit "
        + now
        + " vermerkt. Mandate sind gesperrt, bis ein Administrator die Löschsperren bestätigt"
        + " und ein Löschlauf die fälligen Löschungen ausgeführt hat.";
  }

  /**
   * Summary of one run.
   *
   * @param result the result
   * @return the text
   */
  private static String summary(RunResult result) {
    return "Löschlauf: "
        + result.outcome()
        + "; vollständig gelöscht "
        + result.erased()
        + ", nicht pflichtige Angaben gelöscht "
        + result.reduced()
        + ", eingeschränkt "
        + result.restricted()
        + ", Reste entfernt "
        + result.residuesErased()
        + ", Löschnachweise entfernt "
        + result.recordsExpired()
        + ", Sperren aufgehoben "
        + result.holdsLifted()
        + ", wegen Löschsperre zurückgestellt "
        + result.deferredByHold()
        + ", ausstehende Einschränkungen "
        + result.pendingRestrictions()
        + (result.errorCode() == null ? "" : ", Fehler " + result.errorCode());
  }

  /**
   * The overview of the operator (FR-009).
   *
   * @return the text
   */
  private String status() {
    Instant now = clock.instant();
    StringBuilder text = new StringBuilder();
    Document last = recorder.last();
    if (last == null) {
      text.append("Letzter Lauf: keiner\n");
    } else {
      Document counts = last.get("counts", new Document());
      text.append("Letzter Lauf: ")
          .append(last.getDate("startedAt").toInstant())
          .append(", Ergebnis ")
          .append(last.getString("outcome"))
          .append('\n')
          .append("Vollständig gelöscht: ")
          .append(counts.get("erased"))
          .append(", nicht pflichtige Angaben gelöscht: ")
          .append(counts.get("reduced"))
          .append(", eingeschränkt: ")
          .append(counts.get("restricted"))
          .append(", Reste entfernt: ")
          .append(counts.get("residuesErased"))
          .append('\n')
          .append("Wegen Löschsperre zurückgestellt: ")
          .append(last.get("deferredByHold"))
          .append(", ausstehende Einschränkungen: ")
          .append(last.get("pendingRestrictions"))
          .append('\n');
      String error = last.getString("errorCode");
      if (error != null) {
        text.append("Fehler: ").append(error).append('\n');
      }
    }
    Instant successful = recorder.lastSuccessful();
    text.append("Letzter erfolgreicher Lauf: ")
        .append(successful == null ? "keiner" : successful.toString())
        .append('\n');
    Duration open = approvals.openSince(now);
    text.append("Offene Freigabe: ")
        .append(open == null ? "keine" : "seit " + open.toDays() + " Tagen")
        .append(
            open != null && open.toDays() > APPROVAL_REMINDER_DAYS ? " (länger als 7 Tage)" : "")
        .append('\n');
    appendHolds(text, now);
    text.append("Wiederherstellung: ").append(restore(restoreState.current()));
    return text.toString();
  }

  /**
   * The state of a restore for the overview.
   *
   * @param restore the restore, or null
   * @return the text
   */
  private static String restore(RestoreState.@Nullable Restore restore) {
    if (restore == null) {
      return "keine";
    }
    return "läuft seit "
        + restore.startedAt()
        + ", Löschsperren bestätigt: "
        + (restore.confirmed() ? "ja" : "nein");
  }

  /**
   * Adds the holds without mandate numbers and notes: instance hold, number of single holds per
   * kind of reason, age of the oldest, requested liftings (FR-009).
   *
   * @param text the overview
   * @param now the time
   */
  private void appendHolds(StringBuilder text, Instant now) {
    boolean instance = false;
    int lifts = 0;
    Instant oldest = null;
    Map<String, Integer> byReason = new TreeMap<>();
    for (Document hold : mongo.find(new Query(), Document.class, RetentionCollections.HOLDS)) {
      if (RetentionCollections.INSTANCE_HOLD.equals(hold.getString("_id"))) {
        instance = true;
      } else {
        String reason = hold.getString("reasonKind");
        byReason.merge(reason == null ? "UNBEKANNT" : reason, 1, Integer::sum);
      }
      if (hold.containsKey("liftRequestedAt")) {
        lifts++;
      }
      Date setAt = hold.getDate("setAt");
      if (setAt != null && (oldest == null || setAt.toInstant().isBefore(oldest))) {
        oldest = setAt.toInstant();
      }
    }
    text.append("Löschsperre für die Instanz: ")
        .append(instance ? "ja" : "nein")
        .append('\n')
        .append("Einzelne Löschsperren: ")
        .append(byReason.isEmpty() ? "keine" : byReason.toString())
        .append('\n')
        .append("Älteste Löschsperre: ")
        .append(
            oldest == null ? "keine" : "seit " + Duration.between(oldest, now).toDays() + " Tagen")
        .append(", angesetzte Aufhebungen: ")
        .append(lifts)
        .append('\n');
  }

  /**
   * Outcome of a command.
   *
   * @param successful whether the command succeeded
   * @param summary the text for the operator
   */
  record Outcome(boolean successful, String summary) {}
}

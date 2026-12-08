package de.vera.next.retention.internal.run;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.DueMandate;
import de.vera.next.mandate.DueRule;
import de.vera.next.mandate.MandateRetention;
import de.vera.next.retention.internal.GuardedTransactions;
import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.retention.internal.RestoreState;
import de.vera.next.retention.internal.RetentionCommand;
import de.vera.next.retention.internal.RetentionEvents;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * One retention run (spec 004 FR-005, FR-005a, FR-006, FR-008, FR-012; research R3 to R13).
 *
 * <p>Selects the due mandates without contents, leaves out those under a hold, asks for an approval
 * for the first run and for more than 100 mandates, and executes each due rule in its own
 * transaction together with the guard, a fresh check of the holds and the deletion record. A
 * failure leaves the work done so far; the next run continues.
 *
 * <p>After a restore and until an administrator has confirmed the holds, the run executes only
 * restrictions: no deletion, no lifting of a hold and no expiry of deletion records (FR-016,
 * research R12). After the confirmation it catches up and ends the restore as soon as no due
 * deletion without hold is left.
 */
@Component
@ConditionalOnProperty(name = RetentionCommand.PROCESS, havingValue = "true")
class RetentionRun {

  private static final Logger LOG = LoggerFactory.getLogger(RetentionRun.class);

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** More due mandates than this need an approval (FR-005a). */
  static final int APPROVAL_THRESHOLD = 100;

  /** Mandates between two pauses (research R16). */
  private static final int BATCH = 100;

  /** Longest detail value of a security event. */
  private static final int MAX_CODE_LENGTH = 40;

  private final MandateRetention mandates;
  private final HoldGuard guard;
  private final DeletionRecords records;
  private final RetentionApprovals approvals;
  private final Observations observations;
  private final HoldLifts lifts;
  private final RestoreState restoreState;
  private final RunRecorder recorder;
  private final RetentionEvents events;
  private final GuardedTransactions transactions;
  private final Clock clock;
  private final Duration pause;
  private final boolean restrictionEnabled;

  /**
   * Creates the run.
   *
   * @param mandates retention of mandates
   * @param guard the guard and the holds
   * @param records the deletion records
   * @param approvals the approvals
   * @param observations what only the run knows
   * @param lifts the liftings of holds
   * @param restoreState the state after a restore
   * @param recorder the records of the runs
   * @param events the security events
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   * @param pause pause after each group of 100 mandates
   * @param restrictionEnabled whether restrictions are executed (FR-010a; only with the export)
   */
  @SuppressWarnings("ParameterNumber") // the run brings the parts of the module together
  RetentionRun(
      MandateRetention mandates,
      HoldGuard guard,
      DeletionRecords records,
      RetentionApprovals approvals,
      Observations observations,
      HoldLifts lifts,
      RestoreState restoreState,
      RunRecorder recorder,
      RetentionEvents events,
      PlatformTransactionManager transactionManager,
      Clock clock,
      @Value("${vera.retention.pause:PT0.2S}") Duration pause,
      @Value("${vera.retention.restriction-enabled:false}") boolean restrictionEnabled) {
    this.mandates = mandates;
    this.guard = guard;
    this.records = records;
    this.approvals = approvals;
    this.observations = observations;
    this.lifts = lifts;
    this.restoreState = restoreState;
    this.recorder = recorder;
    this.events = events;
    this.transactions = new GuardedTransactions(transactionManager);
    this.clock = clock;
    this.pause = pause;
    this.restrictionEnabled = restrictionEnabled;
  }

  /**
   * Runs once and records the result.
   *
   * @return the result
   */
  RunResult execute() {
    Instant started = clock.instant();
    LocalDate today = LocalDate.ofInstant(started, BERLIN);
    Tally tally = new Tally();
    RunResult.Outcome outcome;
    String errorCode = null;
    try {
      if (restrictionEnabled && observations.restrictionEnabledAt() == null) {
        observations.restrictionEnabled(started);
        events.system(SecurityEventType.RETENTION_RESTRICTION_ENABLED, Map.of());
      }
      RestoreState.Restore restore = restoreState.current();
      boolean suspended = suspends(restore);
      if (!suspended) {
        tally.holdsLifted = lifts.apply(started);
      }
      outcome = processMandates(today, started, tally, suspended);
      // A restore marked while the run worked stops the rest as well (FR-016).
      suspended = suspended || suspends(restoreState.current());
      if (suspended) {
        if (outcome == RunResult.Outcome.SUCCEEDED) {
          outcome = RunResult.Outcome.WAITING_FOR_HOLD_CONFIRMATION;
        }
      } else {
        tally.recordsExpired =
            Objects.requireNonNull(
                inTransaction(() -> {
                  guard.touch();
                  return records.expire(today, guard.heldScope());
                }));
        if (restore != null && outcome == RunResult.Outcome.SUCCEEDED && caughtUp(today)) {
          completeRestore(restore);
        }
      }
      approvals.removeOld(started);
    } catch (RuntimeException failure) {
      outcome = RunResult.Outcome.FAILED;
      errorCode = failure.getClass().getSimpleName();
      LOG.error("Löschlauf fehlgeschlagen: {}", errorCode);
      events.system(
          SecurityEventType.RETENTION_RUN_FAILED,
          Map.of(SecurityEvent.DETAIL_REASON, code(errorCode)));
    }
    RunResult result =
        tally.result(started, clock.instant(), outcome, restrictionEnabled, errorCode);
    recorder.record(result);
    return result;
  }

  /**
   * Executes the due rules for mandates, or requests an approval.
   *
   * @param today today in Europe/Berlin
   * @param now the start of the run
   * @param tally the counts
   * @param suspended whether deletions wait for the confirmation of the holds after a restore
   * @return the outcome
   */
  private RunResult.Outcome processMandates(
      LocalDate today, Instant now, Tally tally, boolean suspended) {
    List<DueMandate> due = mandates.findDue(today, restrictionEnabled);
    if (suspended) {
      due = due.stream().filter(m -> m.rule() == DueRule.RESTRICT).toList();
    }
    if (!restrictionEnabled) {
      tally.pendingRestrictions =
          (int)
              mandates.findDue(today, true).stream()
                  .filter(m -> m.rule() == DueRule.RESTRICT)
                  .count();
    }
    HoldGuard.HeldScope held = Objects.requireNonNull(inTransaction(guard::heldScope));
    List<DueMandate> unheld = new ArrayList<>();
    for (DueMandate mandate : due) {
      if (held.holds(mandate.mandateNumber()) && mandate.rule() != DueRule.RESTRICT) {
        tally.deferred.add(mandate.mandateNumber());
      } else {
        unheld.add(mandate);
      }
    }
    if (suspended) {
      return restrictWhileSuspended(unheld, tally);
    }
    RetentionApprovals.Approved approved = approvals.approved();
    if (approved != null) {
      List<DueMandate> approvedDue = unheld.stream().filter(approved::covers).toList();
      if (approvedDue.isEmpty()) {
        // Nothing is due any more with the approved rule; a new approval shows the new counts.
        approvals.superseded(approved.id());
      } else {
        executeAll(approvedDue, tally);
        approvals.executed(approved.id());
        observations.firstApprovalExecuted(now);
        unheld.removeAll(approvedDue);
      }
    }
    if (unheld.isEmpty()) {
      return RunResult.Outcome.SUCCEEDED;
    }
    boolean firstRun = observations.firstApprovalAt() == null;
    long distinct = distinct(unheld);
    if (firstRun || distinct > APPROVAL_THRESHOLD) {
      RetentionApprovals.Request request = approvals.request(unheld, firstRun, now);
      if (request.created()) {
        events.system(
            SecurityEventType.RETENTION_APPROVAL_REQUESTED,
            Map.of(SecurityEvent.DETAIL_COUNT, Integer.toString(request.counts().mandates())));
      }
      return RunResult.Outcome.WAITING_FOR_APPROVAL;
    }
    executeAll(unheld, tally);
    return RunResult.Outcome.SUCCEEDED;
  }

  /**
   * Tells whether a restore suspends the deletions: marked and the holds not yet confirmed.
   *
   * @param restore the restore, or null
   * @return whether deletions wait
   */
  private static boolean suspends(RestoreState.@Nullable Restore restore) {
    return restore != null && !restore.confirmed();
  }

  /**
   * After a restore and before the confirmation of the holds: executes restrictions only if they
   * need no approval, and leaves approvals alone, so none is used up without its deletions
   * (FR-005a, FR-016; code review of feature 004).
   *
   * @param restrictions the due restrictions without hold
   * @param tally the counts
   * @return {@code SUCCEEDED}; the caller reports the wait for the confirmation
   */
  private RunResult.Outcome restrictWhileSuspended(List<DueMandate> restrictions, Tally tally) {
    boolean needsApproval =
        observations.firstApprovalAt() == null || distinct(restrictions) > APPROVAL_THRESHOLD;
    if (!restrictions.isEmpty() && !needsApproval) {
      executeAll(restrictions, tally);
    }
    return RunResult.Outcome.SUCCEEDED;
  }

  /**
   * Counts mandates, each once.
   *
   * @param due the due rules
   * @return the number of mandates
   */
  private static long distinct(List<DueMandate> due) {
    return due.stream().map(DueMandate::mandateId).distinct().count();
  }

  /**
   * Tells whether no due rule is left that the run could execute: everything left is a deletion
   * under a hold (research R12).
   *
   * @param today today in Europe/Berlin
   * @return whether the run has caught up
   */
  private boolean caughtUp(LocalDate today) {
    HoldGuard.HeldScope held = Objects.requireNonNull(inTransaction(guard::heldScope));
    return mandates.findDue(today, restrictionEnabled).stream()
        .allMatch(m -> m.rule() != DueRule.RESTRICT && held.holds(m.mandateNumber()));
  }

  /**
   * Ends the restore with its event in one transaction, unless a new restore began meanwhile.
   *
   * @param restore the restore the run has caught up with
   */
  private void completeRestore(RestoreState.Restore restore) {
    inTransaction(() -> {
      guard.touch();
      if (restoreState.complete(restore.startedAt())) {
        events.systemInTransaction(SecurityEventType.RETENTION_RESTORE_COMPLETED, Map.of());
      }
      return Boolean.TRUE;
    });
  }

  /**
   * Executes the rules one mandate after the other, with a pause after each group.
   *
   * @param due the due mandates
   * @param tally the counts
   */
  private void executeAll(List<DueMandate> due, Tally tally) {
    int done = 0;
    Map<String, Long> changedVersions = new HashMap<>();
    for (DueMandate listed : due) {
      // REDUCE and RESTRICT of the same mandate follow each other; the second sees the new version.
      DueMandate mandate =
          new DueMandate(
              listed.mandateId(),
              listed.mandateNumber(),
              changedVersions.getOrDefault(listed.mandateId(), listed.version()),
              listed.rule());
      Step step = Objects.requireNonNull(inTransaction(() -> executeOne(mandate)));
      if (step == Step.HELD) {
        tally.deferred.add(mandate.mandateNumber());
      } else if (step == Step.DONE) {
        tally.count(mandate.rule());
        changedVersions.put(mandate.mandateId(), mandate.version() + 1);
      }
      done++;
      if (done % BATCH == 0) {
        pause();
      }
    }
  }

  /**
   * Executes one rule in the running transaction: guard, fresh check of the holds, change and
   * deletion record.
   *
   * @param mandate the due mandate
   * @return what happened
   */
  private Step executeOne(DueMandate mandate) {
    guard.touch();
    // A hold stops deletions, not the restriction (US3 scenario 5, edge case of a held mandate).
    if (mandate.rule() != DueRule.RESTRICT && guard.held(mandate.mandateNumber())) {
      return Step.HELD;
    }
    // So does a restore marked during the run; read after the guard like the holds.
    if (mandate.rule() != DueRule.RESTRICT && suspends(restoreState.current())) {
      return Step.SUSPENDED;
    }
    Instant now = clock.instant();
    boolean changed =
        switch (mandate.rule()) {
          case ERASE -> mandates.erase(mandate.mandateId(), mandate.version(), now);
          case ERASE_RESIDUE -> mandates.eraseResidue(mandate.mandateId(), mandate.version(), now);
          case REDUCE -> mandates.reduce(mandate.mandateId(), mandate.version(), now);
          case RESTRICT -> mandates.restrict(mandate.mandateId(), mandate.version(), now);
        };
    if (!changed) {
      return Step.STALE;
    }
    records.write(mandate.mandateNumber(), kind(mandate.rule()), rule(mandate.rule()), now);
    return Step.DONE;
  }

  /**
   * Runs a step in its own transaction and repeats it after write conflicts.
   *
   * @param <T> the result type
   * @param step the step
   * @return the result of the step
   */
  private <T> @Nullable T inTransaction(Supplier<@Nullable T> step) {
    return transactions.execute(step);
  }

  /** Pauses between groups so the answers of the application stay steady (research R16). */
  private void pause() {
    try {
      Thread.sleep(pause);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
  }

  /**
   * Kind of the deletion record of a rule.
   *
   * @param rule the rule
   * @return the kind
   */
  private static DeletionRecords.Kind kind(DueRule rule) {
    return switch (rule) {
      case REDUCE -> DeletionRecords.Kind.REDUCED;
      case RESTRICT -> DeletionRecords.Kind.RESTRICTED;
      case ERASE -> DeletionRecords.Kind.ERASED;
      case ERASE_RESIDUE -> DeletionRecords.Kind.RESIDUE_ERASED;
    };
  }

  /**
   * Applied rule of the deletion record.
   *
   * @param rule the rule
   * @return the rule of the record
   */
  private static DeletionRecords.Rule rule(DueRule rule) {
    return switch (rule) {
      case REDUCE, RESTRICT -> DeletionRecords.Rule.X_PLUS_4;
      case ERASE -> DeletionRecords.Rule.X_PLUS_11;
      case ERASE_RESIDUE -> DeletionRecords.Rule.RESIDUE_PLUS_4;
    };
  }

  /**
   * The error name as detail constant.
   *
   * @param name the simple class name
   * @return upper-case letters and underscores, at most 40
   */
  private static String code(String name) {
    String upper = name.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(java.util.Locale.ROOT);
    String cleaned = upper.replaceAll("[^A-Z_]", "");
    String bounded =
        cleaned.length() > MAX_CODE_LENGTH ? cleaned.substring(0, MAX_CODE_LENGTH) : cleaned;
    return bounded.isEmpty() ? "ERROR" : bounded;
  }

  /** What happened to one due mandate. */
  private enum Step {
    /** Changed and recorded. */
    DONE,
    /** Held in the meantime. */
    HELD,
    /** A restore was marked in the meantime; deletions wait for the confirmation. */
    SUSPENDED,
    /** Changed or gone in the meantime; due again at the next run if still due. */
    STALE
  }

  /** Counts of one run. */
  private static final class Tally {
    private int reduced;
    private int restricted;
    private int erased;
    private int residuesErased;
    private int recordsExpired;
    private int holdsLifted;
    private int pendingRestrictions;
    private final java.util.Set<Integer> deferred = new java.util.HashSet<>();

    /**
     * Counts one executed rule.
     *
     * @param rule the rule
     */
    void count(DueRule rule) {
      switch (rule) {
        case REDUCE -> reduced++;
        case RESTRICT -> restricted++;
        case ERASE -> erased++;
        case ERASE_RESIDUE -> residuesErased++;
        default -> throw new IllegalArgumentException("unknown rule");
      }
    }

    /**
     * Builds the result.
     *
     * @param started start
     * @param finished end
     * @param outcome outcome
     * @param restrictionEnabled whether restrictions were executed
     * @param errorCode the error, if any
     * @return the result
     */
    RunResult result(
        Instant started,
        Instant finished,
        RunResult.Outcome outcome,
        boolean restrictionEnabled,
        @org.jspecify.annotations.Nullable String errorCode) {
      return new RunResult(
          started,
          finished,
          outcome,
          reduced,
          restricted,
          erased,
          residuesErased,
          recordsExpired,
          holdsLifted,
          deferred.size(),
          pendingRestrictions,
          restrictionEnabled,
          errorCode);
    }
  }
}

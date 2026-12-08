package de.vera.next.retention.internal.web;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.retention.internal.RestoreState;
import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionEvents;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The retention administration of the web application (spec 004 FR-005a, FR-011a, FR-016; research
 * R10 to R12). Never reads mandates; shows counts, holds and the state after a restore.
 */
@Service
class RetentionAdministration {

  /** Format of an approval ID. */
  private static final Pattern UUID_FORMAT =
      Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

  private final MongoTemplate mongo;
  private final HoldGuard guard;
  private final RestoreState restoreState;
  private final RetentionEvents events;
  private final RecentReauthentication reauthentication;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param guard the guard
   * @param restoreState the state after a restore
   * @param events the security events
   * @param reauthentication the check of the renewed login
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  RetentionAdministration(
      MongoTemplate mongo,
      HoldGuard guard,
      RestoreState restoreState,
      RetentionEvents events,
      RecentReauthentication reauthentication,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.mongo = mongo;
    this.guard = guard;
    this.restoreState = restoreState;
    this.events = events;
    this.reauthentication = reauthentication;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * The overview: holds, open approval, state after a restore (contracts/openapi.yaml:
   * RetentionOverview).
   *
   * @return the overview
   */
  Map<String, Object> overview() {
    Map<String, Object> overview = new LinkedHashMap<>();
    List<Map<String, Object>> holds = new ArrayList<>();
    for (Document hold :
        mongo.find(
            new Query().with(Sort.by("setAt")), Document.class, RetentionCollections.HOLDS)) {
      holds.add(Views.hold(hold));
    }
    overview.put("holds", holds);
    Document approval =
        mongo.findOne(
            Query.query(where("status").in("PENDING", "APPROVED"))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")),
            Document.class,
            RetentionCollections.APPROVALS);
    if (approval != null) {
      overview.put("approval", Views.approval(approval));
    }
    Document state = mongo.findById("state", Document.class, RetentionCollections.STATE);
    Document restore = state == null ? null : state.get("restore", Document.class);
    if (restore != null) {
      overview.put("restore", Views.restore(restore));
    }
    return overview;
  }

  /**
   * Approves the open approval (FR-005a): renewed login, only {@code PENDING}, in one transaction
   * with the guard and the event.
   *
   * @param approvalId the approval
   * @param request the request
   * @return 200 with the approval, or a problem
   */
  ResponseEntity<?> approve(String approvalId, HttpServletRequest request) {
    if (!UUID_FORMAT.matcher(approvalId).matches()) {
      throw new ResourceNotAccessibleException();
    }
    Administrator admin = Administrator.current();
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      rejected(admin, "APPROVE", "REAUTHENTICATION_REQUIRED");
      return RetentionProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    Instant now = clock.instant();
    Document approved =
        transactions.execute(status -> {
          Document changed =
              mongo.findAndModify(
                  Query.query(where("_id").is(approvalId).and("status").is("PENDING")),
                  new Update()
                      .set("status", "APPROVED")
                      .set("approvedBy", admin.id().value())
                      .set("approvedByName", admin.name())
                      .set("approvedAt", Date.from(now)),
                  FindAndModifyOptions.options().returnNew(true),
                  Document.class,
                  RetentionCollections.APPROVALS);
          if (changed == null) {
            return null;
          }
          guard.touch();
          events.userInTransaction(
              SecurityEventType.RETENTION_APPROVED,
              admin.id(),
              Map.of(
                  SecurityEvent.DETAIL_COUNT,
                  Integer.toString(changed.get("counts", Document.class).getInteger("mandates"))));
          return changed;
        });
    if (approved == null) {
      if (!mongo.exists(Query.query(where("_id").is(approvalId)), RetentionCollections.APPROVALS)) {
        throw new ResourceNotAccessibleException();
      }
      rejected(admin, "APPROVE", "APPROVAL_NOT_PENDING");
      throw new StateConflictException("APPROVAL_NOT_PENDING");
    }
    return ResponseEntity.ok(Views.approval(approved));
  }

  /**
   * Confirms after a restore that the holds are current (FR-016): renewed login, once per restore,
   * in one transaction with the guard and the event. Writes only the fields of the confirmation.
   *
   * @param request the request
   * @return 200 with the state, or a problem
   */
  ResponseEntity<?> confirmHolds(HttpServletRequest request) {
    Administrator admin = Administrator.current();
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      rejected(admin, "CONFIRM_HOLDS", "REAUTHENTICATION_REQUIRED");
      return RetentionProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    Instant now = clock.instant();
    Document confirmed =
        transactions.execute(status -> {
          Document changed = restoreState.confirm(admin.id(), admin.name(), now);
          if (changed == null) {
            return null;
          }
          guard.touch();
          events.userInTransaction(
              SecurityEventType.RETENTION_HOLDS_CONFIRMED, admin.id(), Map.of());
          return changed;
        });
    if (confirmed == null) {
      String reason =
          restoreState.current() == null ? "NO_RESTORE_IN_PROGRESS" : "ALREADY_CONFIRMED";
      rejected(admin, "CONFIRM_HOLDS", reason);
      throw new StateConflictException(reason);
    }
    return ResponseEntity.ok(Views.restore(confirmed));
  }

  /**
   * Records a refused action (FR-011a).
   *
   * @param admin the administrator
   * @param action the action
   * @param reason the reason
   */
  private void rejected(Administrator admin, String action, String reason) {
    events.user(
        SecurityEventType.RETENTION_ACTION_REJECTED,
        admin.id(),
        Map.of(SecurityEvent.DETAIL_ACTION, action, SecurityEvent.DETAIL_REASON, reason));
  }

  /** Conversion of stored documents into the answers of contracts/openapi.yaml. */
  static final class Views {

    /** Not instantiable. */
    private Views() {}

    /**
     * A hold (contracts/openapi.yaml: Hold).
     *
     * @param hold the stored hold
     * @return the answer
     */
    static Map<String, Object> hold(Document hold) {
      Map<String, Object> view = new LinkedHashMap<>();
      view.put("id", hold.getString("_id"));
      view.put("scope", hold.getString("scope"));
      putIfPresent(view, "mandateNumber", hold.getInteger("mandateNumber"));
      view.put("reasonKind", hold.getString("reasonKind"));
      view.put("note", hold.getString("note"));
      view.put("setBy", hold.getString("setByName"));
      view.put("setAt", instant(hold.getDate("setAt")));
      putIfPresent(view, "liftRequestedBy", hold.getString("liftRequestedByName"));
      putIfPresent(view, "liftRequestedAt", instant(hold.getDate("liftRequestedAt")));
      putIfPresent(view, "liftEffectiveAt", instant(hold.getDate("liftEffectiveAt")));
      return view;
    }

    /**
     * An approval without the IDs of its mandates (contracts/openapi.yaml: Approval).
     *
     * @param approval the stored approval
     * @return the answer
     */
    static Map<String, Object> approval(Document approval) {
      Map<String, Object> view = new LinkedHashMap<>();
      view.put("id", approval.getString("_id"));
      view.put("createdAt", instant(approval.getDate("createdAt")));
      view.put("firstRun", approval.getBoolean("firstRun", false));
      view.put("status", approval.getString("status"));
      Document counts = approval.get("counts", Document.class);
      Map<String, Object> countView = new LinkedHashMap<>();
      for (String key : List.of("mandates", "reduce", "restrict", "erase", "eraseResidue")) {
        countView.put(key, counts.getInteger(key, 0));
      }
      view.put("counts", countView);
      putIfPresent(view, "approvedBy", approval.getString("approvedByName"));
      putIfPresent(view, "approvedAt", instant(approval.getDate("approvedAt")));
      return view;
    }

    /**
     * The state after a restore (contracts/openapi.yaml: RestoreState).
     *
     * @param restore the stored state
     * @return the answer
     */
    static Map<String, Object> restore(Document restore) {
      Map<String, Object> view = new LinkedHashMap<>();
      view.put("startedAt", instant(restore.getDate("startedAt")));
      putIfPresent(view, "holdsConfirmedAt", instant(restore.getDate("holdsConfirmedAt")));
      putIfPresent(view, "holdsConfirmedBy", restore.getString("holdsConfirmedByName"));
      return view;
    }

    /**
     * Converts a stored date.
     *
     * @param date the date, or null
     * @return the instant, or null
     */
    private static @Nullable Instant instant(@Nullable Date date) {
      return date == null ? null : date.toInstant();
    }

    /**
     * Adds a value only if present.
     *
     * @param view the answer
     * @param key the key
     * @param value the value
     */
    private static void putIfPresent(Map<String, Object> view, String key, @Nullable Object value) {
      if (value != null) {
        view.put(key, value);
      }
    }
  }
}

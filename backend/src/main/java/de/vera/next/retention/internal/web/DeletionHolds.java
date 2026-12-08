package de.vera.next.retention.internal.web;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionEvents;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.ValidationFailedException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessException;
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
 * Setting, lifting and revoking deletion holds (spec 004 FR-011, FR-011a; data-model.md:
 * deletion_holds; research R5a, R10).
 *
 * <p>Takes every formally valid mandate number without asking whether the mandate exists, so the
 * answer never depends on the mandates (US2 scenario 5). Each change runs in one transaction with
 * the guard and its event; a run that works on the same mandate then either sees the hold or
 * finishes first. A lifting only takes effect when the retention run has itself seen it for 7 days.
 */
@Service
class DeletionHolds {

  /** Earliest effect of a lifting after its request (FR-011, research R10). */
  static final Duration LIFT_DELAY = Duration.ofDays(7);

  /** Smallest and largest mandate number (001 FR-020). */
  private static final int FIRST_NUMBER = 10000;

  private static final int LAST_NUMBER = 99999;

  /** Longest note (data-model.md: deletion_holds.note). */
  private static final int MAX_NOTE = 200;

  /** Characters of a note: letters, digits, space and {@code . , - / ( )}. */
  private static final Pattern NOTE = Pattern.compile("[\\p{L}0-9 .,\\-/()]+");

  /** Format of a hold ID in the path. */
  private static final Pattern HOLD_ID = Pattern.compile("INSTANCE|M-[1-9][0-9]{4}");

  private static final Set<String> REASONS = Set.of("TAX_AUDIT", "CLAIM", "OTHER_LEGAL");

  private static final String INSTANCE = "INSTANCE";

  private static final String MANDATE = "MANDATE";

  /** Attempts after write conflicts with a run (research R5a). */
  private static final int MAX_ATTEMPTS = 5;

  private final MongoTemplate mongo;
  private final HoldGuard guard;
  private final RetentionEvents events;
  private final RecentReauthentication reauthentication;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param guard the guard
   * @param events the security events
   * @param reauthentication the check of the renewed login
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  DeletionHolds(
      MongoTemplate mongo,
      HoldGuard guard,
      RetentionEvents events,
      RecentReauthentication reauthentication,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.mongo = mongo;
    this.guard = guard;
    this.events = events;
    this.reauthentication = reauthentication;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Sets a hold: input first, then the renewed login, then one hold per scope.
   *
   * @param input the unchecked body
   * @param request the request
   * @return 201 with the hold, or a problem
   * @throws ValidationFailedException if the input breaks a rule
   * @throws StateConflictException {@code HOLD_EXISTS}
   */
  ResponseEntity<?> set(HoldInput input, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    List<ValidationFailedException.FieldError> errors = validate(input);
    if (!errors.isEmpty()) {
      rejected(admin, "HOLD_SET", "INVALID_INPUT");
      throw new ValidationFailedException(errors);
    }
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      rejected(admin, "HOLD_SET", "REAUTHENTICATION_REQUIRED");
      return RetentionProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    boolean instance = INSTANCE.equals(input.scope());
    Integer number = input.mandateNumber();
    String id =
        instance
            ? INSTANCE
            : RetentionCollections.mandateHold(java.util.Objects.requireNonNull(number));
    Document hold =
        new Document("_id", id)
            .append("scope", input.scope())
            .append("reasonKind", input.reasonKind())
            .append("note", input.note())
            .append("setBy", admin.id().value())
            .append("setByName", admin.name())
            .append("setAt", Date.from(clock.instant()));
    if (!instance) {
      hold.append("mandateNumber", number);
    }
    try {
      inTransaction(() -> {
        mongo.insert(hold, RetentionCollections.HOLDS);
        guard.touch();
        events.userInTransaction(
            SecurityEventType.DELETION_HOLD_SET,
            admin.id(),
            withKind(scopeDetails(hold), input.reasonKind()));
        return hold;
      });
    } catch (DuplicateKeyException exists) {
      rejected(admin, "HOLD_SET", "HOLD_EXISTS");
      throw new StateConflictException("HOLD_EXISTS");
    }
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(RetentionAdministration.Views.hold(stored(id)));
  }

  /**
   * Requests the lifting of a hold; it takes effect at the earliest after 7 days.
   *
   * @param holdId the hold
   * @param request the request
   * @return 200 with the hold, or a problem
   * @throws ResourceNotAccessibleException if there is no such hold
   * @throws StateConflictException {@code LIFT_ALREADY_REQUESTED}
   */
  ResponseEntity<?> requestLift(String holdId, HttpServletRequest request) {
    requireFormat(holdId);
    Administrator admin = Administrator.current();
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      rejected(admin, "HOLD_LIFT", "REAUTHENTICATION_REQUIRED");
      return RetentionProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    Instant now = clock.instant();
    Document changed =
        change(
            holdId,
            false,
            new Update()
                .set("liftRequestedBy", admin.id().value())
                .set("liftRequestedByName", admin.name())
                .set("liftRequestedAt", Date.from(now))
                .set("liftEffectiveAt", Date.from(now.plus(LIFT_DELAY))),
            SecurityEventType.DELETION_HOLD_LIFT_REQUESTED,
            admin);
    if (changed == null) {
      rejected(admin, "HOLD_LIFT", "LIFT_ALREADY_REQUESTED");
      throw new StateConflictException("LIFT_ALREADY_REQUESTED");
    }
    return ResponseEntity.ok(RetentionAdministration.Views.hold(changed));
  }

  /**
   * Revokes a requested lifting; the hold stays. Any administrator may revoke (US2 scenario 8).
   *
   * @param holdId the hold
   * @param request the request
   * @return 200 with the hold, or a problem
   * @throws ResourceNotAccessibleException if there is no such hold
   * @throws StateConflictException {@code NO_LIFT_REQUESTED}
   */
  ResponseEntity<?> revokeLift(String holdId, HttpServletRequest request) {
    requireFormat(holdId);
    Administrator admin = Administrator.current();
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      rejected(admin, "HOLD_LIFT_REVOKE", "REAUTHENTICATION_REQUIRED");
      return RetentionProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    Document changed =
        change(
            holdId,
            true,
            new Update()
                .unset("liftRequestedBy")
                .unset("liftRequestedByName")
                .unset("liftRequestedAt")
                .unset("liftEffectiveAt"),
            SecurityEventType.DELETION_HOLD_LIFT_REVOKED,
            admin);
    if (changed == null) {
      rejected(admin, "HOLD_LIFT_REVOKE", "NO_LIFT_REQUESTED");
      throw new StateConflictException("NO_LIFT_REQUESTED");
    }
    return ResponseEntity.ok(RetentionAdministration.Views.hold(changed));
  }

  /**
   * Changes a hold with or without requested lifting, with guard and event in one transaction.
   *
   * @param holdId the hold
   * @param liftRequested the state the change needs
   * @param update the change
   * @param type the event
   * @param admin the administrator
   * @return the changed hold, or null if it is in the other state
   * @throws ResourceNotAccessibleException if there is no such hold
   */
  private @Nullable Document change(
      String holdId,
      boolean liftRequested,
      Update update,
      SecurityEventType type,
      Administrator admin) {
    Document changed =
        inTransaction(() -> {
          Document result =
              mongo.findAndModify(
                  Query.query(where("_id").is(holdId).and("liftRequestedAt").exists(liftRequested)),
                  update,
                  FindAndModifyOptions.options().returnNew(true),
                  Document.class,
                  RetentionCollections.HOLDS);
          if (result != null) {
            guard.touch();
            events.userInTransaction(type, admin.id(), scopeDetails(result));
          }
          return result;
        });
    if (changed == null
        && !mongo.exists(Query.query(where("_id").is(holdId)), RetentionCollections.HOLDS)) {
      throw new ResourceNotAccessibleException();
    }
    return changed;
  }

  /**
   * Checks the input against data-model.md: Validierungsregeln.
   *
   * @param input the input
   * @return the field errors, empty if valid
   */
  private static List<ValidationFailedException.FieldError> validate(HoldInput input) {
    List<ValidationFailedException.FieldError> errors = new ArrayList<>();
    String scope = input.scope();
    Integer number = input.mandateNumber();
    if (scope == null) {
      errors.add(new ValidationFailedException.FieldError("scope", "REQUIRED"));
    } else if (!INSTANCE.equals(scope) && !MANDATE.equals(scope)) {
      errors.add(new ValidationFailedException.FieldError("scope", "INVALID"));
    } else if (MANDATE.equals(scope) && number == null) {
      errors.add(new ValidationFailedException.FieldError("mandateNumber", "REQUIRED"));
    } else if (INSTANCE.equals(scope) && number != null) {
      errors.add(new ValidationFailedException.FieldError("mandateNumber", "NOT_ALLOWED"));
    }
    if (number != null && (number < FIRST_NUMBER || number > LAST_NUMBER)) {
      errors.add(new ValidationFailedException.FieldError("mandateNumber", "OUT_OF_RANGE"));
    }
    if (input.reasonKind() == null) {
      errors.add(new ValidationFailedException.FieldError("reasonKind", "REQUIRED"));
    } else if (!REASONS.contains(input.reasonKind())) {
      errors.add(new ValidationFailedException.FieldError("reasonKind", "INVALID"));
    }
    String note = input.note();
    if (note == null || note.isEmpty()) {
      errors.add(new ValidationFailedException.FieldError("note", "REQUIRED"));
    } else if (note.length() > MAX_NOTE) {
      errors.add(new ValidationFailedException.FieldError("note", "TOO_LONG"));
    } else if (!NOTE.matcher(note).matches()) {
      errors.add(new ValidationFailedException.FieldError("note", "INVALID_CHARACTERS"));
    }
    return errors;
  }

  /**
   * Refuses a malformed hold ID like an unknown one.
   *
   * @param holdId the hold ID from the path
   * @throws ResourceNotAccessibleException if malformed
   */
  private static void requireFormat(String holdId) {
    if (!HOLD_ID.matcher(holdId).matches()) {
      throw new ResourceNotAccessibleException();
    }
  }

  /**
   * Reads a hold after it was written.
   *
   * @param id the hold
   * @return the hold
   */
  private Document stored(String id) {
    Document hold = mongo.findById(id, Document.class, RetentionCollections.HOLDS);
    if (hold == null) {
      throw new IllegalStateException("hold missing after insert");
    }
    return hold;
  }

  /**
   * The details of an event: scope and, for a mandate, its number; never the note.
   *
   * @param hold the hold
   * @return the details
   */
  private static Map<String, String> scopeDetails(Document hold) {
    Map<String, String> details = new LinkedHashMap<>();
    details.put(SecurityEvent.DETAIL_SCOPE, hold.getString("scope"));
    Integer number = hold.getInteger("mandateNumber");
    if (number != null) {
      details.put(SecurityEvent.DETAIL_MANDATE_NUMBER, Integer.toString(number));
    }
    return details;
  }

  /**
   * Adds the kind of reason.
   *
   * @param details the details
   * @param kind the reason kind
   * @return the details
   */
  private static Map<String, String> withKind(Map<String, String> details, @Nullable String kind) {
    if (kind != null) {
      details.put(SecurityEvent.DETAIL_KIND, kind);
    }
    return details;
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

  /**
   * Runs a step in a transaction; repeats it after write conflicts with a run, but never after a
   * duplicate hold.
   *
   * @param <T> the result type
   * @param step the step
   * @return the result
   */
  private <T> @Nullable T inTransaction(Supplier<@Nullable T> step) {
    for (int attempt = 1; ; attempt++) {
      try {
        return transactions.execute(status -> step.get());
      } catch (DuplicateKeyException duplicate) {
        throw duplicate;
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }
}

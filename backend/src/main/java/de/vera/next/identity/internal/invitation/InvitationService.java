package de.vera.next.identity.internal.invitation;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.InvitationPrerequisite;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.IdentityProblems;
import de.vera.next.identity.internal.Reauthentication;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Invitation codes of administrators (002 US1; FR-001 to FR-007, FR-021).
 *
 * <p>Security assumptions: the filter chain lets only approved administrators with both factors
 * call these operations (research R7); creating a code additionally needs a renewed login of at
 * most 5 minutes, because it creates access (FR-001). The note was validated at the module boundary
 * (data-model.md: Validierungsregeln {@code note}). The value of a code leaves the server only in
 * the answer to its creation and is never stored or recorded (FR-003, FR-021). No code is created
 * before the organisation of the instance exists (006 FR-004, research R8).
 */
@Service
public class InvitationService {

  /** Validity of an invitation code (FR-005). */
  static final Duration VALIDITY = Duration.ofDays(7);

  /** Largest number of open invitation codes (FR-007). */
  static final int MAX_OPEN = 20;

  /** Conflict code and event reason without organisation (006 FR-004). */
  static final String ORGANISATION_MISSING = "ORGANISATION_MISSING";

  private final InvitationRepository invitations;
  private final InvitationCodes codes;
  private final UsageLimiter limiter;
  private final AccountRepository accounts;
  private final SecurityEvents events;
  private final TransactionTemplate transactions;
  private final InvitationPrerequisite prerequisite;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param invitations storage of the codes
   * @param codes generation and hash of codes
   * @param limiter daily limit per administrator
   * @param accounts the accounts, for user names of administrators
   * @param events security events
   * @param transactionManager transactions of MongoDB
   * @param prerequisite whether the organisation exists; absent only in module tests of identity
   * @param clock time source
   */
  InvitationService(
      InvitationRepository invitations,
      InvitationCodes codes,
      UsageLimiter limiter,
      AccountRepository accounts,
      SecurityEvents events,
      PlatformTransactionManager transactionManager,
      ObjectProvider<InvitationPrerequisite> prerequisite,
      Clock clock) {
    this.invitations = invitations;
    this.codes = codes;
    this.limiter = limiter;
    this.accounts = accounts;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.prerequisite = prerequisite.getIfAvailable(() -> () -> true);
    this.clock = clock;
  }

  /**
   * Creates an invitation code; the value is only in this answer.
   *
   * @param note the validated note of the administrator
   * @param request the request
   * @return 201 with the code, 403 without renewed login, 409 without organisation or with 20 open
   *     codes; 429 is thrown by the limiter
   */
  public ResponseEntity<Map<String, Object>> create(String note, HttpServletRequest request) {
    if (!prerequisite.organisationPresent()) {
      events.attempt(
          SecurityEventType.ACCESS_DENIED,
          CurrentUser.id(),
          List.of(),
          Map.of(SecurityEvent.DETAIL_REASON, ORGANISATION_MISSING),
          null,
          request);
      throw new StateConflictException(ORGANISATION_MISSING);
    }
    Instant now = clock.instant();
    if (!Reauthentication.valid(request, now)) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    UserId admin = CurrentUser.id();
    limiter.requireAvailable(admin, UsageKind.INVITATION_CREATE);
    if (invitations.listOpen(now).size() >= MAX_OPEN) {
      throw new StateConflictException("TOO_MANY_OPEN_INVITATIONS");
    }
    String code = codes.generate();
    Invitation invitation =
        Invitation.open(
            UUID.randomUUID(), InvitationKind.INVITATION, note, admin, now, now.plus(VALIDITY));
    // The daily quota is taken atomically before the code exists, so a refused request never
    // leaves a stored code (second code review of 2026-12-04, finding 3); it is given back if no
    // code is stored.
    Instant counted = limiter.consume(admin, UsageKind.INVITATION_CREATE);
    boolean created;
    try {
      created =
          invitations.createIfFewerThan(
              invitation,
              codes.hash(InvitationCodes.withoutSeparators(code)),
              MAX_OPEN,
              // Recorded in the transaction of the code, only for a stored code (FR-021).
              () ->
                  events.requireInTransaction(
                      SecurityEventType.INVITATION_CREATED,
                      admin,
                      List.of(invitation.id().toString()),
                      Map.of(),
                      null,
                      request));
    } catch (RuntimeException failure) {
      limiter.release(admin, UsageKind.INVITATION_CREATE, counted);
      throw failure;
    }
    if (!created) {
      limiter.release(admin, UsageKind.INVITATION_CREATE, counted);
      throw new StateConflictException("TOO_MANY_OPEN_INVITATIONS");
    }
    Map<String, Object> body = summary(invitation, new HashMap<>());
    body.put("code", code);
    return ResponseEntity.status(HttpStatus.CREATED).body(body);
  }

  /**
   * Lists the open invitation codes without their values (FR-006).
   *
   * @return the codes, newest first
   */
  public List<Map<String, Object>> listOpen() {
    Map<UserId, String> names = new HashMap<>();
    return invitations.listOpen(clock.instant()).stream()
        .map(invitation -> summary(invitation, names))
        .toList();
  }

  /**
   * Revokes an open invitation code (FR-005).
   *
   * @param id the ID of the code
   * @param request the request
   * @throws ResourceNotAccessibleException if there is no such invitation code
   * @throws StateConflictException {@code NOT_OPEN} if it was used, revoked or has expired
   */
  public void revoke(UUID id, HttpServletRequest request) {
    Instant now = clock.instant();
    Invitation invitation =
        invitations
            .findById(id)
            .filter(found -> found.kind() == InvitationKind.INVITATION)
            .orElseThrow(ResourceNotAccessibleException::new);
    if (!invitation.validAt(now)) {
      throw new StateConflictException("NOT_OPEN");
    }
    UserId admin = CurrentUser.id();
    Boolean revoked =
        TransactionRetries.run(() ->
            transactions.execute(status -> {
              if (!invitations.revoke(id, admin, now)) {
                return false;
              }
              // Recorded only for a revocation that took effect; a failure rolls it back (FR-021).
              events.requireInTransaction(
                  SecurityEventType.INVITATION_REVOKED,
                  admin,
                  List.of(id.toString()),
                  Map.of(),
                  null,
                  request);
              return true;
            }));
    if (!Boolean.TRUE.equals(revoked)) {
      throw new StateConflictException("NOT_OPEN");
    }
  }

  /**
   * Builds the summary of a code (contracts/openapi.yaml: InvitationSummary).
   *
   * @param invitation the code
   * @param names cache of user names of administrators
   * @return the summary
   */
  private Map<String, Object> summary(Invitation invitation, Map<UserId, String> names) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("id", invitation.id().toString());
    body.put("note", invitation.note() == null ? "" : invitation.note());
    body.put("createdAt", invitation.createdAt().toString());
    body.put("expiresAt", invitation.expiresAt().toString());
    UserId creator = invitation.createdBy();
    body.put(
        "createdBy",
        creator == null ? "Betreiber" : names.computeIfAbsent(creator, this::username));
    return body;
  }

  /**
   * Returns the user name of an account.
   *
   * @param id the account
   * @return the user name, or an empty text if the account is gone
   */
  private String username(UserId id) {
    Account account = accounts.findById(id);
    return account == null ? "" : account.username();
  }
}

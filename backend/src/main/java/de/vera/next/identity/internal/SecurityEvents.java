package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Security events of the login (FR-037). Never records passwords, codes or entered user names.
 *
 * <p>{@link #require} is used where the action must be refused if it cannot be recorded (successful
 * logins and changes of the access); {@link #attempt} where a rejection stands anyway and a
 * recording failure only goes to the technical log.
 */
@Component
public class SecurityEvents {

  private static final Logger LOG = LoggerFactory.getLogger(SecurityEvents.class);

  private final SecurityEventLog log;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param log the security event log
   * @param clock time source
   */
  SecurityEvents(SecurityEventLog log, Clock clock) {
    this.log = log;
    this.clock = clock;
  }

  /**
   * Records an event and fails if that is not possible.
   *
   * @param type the event type
   * @param user the account, if known
   * @param factor the factor, if any
   * @param request the request
   * @throws SecurityEventNotRecordedException if the event could not be stored
   */
  public void require(
      SecurityEventType type,
      @Nullable UserId user,
      @Nullable SecurityFactor factor,
      HttpServletRequest request) {
    log.record(event(type, user, factor, request));
  }

  /**
   * Records an event with affected IDs, plain details and an optional expiry, and fails if that is
   * not possible (002 FR-021, FR-024).
   *
   * @param type the event type
   * @param user the account, if known
   * @param subjects affected IDs of codes or accounts
   * @param details plain values, see {@link SecurityEvent#details()}
   * @param expiresAt time of removal by the database, or null for the regular retention
   * @param request the request, or null for jobs without request
   * @throws SecurityEventNotRecordedException if the event could not be stored
   */
  public void require(
      SecurityEventType type,
      @Nullable UserId user,
      List<String> subjects,
      Map<String, String> details,
      @Nullable Instant expiresAt,
      @Nullable HttpServletRequest request) {
    log.record(
        new SecurityEvent(
            clock.instant(),
            type,
            user,
            request == null ? null : request.getRemoteAddr(),
            CorrelationIds.current(),
            subjects,
            null,
            details,
            expiresAt));
  }

  /**
   * Records an event with a factor inside the running transaction (002 FR-021).
   *
   * @param type the type
   * @param user the account
   * @param factor the factor, or null
   * @param request the request
   */
  public void requireInTransaction(
      SecurityEventType type,
      @Nullable UserId user,
      @Nullable SecurityFactor factor,
      HttpServletRequest request) {
    log.recordInTransaction(event(type, user, factor, request));
  }

  /**
   * Records an event inside the running transaction, so it is kept only with the change it
   * describes (002 FR-021); a failure rolls the transaction back.
   *
   * @param type the type
   * @param user the acting user, or null
   * @param subjects IDs of affected objects
   * @param details allowlisted details
   * @param expiresAt end of the retention, or null for the default
   * @param request the request, or null in a job
   */
  public void requireInTransaction(
      SecurityEventType type,
      @Nullable UserId user,
      List<String> subjects,
      Map<String, String> details,
      @Nullable Instant expiresAt,
      @Nullable HttpServletRequest request) {
    log.recordInTransaction(
        new SecurityEvent(
            clock.instant(),
            type,
            user,
            request == null ? null : request.getRemoteAddr(),
            CorrelationIds.current(),
            subjects,
            null,
            details,
            expiresAt));
  }

  /**
   * Like {@link #require(SecurityEventType, UserId, List, Map, Instant, HttpServletRequest)}, but a
   * storage failure is only logged, because the rejection stands anyway.
   *
   * @param type the event type
   * @param user the account, if known
   * @param subjects affected IDs
   * @param details plain values
   * @param expiresAt time of removal by the database, or null
   * @param request the request, or null
   */
  public void attempt(
      SecurityEventType type,
      @Nullable UserId user,
      List<String> subjects,
      Map<String, String> details,
      @Nullable Instant expiresAt,
      @Nullable HttpServletRequest request) {
    try {
      require(type, user, subjects, details, expiresAt, request);
    } catch (SecurityEventNotRecordedException e) {
      LOG.error("security_event_lost type={} correlationId={}", type, CorrelationIds.current());
    }
  }

  /**
   * Records an event; a storage failure is only logged, because the rejection stands anyway.
   *
   * @param type the event type
   * @param user the account, if known
   * @param factor the factor, if any
   * @param request the request
   */
  public void attempt(
      SecurityEventType type,
      @Nullable UserId user,
      @Nullable SecurityFactor factor,
      HttpServletRequest request) {
    try {
      log.record(event(type, user, factor, request));
    } catch (SecurityEventNotRecordedException e) {
      LOG.error("security_event_lost type={} correlationId={}", type, CorrelationIds.current());
    }
  }

  /**
   * Builds the event.
   *
   * @param type the event type
   * @param user the account
   * @param factor the factor
   * @param request the request
   * @return the event
   */
  private SecurityEvent event(
      SecurityEventType type,
      @Nullable UserId user,
      @Nullable SecurityFactor factor,
      HttpServletRequest request) {
    return new SecurityEvent(
        clock.instant(),
        type,
        user,
        request.getRemoteAddr(),
        CorrelationIds.current(),
        List.of(),
        factor);
  }
}

package de.vera.next.retention.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Security events of the retention module (spec 004 FR-005a, FR-009, FR-011, FR-016; data-model.md:
 * Neue Typen). Details are constants and numbers only; a note of a hold has no key (SC-004).
 */
@Component
public class RetentionEvents {

  private final SecurityEventLog log;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param log the security event log
   * @param clock time source
   */
  RetentionEvents(SecurityEventLog log, Clock clock) {
    this.log = log;
    this.clock = clock;
  }

  /**
   * Records an event of the system (retention run, monitoring), without user.
   *
   * @param type the event type
   * @param details further constants or numbers
   */
  public void system(SecurityEventType type, Map<String, String> details) {
    log.record(event(type, null, withActor("SYSTEM", details)));
  }

  /**
   * Records an event of the system as part of the running transaction: no change without event.
   *
   * @param type the event type
   * @param details further constants or numbers
   */
  public void systemInTransaction(SecurityEventType type, Map<String, String> details) {
    log.recordInTransaction(event(type, null, withActor("SYSTEM", details)));
  }

  /**
   * Records an event of the operator (command {@code restored}).
   *
   * @param type the event type
   */
  public void operator(SecurityEventType type) {
    log.record(event(type, null, Map.of(SecurityEvent.DETAIL_ACTOR, "OPERATOR")));
  }

  /**
   * Records an event of an administrator outside a transaction, for example a refusal.
   *
   * @param type the event type
   * @param user the administrator
   * @param details further constants or numbers
   */
  public void user(SecurityEventType type, UserId user, Map<String, String> details) {
    log.record(event(type, user, details));
  }

  /**
   * Records an event of an administrator as part of the running transaction: no change without
   * event (as 003).
   *
   * @param type the event type
   * @param user the administrator
   * @param details further constants or numbers
   */
  public void userInTransaction(SecurityEventType type, UserId user, Map<String, String> details) {
    log.recordInTransaction(event(type, user, details));
  }

  /**
   * Builds the event with time, request origin and correlation.
   *
   * @param type the type
   * @param user the user, if any
   * @param details the details
   * @return the event
   */
  private SecurityEvent event(
      SecurityEventType type, @Nullable UserId user, Map<String, String> details) {
    return new SecurityEvent(
        clock.instant(),
        type,
        user,
        sourceAddress(),
        CorrelationIds.current(),
        List.of(),
        null,
        details,
        null);
  }

  /**
   * Adds the actor to the details.
   *
   * @param actor {@code SYSTEM} or {@code OPERATOR}
   * @param details the other details
   * @return all details
   */
  private static Map<String, String> withActor(String actor, Map<String, String> details) {
    java.util.Map<String, String> all = new java.util.HashMap<>(details);
    all.put(SecurityEvent.DETAIL_ACTOR, actor);
    return all;
  }

  /**
   * The client address of the current request, if any.
   *
   * @return the address, or {@code null} outside a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }
}

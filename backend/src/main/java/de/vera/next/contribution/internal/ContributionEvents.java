package de.vera.next.contribution.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Security events of the contribution module (009 FR-006, FR-021). Never with names, IBANs, mandate
 * numbers or amounts; only constants, counts, days and the checksum.
 */
@ConditionalOnWebApplication
@Component
public class ContributionEvents {

  private final SecurityEventLog log;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param log the security event log
   * @param clock time source
   */
  ContributionEvents(SecurityEventLog log, Clock clock) {
    this.log = log;
    this.clock = clock;
  }

  /**
   * Records an event on its own.
   *
   * @param type the type
   * @param actor the person
   * @param subjects affected IDs
   * @param details constant details
   */
  public void record(
      SecurityEventType type, Actor actor, List<String> subjects, Map<String, String> details) {
    log.record(event(type, actor, subjects, details));
  }

  /**
   * Records an event in the running transaction.
   *
   * @param type the type
   * @param actor the person
   * @param subjects affected IDs
   * @param details constant details
   */
  public void recordInTransaction(
      SecurityEventType type, Actor actor, List<String> subjects, Map<String, String> details) {
    log.recordInTransaction(event(type, actor, subjects, details));
  }

  /**
   * Records a refusal.
   *
   * @param actor the person
   * @param reason the reason as constant
   */
  public void rejected(Actor actor, String reason) {
    record(
        SecurityEventType.CONTRIBUTION_REJECTED,
        actor,
        List.of(),
        Map.of(SecurityEvent.DETAIL_REASON, reason));
  }

  /**
   * Builds an event of the person.
   *
   * @param type the type
   * @param actor the person
   * @param subjects affected IDs
   * @param details constant details
   * @return the event
   */
  private SecurityEvent event(
      SecurityEventType type, Actor actor, List<String> subjects, Map<String, String> details) {
    return new SecurityEvent(
        clock.instant(),
        type,
        actor.id(),
        sourceAddress(),
        CorrelationIds.current(),
        subjects,
        null,
        details,
        null);
  }

  /**
   * Returns the source address of the current request.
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

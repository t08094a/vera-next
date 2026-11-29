package de.vera.next.audit;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A security event (FR-037, FR-045, data-model.md: security_events).
 *
 * <p>Never contains passwords, codes, field contents or entered user names: there is no field for
 * them. The user is only set if known.
 *
 * @param occurredAt time of the event, stored in UTC
 * @param type kind of event
 * @param userId the account, if known
 * @param sourceAddress client address, if known
 * @param correlationId ID of the request, if known
 * @param subjectIds affected mandate IDs, for read accesses
 * @param factor the login factor, for login events
 */
public record SecurityEvent(
    Instant occurredAt,
    SecurityEventType type,
    @Nullable UserId userId,
    @Nullable String sourceAddress,
    @Nullable String correlationId,
    List<String> subjectIds,
    @Nullable SecurityFactor factor) {

  /**
   * Copies the subject list.
   *
   * @param occurredAt time of the event
   * @param type kind of event
   * @param userId the account
   * @param sourceAddress client address
   * @param correlationId ID of the request
   * @param subjectIds affected mandate IDs
   * @param factor the login factor
   */
  public SecurityEvent {
    subjectIds = List.copyOf(subjectIds);
  }
}

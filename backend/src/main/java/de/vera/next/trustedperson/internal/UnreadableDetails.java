package de.vera.next.trustedperson.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Records that stored details could not be decrypted (023 FR-011): a security event with the
 * account and a log line without account or contents (035 FR-017).
 */
final class UnreadableDetails {

  private static final Logger LOG = LoggerFactory.getLogger(UnreadableDetails.class);

  /** Not instantiable. */
  private UnreadableDetails() {}

  /**
   * Records the failure.
   *
   * @param events the security events
   * @param clock time source
   * @param account the account whose details cannot be read
   */
  static void record(SecurityEventLog events, Clock clock, UserId account) {
    LOG.warn("trusted_person_details_unreadable correlationId={}", CorrelationIds.current());
    events.record(
        new SecurityEvent(
            clock.instant(),
            SecurityEventType.TRUSTED_PERSON_DETAILS_UNREADABLE,
            account,
            sourceAddress(),
            CorrelationIds.current(),
            List.of(account.value().toString()),
            null,
            Map.of(),
            null));
  }

  /**
   * Returns the source address of the current request.
   *
   * @return the address, or {@code null} outside a request
   */
  static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }
}

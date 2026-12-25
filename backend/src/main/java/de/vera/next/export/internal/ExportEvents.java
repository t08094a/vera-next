package de.vera.next.export.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Security events of the export (005 FR-011; data-model.md: security_events). Details are
 * constants, numbers, dates and the checksum only; never contents, never the password.
 */
@Component
@ConditionalOnWebApplication
class ExportEvents {

  /** Action of a refused request: create an export. */
  static final String CREATE = "CREATE";

  /** Action of a refused request: download a file. */
  static final String DOWNLOAD = "DOWNLOAD";

  private final SecurityEventLog log;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param log the security event log
   * @param clock time source
   */
  ExportEvents(SecurityEventLog log, Clock clock) {
    this.log = log;
    this.clock = clock;
  }

  /**
   * Records a refused request.
   *
   * @param user the requesting person
   * @param action {@link #CREATE} or {@link #DOWNLOAD}
   * @param reason the problem code
   */
  void rejected(UserId user, String action, String reason) {
    log.record(
        event(
            SecurityEventType.EXPORT_REJECTED,
            user,
            List.of(),
            Map.of(SecurityEvent.DETAIL_ACTION, action, SecurityEvent.DETAIL_REASON, reason)));
  }

  /**
   * Records a finished export, in the name of the requesting person, as part of the running
   * transaction, so the export becomes available only together with its event.
   *
   * @param user the requesting person
   * @param subjects the export and, for the scope of one person, her account
   * @param details kind, scope, period, counts and checksum
   */
  void created(UserId user, List<String> subjects, Map<String, String> details) {
    log.recordInTransaction(event(SecurityEventType.EXPORT_CREATED, user, subjects, details));
  }

  /**
   * Records a download.
   *
   * @param user the requesting person
   * @param exportId the export
   */
  void downloaded(UserId user, String exportId) {
    log.record(event(SecurityEventType.EXPORT_DOWNLOADED, user, List.of(exportId), Map.of()));
  }

  /**
   * Records a failed export, as an event of the system.
   *
   * @param exportId the export
   * @param reason the reason as constant
   */
  void failed(String exportId, String reason) {
    Map<String, String> details = new HashMap<>();
    details.put(SecurityEvent.DETAIL_ACTOR, "SYSTEM");
    details.put(SecurityEvent.DETAIL_REASON, reason);
    log.record(event(SecurityEventType.EXPORT_FAILED, null, List.of(exportId), details));
  }

  /**
   * Builds the event with time, request origin and correlation.
   *
   * @param type the type
   * @param user the user, if any
   * @param subjects affected IDs
   * @param details the details
   * @return the event
   */
  private SecurityEvent event(
      SecurityEventType type,
      @Nullable UserId user,
      List<String> subjects,
      Map<String, String> details) {
    return new SecurityEvent(
        clock.instant(),
        type,
        user,
        sourceAddress(),
        CorrelationIds.current(),
        subjects,
        null,
        details,
        null);
  }

  /**
   * The client address of the current request, if any.
   *
   * @return the address, or {@code null} in the background job
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }
}

package de.vera.next.mandate.internal.transfer;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Security events of the transfers (049 FR-020, data-model.md: Sicherheitsereignisse). They name
 * accounts, transfers and mandates by ID only.
 */
@Component
class TransferEvents {

  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param events log of security events
   * @param clock time source
   */
  TransferEvents(SecurityEventLog events, Clock clock) {
    this.events = events;
    this.clock = clock;
  }

  /** What happened to a transfer. */
  enum Action {
    /** It was offered. */
    OFFERED,
    /** It was accepted. */
    ACCEPTED,
    /** It was refused. */
    REFUSED,
    /** It was taken back. */
    WITHDRAWN
  }

  /**
   * Records that transfers are read, before anything is returned; without any nothing was read.
   *
   * @param reader who reads
   * @param transfers the transfers
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if it is not recorded
   */
  void readTransfers(UserId reader, List<Transfer> transfers) {
    read(
        reader,
        transfers.stream()
            .flatMap(
                transfer -> Stream.concat(Stream.of(transfer.id()), transfer.mandateIds().stream()))
            .distinct()
            .toList());
  }

  /**
   * Records that mandates are read, before anything is returned; without any nothing was read.
   *
   * @param reader who reads
   * @param subjects the IDs
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if it is not recorded
   */
  void read(UserId reader, List<String> subjects) {
    if (!subjects.isEmpty()) {
      events.record(event(reader, SecurityEventType.MANDATE_TRANSFERS_READ, subjects, Map.of()));
    }
  }

  /**
   * Records a change in its transaction.
   *
   * @param by who acts
   * @param action what happened
   * @param transferId the transfer
   * @param mandateIds the mandates concerned
   */
  void changed(UserId by, Action action, String transferId, List<String> mandateIds) {
    List<String> subjects = new ArrayList<>();
    subjects.add(transferId);
    subjects.addAll(mandateIds);
    events.recordInTransaction(
        event(
            by,
            SecurityEventType.MANDATE_TRANSFER_CHANGED,
            subjects,
            Map.of(
                SecurityEvent.DETAIL_ACTION,
                action.name(),
                SecurityEvent.DETAIL_COUNT,
                Integer.toString(mandateIds.size()))));
  }

  /**
   * Builds an event.
   *
   * @param user who acts
   * @param type the type
   * @param subjects the IDs
   * @param details constants and numbers only
   * @return the event
   */
  private SecurityEvent event(
      UserId user, SecurityEventType type, List<String> subjects, Map<String, String> details) {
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
   * The source address of the current request.
   *
   * @return the address, or null outside of a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }
}

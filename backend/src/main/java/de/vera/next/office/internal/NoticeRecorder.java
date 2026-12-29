package de.vera.next.office.internal;

import de.vera.next.mandate.MandateRemoved;
import de.vera.next.mandate.MandatesTransferred;
import de.vera.next.mandate.QueryAnswered;
import de.vera.next.mandate.TerminationChanged;
import de.vera.next.mandate.VersionClosed;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Turns the events of {@code mandate} into notices (046 research R1). Runs synchronously in the
 * transaction of the change, so a change and its notice are stored together or not at all (FR-005
 * to FR-007).
 */
@Component
@ConditionalOnWebApplication
class NoticeRecorder {

  /** Bytes of an ID: 128 random bits, so it can neither be guessed nor collide (T-G7). */
  private static final int ID_BYTES = 16;

  private final NoticeStore notices;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the component.
   *
   * @param notices the notices
   */
  NoticeRecorder(NoticeStore notices) {
    this.notices = notices;
  }

  /**
   * Reports a closed version (FR-005).
   *
   * @param closed the event
   */
  @EventListener
  void on(VersionClosed closed) {
    notices.insert(
        Notice.ofVersion(
            newId(),
            closed.mandateId(),
            closed.versionNumber(),
            NoticeKind.of(closed.kind()),
            closed.closedAt()));
  }

  /**
   * Reports a termination and its end (FR-006).
   *
   * @param changed the event
   */
  @EventListener
  void on(TerminationChanged changed) {
    notices.insert(
        Notice.ofVersion(
            newId(),
            changed.mandateId(),
            changed.versionNumber(),
            changed.terminated() ? NoticeKind.TERMINATED : NoticeKind.TERMINATION_LIFTED,
            changed.changedAt()));
  }

  /**
   * Replaces the notices of a deleted mandate by one that names only its number (FR-007); without
   * notices the office never heard of it.
   *
   * @param removed the event
   */
  @EventListener
  void on(MandateRemoved removed) {
    if (notices.removeAllOf(removed.mandateId())) {
      notices.insert(
          Notice.ofRemoval(
              newId(), removed.mandateId(), removed.mandateNumber(), removed.removedAt()));
    }
  }

  /**
   * Reports mandates that were handed over, with one notice for all of them (049 FR-019).
   *
   * @param transferred the event
   */
  @EventListener
  void on(MandatesTransferred transferred) {
    notices.insert(
        Notice.ofTransfer(
            newId(),
            new Notice.Transfer(
                transferred.from(),
                transferred.to(),
                transferred.reason(),
                transferred.mandates().stream()
                    .map(mandate -> new Notice.TransferredMandate(mandate.id(), mandate.number()))
                    .toList()),
            transferred.transferredAt()));
  }

  /**
   * Makes a notice new when its query is answered (FR-022).
   *
   * @param answered the event
   */
  @EventListener
  void on(QueryAnswered answered) {
    notices.answered(answered.noticeId());
  }

  /**
   * Creates a random ID.
   *
   * @return 22 characters Base64url
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}

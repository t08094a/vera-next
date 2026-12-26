package de.vera.next.mandate.internal.list;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.ListEntry;
import de.vera.next.mandate.internal.ListedMandates;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * List of the own mandates with filter, order and pages (028; contracts/api.md). The caller passes
 * the logged in trusted person; only her mandates are ever read (FR-015).
 *
 * <p>The mandates are decrypted and compared in memory; nothing about them is stored (FR-017). The
 * read is recorded before anything is returned, without the term (FR-016).
 */
@Service
public class MandateList {

  /** Detail of the read event when a term was set; the term itself is never recorded. */
  private static final String FILTERED = "FILTERED";

  private final ListedMandates mandates;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mandates reading of the mandates
   * @param limiter usage limits
   * @param events log of security events
   * @param clock time source
   */
  MandateList(ListedMandates mandates, UsageLimiter limiter, SecurityEventLog events, Clock clock) {
    this.mandates = mandates;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Counts a request towards the limit, before its body is read: refused and unreadable ones count
   * too, so they cannot flood the log (FR-018).
   *
   * @param account the logged in trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 lists in 10 minutes
   */
  public void count(UserId account) {
    limiter.consume(account, UsageKind.MANDATE_LIST);
  }

  /**
   * Lists the own mandates. The request is already counted.
   *
   * @param account the logged in trusted person
   * @param input the unchecked request
   * @return the page, already recorded as read
   * @throws de.vera.next.shared.ValidationFailedException if the input is not allowed
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public ListPage list(UserId account, ListRequest.Input input) {
    ListRequest request = ListRequest.of(input);
    Instant now = clock.instant();
    ListedMandates.Result read = mandates.read(account, request.status(), now);
    List<ListEntry> matching =
        read.entries().stream()
            .filter(new ListFilter(request.query()))
            .sorted(ListOrder.of(request.sort(), request.direction()))
            .toList();
    ListPage page = ListPage.of(matching, request, read.unreadable(), read.entries().size());
    record(account, page, request.query() != null, now);
    return page;
  }

  /**
   * Records the read with the IDs of the page (research R6).
   *
   * @param account the trusted person
   * @param page the page
   * @param filtered whether a term was set
   * @param now time of the read
   */
  private void record(UserId account, ListPage page, boolean filtered, Instant now) {
    events.record(
        new SecurityEvent(
            now,
            SecurityEventType.MANDATE_LIST_READ,
            account,
            sourceAddress(),
            CorrelationIds.current(),
            page.items().stream().map(ListEntry::id).toList(),
            null,
            filtered ? Map.of(SecurityEvent.DETAIL_SCOPE, FILTERED) : Map.of(),
            null));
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

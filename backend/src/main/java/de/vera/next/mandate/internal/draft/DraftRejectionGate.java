package de.vera.next.mandate.internal.draft;

import de.vera.next.shared.UserId;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Remembers when a rejected save of a draft was last recorded, so the security event {@code
 * INPUT_REJECTED} appears at most once per account, form and hour (025 FR-010): a form saves while
 * the user types, and one wrong character must not flood the log.
 *
 * <p>Kept in memory of the instance: after a restart an event may come once more, which is
 * harmless. The map is bounded; entries older than an hour are dropped when it grows.
 */
@Component
public class DraftRejectionGate {

  /** Interval of one event per target. */
  static final Duration INTERVAL = Duration.ofHours(1);

  /** Entries before old ones are dropped. */
  private static final int MAX_ENTRIES = 10_000;

  private final Map<String, Instant> recorded = new ConcurrentHashMap<>();

  /**
   * Tells whether a rejection is to be recorded now, and remembers it if so.
   *
   * @param account the account
   * @param form name of the form
   * @param now the current time
   * @return true for the first rejection of the target within an hour
   */
  public boolean shouldRecord(UserId account, String form, Instant now) {
    if (recorded.size() > MAX_ENTRIES) {
      recorded.values().removeIf(at -> !at.plus(INTERVAL).isAfter(now));
    }
    String key = account.value() + "|" + form;
    boolean[] record = {false};
    recorded.compute(
        key,
        (k, last) -> {
          if (last == null || !last.plus(INTERVAL).isAfter(now)) {
            record[0] = true;
            return now;
          }
          return last;
        });
    return record[0];
  }
}

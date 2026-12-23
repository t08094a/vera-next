package de.vera.next.trustedperson.internal;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.TrustedPersonContact;
import de.vera.next.trustedperson.TrustedPersonLine;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsStore.Stored;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Implements {@link TrustedPersonContact} for {@code mandate} (023 FR-003, FR-007, FR-011, research
 * R4, R5). Completeness needs the stored flag and a readable content; a content that cannot be
 * decrypted counts as incomplete and is recorded. The details are read once per call, so a document
 * never mixes two states of them.
 */
@Component
class TrustedPersonContactAdapter implements TrustedPersonContact {

  private final TrustedPersonDetailsStore store;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the adapter.
   *
   * @param store the stored details
   * @param events the security events
   * @param clock time source
   */
  TrustedPersonContactAdapter(
      TrustedPersonDetailsStore store, SecurityEventLog events, Clock clock) {
    this.store = store;
    this.events = events;
    this.clock = clock;
  }

  @Override
  public Optional<TrustedPersonLine> contact(UserId account) {
    return readable(account)
        .map(details ->
            new TrustedPersonLine(
                details.name(), details.phone(), details.mobile(), details.email()));
  }

  @Override
  public boolean complete(UserId account) {
    return readable(account).isPresent();
  }

  /**
   * Reads the complete details of an account.
   *
   * @param account the account
   * @return the details; empty if none are stored, they are incomplete or cannot be decrypted
   */
  private Optional<TrustedPersonDetails> readable(UserId account) {
    Optional<Stored> stored = store.find(account).filter(Stored::complete);
    if (stored.isEmpty()) {
      return Optional.empty();
    }
    try {
      return Optional.of(store.decrypt(stored.get()));
    } catch (RuntimeException unreadable) {
      UnreadableDetails.record(events, clock, account);
      return Optional.empty();
    }
  }
}

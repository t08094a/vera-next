package de.vera.next.trustedperson.internal;

import de.vera.next.identity.AccountContactSource;
import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsStore.Stored;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Implements {@link AccountContactSource} of {@code identity} (023 FR-005, research R6): name and
 * phone of trusted persons for the overview of accounts, nothing else of their details. Details
 * that cannot be decrypted are left out, so the overview shows „nicht gepflegt“; no security event
 * is written here, because the administrator, not the trusted person, reads, and a failing audit
 * store must not break the overview. The event arises when the person herself opens her details.
 */
@Component
class AccountContacts implements AccountContactSource {

  private static final org.slf4j.Logger LOG =
      org.slf4j.LoggerFactory.getLogger(AccountContacts.class);

  private final TrustedPersonDetailsStore store;

  /**
   * Creates the source.
   *
   * @param store the stored details
   */
  AccountContacts(TrustedPersonDetailsStore store) {
    this.store = store;
  }

  @Override
  public Map<UserId, Contact> contacts(Set<UserId> accounts) {
    Map<UserId, Contact> found = new HashMap<>();
    for (Map.Entry<UserId, Stored> stored : store.findAll(accounts).entrySet()) {
      if (!stored.getValue().complete()) {
        continue;
      }
      try {
        TrustedPersonDetails details = store.decrypt(stored.getValue());
        found.put(stored.getKey(), new Contact(details.name(), details.phone()));
      } catch (RuntimeException unreadable) {
        // Left out: shown as not stored (see the class comment).
        LOG.debug("account_contact_unreadable account={}", stored.getKey().value());
      }
    }
    return found;
  }
}

package de.vera.next.mandate.internal.transfer;

import de.vera.next.identity.AccountDirectory;
import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.TrustedPersonContact;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.text.Collator;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/** The people of a transfer: who can take over mandates, whose account is locked, and names. */
@Component
@ConditionalOnWebApplication
class TransferPeople {

  /** Shown if an account no longer exists. */
  private static final String UNKNOWN = "–";

  private final AccountDirectory accounts;
  private final TrustedPersonContact contacts;

  /**
   * Creates the component.
   *
   * @param accounts states and user names of accounts
   * @param contacts names and phone numbers of the trusted persons
   */
  TransferPeople(AccountDirectory accounts, TrustedPersonContact contacts) {
    this.accounts = accounts;
    this.contacts = contacts;
  }

  /**
   * Who can take over mandates (FR-002): approved, not locked, with name and phone.
   *
   * @param excluded who cannot be chosen here
   * @return the people by name
   */
  List<TransferView.Recipient> recipients(Set<UserId> excluded) {
    Collator german = Collator.getInstance(Locale.GERMAN);
    return accounts.availableTrustedPersons().stream()
        .filter(id -> !excluded.contains(id))
        .flatMap(id ->
            contacts
                .contact(id)
                .map(line -> new TransferView.Recipient(id.value(), line.name(), line.phone()))
                .stream())
        .sorted(
            Comparator.comparing(TransferView.Recipient::name, german)
                .thenComparing(TransferView.Recipient::id))
        .toList();
  }

  /**
   * Tells whether somebody can take over mandates, like {@link #recipients}.
   *
   * @param id the account
   * @return whether she can be chosen
   */
  boolean available(UserId id) {
    return accounts.availableTrustedPersons().contains(id) && contacts.contact(id).isPresent();
  }

  /**
   * Tells whether an account is locked (FR-013).
   *
   * @param id the account
   * @return whether an administrator or the operator locked it
   */
  boolean locked(UserId id) {
    return accounts.locked(id);
  }

  /**
   * The locked accounts.
   *
   * @return their IDs
   */
  Set<UserId> locked() {
    return accounts.lockedAccounts();
  }

  /**
   * The names of people, or user names while they have not stored one.
   *
   * @param ids the accounts
   * @return a name for each
   */
  Map<UserId, String> names(Collection<UserId> ids) {
    Map<UserId, String> names = new HashMap<>();
    Set<UserId> nameless = new HashSet<>();
    for (UserId id : Set.copyOf(ids)) {
      contacts
          .contact(id)
          .map(TrustedPersonLine::name)
          .ifPresentOrElse(name -> names.put(id, name), () -> nameless.add(id));
    }
    if (!nameless.isEmpty()) {
      Map<UserId, String> usernames = accounts.usernames(nameless);
      nameless.forEach(id -> names.put(id, usernames.getOrDefault(id, UNKNOWN)));
    }
    return names;
  }

  /**
   * The names of both people of transfers.
   *
   * @param transfers the transfers
   * @return a name for each person
   */
  Map<UserId, String> namesIn(List<Transfer> transfers) {
    return names(
        transfers.stream().flatMap(transfer -> Stream.of(transfer.from(), transfer.to())).toList());
  }
}

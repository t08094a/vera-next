package de.vera.next.mandate.internal.transfer;

import de.vera.next.identity.RecentReauthentication;
import de.vera.next.mandate.internal.TransferableMandates;
import de.vera.next.mandate.internal.transfer.TransferStaff.Member;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import java.text.Collator;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;

/**
 * Hands over the mandates of a trusted person who cannot act any more (049 US4): a Geschäftsführer
 * or an administrator offers the mandates of a locked account. Every operation checks the role,
 * counts towards a limit and records the read or the change. The administrator never gets the name
 * of a member (FR-014).
 */
@Service
@ConditionalOnWebApplication
public class AbsenceTransfers {

  private final TransferStaff staff;
  private final RecentReauthentication reauthentication;
  private final TransferOffers offers;
  private final TransferStore transfers;
  private final TransferableMandates mandates;
  private final TransferPeople people;
  private final TransferEvents events;
  private final UsageLimiter limiter;

  /**
   * Creates the service.
   *
   * @param staff the logged in Geschäftsführer or administrator
   * @param reauthentication whether the login was renewed
   * @param offers offers mandates and ends offers
   * @param transfers the transfers
   * @param mandates counts mandates
   * @param people names and states of accounts
   * @param events security events
   * @param limiter usage limits
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  AbsenceTransfers(
      TransferStaff staff,
      RecentReauthentication reauthentication,
      TransferOffers offers,
      TransferStore transfers,
      TransferableMandates mandates,
      TransferPeople people,
      TransferEvents events,
      UsageLimiter limiter) {
    this.staff = staff;
    this.reauthentication = reauthentication;
    this.offers = offers;
    this.transfers = transfers;
    this.mandates = mandates;
    this.people = people;
    this.events = events;
    this.limiter = limiter;
  }

  /**
   * The locked accounts with mandates and the transfers about them (FR-013, FR-016).
   *
   * @return people and transfers
   * @throws org.springframework.security.access.AccessDeniedException without a role for it
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public TransferView.Absences list() {
    Member member = readerWithinLimit();
    Set<UserId> locked = people.locked();
    List<Transfer> found = transfers.forStaff(locked);
    events.readTransfers(member.id(), found);
    Map<UserId, String> names = people.namesIn(found);
    return new TransferView.Absences(
        absent(locked), found.stream().map(transfer -> view(transfer, names)).toList());
  }

  /**
   * The mandates of a locked account and who can take them over (FR-014); names of members only for
   * a Geschäftsführer.
   *
   * @param from the locked account
   * @return the selection, without the caller among the people
   * @throws org.springframework.security.access.AccessDeniedException without a role for it
   * @throws StateConflictException {@code PERSON_NOT_LOCKED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public TransferView.Candidates candidates(@Nullable String from) {
    Member member = readerWithinLimit();
    UserId person = requireLocked(from);
    TransferView.Candidates found =
        offers.candidates(person, member.seesNames(), Set.of(person, member.id()));
    events.read(member.id(), found.mandates().stream().map(TransferView.Candidate::id).toList());
    return found;
  }

  /**
   * Offers mandates of a locked account (FR-013 to FR-015). Nobody can choose themselves.
   *
   * @param from the locked account
   * @param input the entered values
   * @param request the current request, for the renewed login
   * @return the open transfer
   * @throws org.springframework.security.access.AccessDeniedException without a role for it
   * @throws ReauthenticationRequiredException without renewed login
   * @throws ValidationFailedException wrong values
   * @throws de.vera.next.shared.UsageLimitExceededException after 50 changes of the day
   * @throws de.vera.next.shared.ResourceNotAccessibleException unless all mandates are hers
   * @throws StateConflictException {@code PERSON_NOT_LOCKED} or {@code ALREADY_OFFERED}
   */
  public TransferView offer(@Nullable String from, OfferInput input, HttpServletRequest request) {
    UserId actor = staff.current().id();
    if (OfferInput.missing(from)) {
      throw new ValidationFailedException(List.of(new FieldError("from", "REQUIRED")));
    }
    Optional<UserId> giver = OfferInput.account(from);
    OfferInput.Checked checked =
        input.checked(
            to -> !giver.equals(Optional.of(to)) && !to.equals(actor) && people.available(to));
    UserId person = requireLocked(from);
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      throw new ReauthenticationRequiredException();
    }
    limiter.consume(actor, UsageKind.TRANSFER_CHANGE);
    return view(
        offers.offer(
            new TransferOffers.Request(
                person, checked.to(), checked.reason(), checked.mandateIds(), actor, true)));
  }

  /**
   * Takes an offer back (FR-016): one made after an absence, or an open one of a locked account.
   *
   * @param id the transfer
   * @return the withdrawn transfer
   * @throws org.springframework.security.access.AccessDeniedException without a role for it
   * @throws de.vera.next.shared.UsageLimitExceededException after 50 changes of the day
   * @throws de.vera.next.shared.ResourceNotAccessibleException for any other transfer
   * @throws StateConflictException {@code TRANSFER_CLOSED}
   */
  public TransferView withdraw(String id) {
    UserId actor = staff.current().id();
    limiter.consume(actor, UsageKind.TRANSFER_CHANGE);
    return view(
        offers.end(
            id,
            actor,
            TransferStatus.WITHDRAWN,
            transfer -> transfer.offer().byStaff() || people.locked(transfer.from())));
  }

  /**
   * The caller, after counting a read.
   *
   * @return the member of the staff
   */
  private Member readerWithinLimit() {
    Member member = staff.current();
    limiter.consume(member.id(), UsageKind.TRANSFER_READ);
    return member;
  }

  /**
   * Checks that an account is locked. Unknown, malformed and unlocked accounts behave alike.
   *
   * @param from the entered ID
   * @return the account
   * @throws StateConflictException {@code PERSON_NOT_LOCKED}
   */
  private UserId requireLocked(@Nullable String from) {
    return OfferInput.account(from)
        .filter(people::locked)
        .orElseThrow(() -> new StateConflictException(TransferOffers.NOT_LOCKED));
  }

  /**
   * The locked accounts that still have mandates.
   *
   * @param locked the locked accounts
   * @return the people by name
   */
  private List<TransferView.AbsentPerson> absent(Set<UserId> locked) {
    Map<UserId, Long> counts = new LinkedHashMap<>();
    for (UserId id : locked) {
      long count = mandates.count(id);
      if (count > 0) {
        counts.put(id, count);
      }
    }
    Map<UserId, String> names = people.names(counts.keySet());
    Collator german = Collator.getInstance(Locale.GERMAN);
    return counts.entrySet().stream()
        .map(entry ->
            new TransferView.AbsentPerson(
                entry.getKey().value(), names.getOrDefault(entry.getKey(), ""), entry.getValue()))
        .sorted(
            Comparator.comparing(TransferView.AbsentPerson::name, german)
                .thenComparing(TransferView.AbsentPerson::id))
        .toList();
  }

  /**
   * Shows a transfer.
   *
   * @param transfer the transfer
   * @return the view
   */
  private TransferView view(Transfer transfer) {
    return view(transfer, people.namesIn(List.of(transfer)));
  }

  /**
   * Shows a transfer.
   *
   * @param transfer the transfer
   * @param names the names of both people
   * @return the view, without direction
   */
  private static TransferView view(Transfer transfer, Map<UserId, String> names) {
    return TransferView.of(
        transfer,
        null,
        names.getOrDefault(transfer.from(), ""),
        names.getOrDefault(transfer.to(), ""));
  }
}

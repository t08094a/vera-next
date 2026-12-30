package de.vera.next.mandate.internal.transfer;

import de.vera.next.identity.RecentReauthentication;
import de.vera.next.mandate.internal.TrustedPersons;
import de.vera.next.mandate.internal.transfer.TransferView.Direction;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;

/**
 * The transfers of the logged in trusted person (049 US1 to US3). Every operation checks the role,
 * counts towards a limit and records the read or the change; reads are recorded before anything is
 * returned (FR-020, FR-021).
 */
@Service
@ConditionalOnWebApplication
public class MandateTransfers {

  private final TrustedPersons trustedPersons;
  private final RecentReauthentication reauthentication;
  private final TransferOffers offers;
  private final TransferAcceptance acceptance;
  private final TransferStore transfers;
  private final TransferPeople people;
  private final TransferEvents events;
  private final UsageLimiter limiter;

  /**
   * Creates the service.
   *
   * @param trustedPersons the logged in trusted person
   * @param reauthentication whether the login was renewed
   * @param offers offers mandates and ends offers
   * @param acceptance accepts offers
   * @param transfers the transfers
   * @param people names and states of accounts
   * @param events security events
   * @param limiter usage limits
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  MandateTransfers(
      TrustedPersons trustedPersons,
      RecentReauthentication reauthentication,
      TransferOffers offers,
      TransferAcceptance acceptance,
      TransferStore transfers,
      TransferPeople people,
      TransferEvents events,
      UsageLimiter limiter) {
    this.trustedPersons = trustedPersons;
    this.reauthentication = reauthentication;
    this.offers = offers;
    this.acceptance = acceptance;
    this.transfers = transfers;
    this.people = people;
    this.events = events;
    this.limiter = limiter;
  }

  /**
   * The transfers from and to the caller (FR-008, FR-012).
   *
   * @return at most 200, open ones first, then the newest
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public List<TransferView> list() {
    UserId person = readerWithinLimit();
    List<Transfer> found = transfers.of(person);
    events.readTransfers(person, found);
    Map<UserId, String> names = people.namesIn(found);
    return found.stream().map(transfer -> view(transfer, person, names)).toList();
  }

  /**
   * Counts the offers that wait for the caller (FR-008). Names no mandate and is not recorded.
   *
   * @return the number
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   */
  public long countIncoming() {
    return transfers.countOpenTo(readerWithinLimit());
  }

  /**
   * The own mandates with their obstacles, and who can take them over (FR-001, FR-002, FR-004).
   *
   * @return the selection
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public TransferView.Candidates candidates() {
    UserId person = readerWithinLimit();
    TransferView.Candidates found = offers.candidates(person, true, Set.of(person));
    events.read(person, found.mandates().stream().map(TransferView.Candidate::id).toList());
    return found;
  }

  /**
   * Offers own mandates to another trusted person (FR-001 to FR-006). Nothing changes hands yet.
   *
   * @param input the entered values
   * @param request the current request, for the renewed login
   * @return the open transfer
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ReauthenticationRequiredException without renewed login
   * @throws de.vera.next.shared.ValidationFailedException wrong values
   * @throws de.vera.next.shared.UsageLimitExceededException after 50 changes of the day
   * @throws de.vera.next.shared.ResourceNotAccessibleException unless all mandates are own ones
   * @throws de.vera.next.shared.StateConflictException {@code MANDATE_UNSETTLED} or {@code
   *     ALREADY_OFFERED}
   */
  public TransferView offer(OfferInput input, HttpServletRequest request) {
    UserId person = trustedPersons.current();
    OfferInput.Checked checked = input.checked(to -> !to.equals(person) && people.available(to));
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      throw new ReauthenticationRequiredException();
    }
    limiter.consume(person, UsageKind.TRANSFER_CHANGE);
    return view(
        offers.offer(
            new TransferOffers.Request(
                person, checked.to(), checked.reason(), checked.mandateIds(), person, false)),
        person);
  }

  /**
   * Accepts an offer to the caller; she is responsible from then on (FR-007, FR-009, FR-010).
   *
   * @param id the transfer
   * @return the accepted transfer
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 50 changes of the day
   * @throws de.vera.next.shared.ResourceNotAccessibleException if it was not offered to her
   * @throws de.vera.next.shared.StateConflictException {@code TRANSFER_CLOSED}, {@code
   *     PERSON_NOT_LOCKED} or {@code NOTHING_TRANSFERABLE}
   */
  public TransferView accept(String id) {
    UserId person = changerWithinLimit();
    return view(acceptance.accept(id, person), person);
  }

  /**
   * Refuses an offer to the caller (FR-011).
   *
   * @param id the transfer
   * @return the refused transfer
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 50 changes of the day
   * @throws de.vera.next.shared.ResourceNotAccessibleException if it was not offered to her
   * @throws de.vera.next.shared.StateConflictException {@code TRANSFER_CLOSED}
   */
  public TransferView refuse(String id) {
    UserId person = changerWithinLimit();
    return view(
        offers.end(id, person, TransferStatus.REFUSED, transfer -> transfer.to().equals(person)),
        person);
  }

  /**
   * Takes back an offer of the caller's mandates, also one the staff made (FR-011).
   *
   * @param id the transfer
   * @return the withdrawn transfer
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 50 changes of the day
   * @throws de.vera.next.shared.ResourceNotAccessibleException if it is not about her mandates
   * @throws de.vera.next.shared.StateConflictException {@code TRANSFER_CLOSED}
   */
  public TransferView withdraw(String id) {
    UserId person = changerWithinLimit();
    return view(
        offers.end(
            id, person, TransferStatus.WITHDRAWN, transfer -> transfer.from().equals(person)),
        person);
  }

  /**
   * The caller, after counting a read.
   *
   * @return the trusted person
   */
  private UserId readerWithinLimit() {
    UserId person = trustedPersons.current();
    limiter.consume(person, UsageKind.TRANSFER_READ);
    return person;
  }

  /**
   * The caller, after counting a change.
   *
   * @return the trusted person
   */
  private UserId changerWithinLimit() {
    UserId person = trustedPersons.current();
    limiter.consume(person, UsageKind.TRANSFER_CHANGE);
    return person;
  }

  /**
   * Shows a transfer to the caller.
   *
   * @param transfer the transfer
   * @param person the caller
   * @return the view
   */
  private TransferView view(Transfer transfer, UserId person) {
    return view(transfer, person, people.namesIn(List.of(transfer)));
  }

  /**
   * Shows a transfer to the caller.
   *
   * @param transfer the transfer
   * @param person the caller
   * @param names the names of both people
   * @return the view
   */
  private static TransferView view(Transfer transfer, UserId person, Map<UserId, String> names) {
    return TransferView.of(
        transfer,
        transfer.to().equals(person) ? Direction.INCOMING : Direction.OUTGOING,
        names.getOrDefault(transfer.from(), ""),
        names.getOrDefault(transfer.to(), ""));
  }
}

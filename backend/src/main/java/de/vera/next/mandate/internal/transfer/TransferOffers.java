package de.vera.next.mandate.internal.transfer;

import de.vera.next.mandate.TransferReason;
import de.vera.next.mandate.internal.RandomIds;
import de.vera.next.mandate.internal.TransferableMandates;
import de.vera.next.mandate.internal.TransferableMandates.Candidate;
import de.vera.next.mandate.internal.TransferableMandates.Head;
import de.vera.next.mandate.internal.draft.DraftStore;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Offers mandates and takes offers back, for {@link MandateTransfers} and {@link AbsenceTransfers},
 * which check role and limits first.
 */
@Component
@ConditionalOnWebApplication
class TransferOffers {

  /** Refusal if a decision was made already. */
  static final String CLOSED = "TRANSFER_CLOSED";

  /** Refusal of the staff if the account is not locked (FR-013). */
  static final String NOT_LOCKED = "PERSON_NOT_LOCKED";

  private final TransferStore transfers;
  private final TransferableMandates mandates;
  private final DraftStore drafts;
  private final TransferPeople people;
  private final TransferEvents events;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param transfers the transfers
   * @param mandates the mandates
   * @param drafts the drafts of the former trusted person
   * @param people states and names of accounts
   * @param events security events
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  TransferOffers(
      TransferStore transfers,
      TransferableMandates mandates,
      DraftStore drafts,
      TransferPeople people,
      TransferEvents events,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.transfers = transfers;
    this.mandates = mandates;
    this.drafts = drafts;
    this.people = people;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * A checked offer.
   *
   * @param from the former trusted person
   * @param to the new trusted person
   * @param reason why
   * @param mandateIds the mandates, each once
   * @param by who offers them
   * @param byStaff whether for a locked account
   */
  record Request(
      UserId from,
      UserId to,
      TransferReason reason,
      List<String> mandateIds,
      UserId by,
      boolean byStaff) {}

  /**
   * The mandates of a trusted person with their obstacles, and who can take them over.
   *
   * @param from the trusted person
   * @param withNames whether the names of the members may be shown
   * @param excluded who cannot be chosen
   * @return the selection
   */
  TransferView.Candidates candidates(UserId from, boolean withNames, Set<UserId> excluded) {
    List<Candidate> found = mandates.candidates(from, withNames, clock.instant());
    Set<String> offered = transfers.offered(found.stream().map(Candidate::id).toList());
    Set<String> drafted = drafts.mandatesWithOpenDraftOf(from.value().toString());
    return new TransferView.Candidates(
        found.stream()
            .map(mandate -> {
              List<Obstacle> obstacles =
                  obstacles(mandate.openVersion(), drafted.contains(mandate.id()));
              if (offered.contains(mandate.id())) {
                obstacles.add(Obstacle.OFFERED);
              }
              return new TransferView.Candidate(
                  mandate.id(),
                  mandate.number(),
                  mandate.policyholderName(),
                  mandate.state(),
                  obstacles);
            })
            .toList(),
        people.recipients(excluded));
  }

  /**
   * What holds a mandate back while its trusted person can still settle it (FR-004).
   *
   * @param openVersion whether a version is open
   * @param openDraft whether there is a draft with input that is not saved
   * @return the obstacles; can be extended
   */
  static List<Obstacle> obstacles(boolean openVersion, boolean openDraft) {
    List<Obstacle> obstacles = new ArrayList<>();
    if (openVersion) {
      obstacles.add(Obstacle.OPEN_VERSION);
    }
    if (openDraft) {
      obstacles.add(Obstacle.DRAFT);
    }
    return obstacles;
  }

  /**
   * Stores an offer with its event.
   *
   * @param request the checked offer
   * @return the open transfer
   * @throws ResourceNotAccessibleException unless every mandate belongs to the former trusted
   *     person
   * @throws StateConflictException {@code PERSON_NOT_LOCKED}, {@code MANDATE_UNSETTLED} or {@code
   *     ALREADY_OFFERED}
   */
  Transfer offer(Request request) {
    String id = RandomIds.next();
    try {
      return Objects.requireNonNull(
          TransactionRetries.run(() -> transactions.execute(tx -> store(id, request))));
    } catch (DuplicateKeyException alreadyOffered) {
      // The index allows a mandate in one open transfer; its message names IDs, so it is dropped.
      throw new StateConflictException("ALREADY_OFFERED");
    }
  }

  /**
   * Checks and stores an offer; runs in its transaction.
   *
   * @param id the new ID
   * @param request the offer
   * @return the open transfer
   */
  private Transfer store(String id, Request request) {
    if (request.byStaff() && !people.locked(request.from())) {
      throw new StateConflictException(NOT_LOCKED);
    }
    List<Head> heads = mandates.heads(request.from(), request.mandateIds());
    if (heads.size() != request.mandateIds().size()) {
      throw new ResourceNotAccessibleException();
    }
    if (!request.byStaff()) {
      Set<String> drafted = drafts.mandatesWithOpenDraftOf(request.from().value().toString());
      if (heads.stream().anyMatch(head -> head.openVersion() || drafted.contains(head.id()))) {
        throw new StateConflictException("MANDATE_UNSETTLED");
      }
    }
    Transfer transfer =
        new Transfer(
            id,
            request.from(),
            request.to(),
            new Transfer.Offer(request.by(), request.byStaff(), request.reason(), clock.instant()),
            heads.stream().map(head -> new Transfer.Item(head.id(), head.number())).toList(),
            TransferStatus.OPEN,
            null);
    transfers.insert(transfer);
    events.changed(request.by(), TransferEvents.Action.OFFERED, id, transfer.mandateIds());
    return transfer;
  }

  /** Whether somebody may decide on a transfer. */
  @FunctionalInterface
  interface Permission {

    /**
     * Decides it from the stored transfer.
     *
     * @param transfer the transfer
     * @return whether the caller may
     */
    boolean allows(Transfer transfer);
  }

  /**
   * Ends an open transfer without changing any mandate.
   *
   * @param id the transfer
   * @param by who decides
   * @param status {@link TransferStatus#REFUSED} or {@link TransferStatus#WITHDRAWN}
   * @param permission whether the caller may; otherwise the transfer seems not to exist
   * @return the ended transfer
   * @throws ResourceNotAccessibleException if there is no such transfer for the caller
   * @throws StateConflictException {@code TRANSFER_CLOSED} if it is decided already
   */
  Transfer end(String id, UserId by, TransferStatus status, Permission permission) {
    return Objects.requireNonNull(
        TransactionRetries.run(() ->
            transactions.execute(tx -> {
              Transfer transfer = require(id, permission);
              if (!transfers.decide(
                  id, status, new Transfer.Decision(by, clock.instant(), List.of()))) {
                throw new StateConflictException(CLOSED);
              }
              events.changed(
                  by,
                  status == TransferStatus.REFUSED
                      ? TransferEvents.Action.REFUSED
                      : TransferEvents.Action.WITHDRAWN,
                  id,
                  transfer.mandateIds());
              return require(id, permission);
            })));
  }

  /**
   * Finds a transfer the caller may decide on; unknown, malformed and foreign IDs behave alike
   * (FR-021).
   *
   * @param id the ID
   * @param permission whether the caller may
   * @return the transfer
   * @throws ResourceNotAccessibleException if there is none
   */
  Transfer require(String id, Permission permission) {
    return transfers
        .find(id)
        .filter(permission::allows)
        .orElseThrow(ResourceNotAccessibleException::new);
  }
}

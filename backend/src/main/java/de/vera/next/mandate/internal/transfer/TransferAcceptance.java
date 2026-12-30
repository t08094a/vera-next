package de.vera.next.mandate.internal.transfer;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.mandate.MandatesTransferred;
import de.vera.next.mandate.internal.TransferableMandates;
import de.vera.next.mandate.internal.TransferableMandates.Head;
import de.vera.next.mandate.internal.draft.DraftStore;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Accepts a transfer (049 FR-007, FR-009, FR-010; research R4): one transaction in which everything
 * that can still change hands does, with its entry in the change log, or nothing at all.
 */
@Component
@ConditionalOnWebApplication
class TransferAcceptance {

  /** Kind of the changed object in the change log. */
  private static final String SUBJECT_TYPE = "MANDATE";

  /** Refusal if no mandate can change hands; the offer stays open. */
  private static final String NOTHING = "NOTHING_TRANSFERABLE";

  private final TransferOffers offers;
  private final TransferStore transfers;
  private final TransferableMandates mandates;
  private final DraftStore drafts;
  private final TransferPeople people;
  private final ChangeLog changeLog;
  private final TransferEvents events;
  private final ApplicationEventPublisher publisher;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param offers finds the offer
   * @param transfers the transfers
   * @param mandates the mandates
   * @param drafts the drafts of the former trusted person
   * @param people states of accounts
   * @param changeLog the change log
   * @param events security events
   * @param publisher tells the office in the transaction
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  TransferAcceptance(
      TransferOffers offers,
      TransferStore transfers,
      TransferableMandates mandates,
      DraftStore drafts,
      TransferPeople people,
      ChangeLog changeLog,
      TransferEvents events,
      ApplicationEventPublisher publisher,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.offers = offers;
    this.transfers = transfers;
    this.mandates = mandates;
    this.drafts = drafts;
    this.people = people;
    this.changeLog = changeLog;
    this.events = events;
    this.publisher = publisher;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Accepts an offer to the caller.
   *
   * @param id the transfer
   * @param to the new trusted person
   * @return the accepted transfer
   * @throws de.vera.next.shared.ResourceNotAccessibleException if it was not offered to her
   * @throws StateConflictException {@code TRANSFER_CLOSED}, {@code PERSON_NOT_LOCKED} or {@code
   *     NOTHING_TRANSFERABLE}
   */
  Transfer accept(String id, UserId to) {
    try {
      return Objects.requireNonNull(
          TransactionRetries.run(() -> transactions.execute(tx -> acceptOnce(id, to))));
    } catch (DuplicateKeyException sameForm) {
      // Two mandates created with the same form cannot belong to one person (001 FR-021). That only
      // happens if a form is sent again after its mandate was handed over.
      throw new StateConflictException(NOTHING);
    }
  }

  /**
   * Accepts an offer; runs in the transaction.
   *
   * @param id the transfer
   * @param to the new trusted person
   * @return the accepted transfer
   */
  private Transfer acceptOnce(String id, UserId to) {
    Transfer transfer = offers.require(id, found -> found.to().equals(to));
    if (transfer.status() != TransferStatus.OPEN) {
      throw new StateConflictException(TransferOffers.CLOSED);
    }
    if (transfer.offer().byStaff() && !people.locked(transfer.from())) {
      throw new StateConflictException(TransferOffers.NOT_LOCKED);
    }
    Sorted sorted = sort(transfer);
    if (sorted.moving().isEmpty()) {
      throw new StateConflictException(NOTHING);
    }
    Instant now = clock.instant();
    if (!transfers.decide(
        id, TransferStatus.ACCEPTED, new Transfer.Decision(to, now, sorted.keptBack()))) {
      throw new StateConflictException(TransferOffers.CLOSED);
    }
    hand(transfer, sorted.moving(), now);
    return offers.require(id, found -> true);
  }

  /**
   * What changes hands and what stays.
   *
   * @param moving the mandates that go
   * @param keptBack the others with their obstacle
   */
  private record Sorted(List<Head> moving, List<Transfer.Kept> keptBack) {}

  /**
   * Checks every offered mandate again (FR-009). After an absence nobody can settle versions and
   * drafts, so they hold nothing back (FR-015).
   *
   * @param transfer the transfer
   * @return what goes and what stays
   */
  private Sorted sort(Transfer transfer) {
    Map<String, Head> heads =
        mandates.heads(transfer.from(), transfer.mandateIds()).stream()
            .collect(Collectors.toMap(Head::id, Function.identity()));
    boolean settled = !transfer.offer().byStaff();
    Set<String> drafted =
        settled ? drafts.mandatesWithOpenDraftOf(transfer.from().value().toString()) : Set.of();
    List<Head> moving = new ArrayList<>();
    List<Transfer.Kept> keptBack = new ArrayList<>();
    for (Transfer.Item item : transfer.mandates()) {
      Head head = heads.get(item.id());
      if (head == null) {
        keptBack.add(new Transfer.Kept(item.number(), Obstacle.NOT_AVAILABLE));
        continue;
      }
      List<Obstacle> obstacles =
          TransferOffers.obstacles(settled && head.openVersion(), drafted.contains(head.id()));
      if (obstacles.isEmpty()) {
        moving.add(head);
      } else {
        keptBack.add(new Transfer.Kept(item.number(), obstacles.getFirst()));
      }
    }
    return new Sorted(moving, keptBack);
  }

  /**
   * Hands the mandates over with everything that belongs to it: drafts, change log, security event
   * and notice to the office.
   *
   * @param transfer the transfer
   * @param moving the mandates that go
   * @param now the time
   */
  private void hand(Transfer transfer, List<Head> moving, Instant now) {
    List<String> ids = moving.stream().map(Head::id).toList();
    mandates.move(
        new TransferableMandates.Move(transfer.from(), transfer.to(), transfer.offer().byStaff()),
        ids,
        now);
    drafts.removeAllOf(ids);
    for (Head head : moving) {
      changeLog.record(entry(transfer, head, now));
    }
    events.changed(transfer.to(), TransferEvents.Action.ACCEPTED, transfer.id(), ids);
    publisher.publishEvent(
        new MandatesTransferred(
            transfer.from(),
            transfer.to(),
            transfer.offer().reason(),
            moving.stream()
                .map(head -> new MandatesTransferred.Mandate(head.id(), head.number()))
                .toList(),
            now));
  }

  /**
   * The entry in the change log of a mandate (FR-018).
   *
   * @param transfer the transfer
   * @param head the mandate
   * @param now the time
   * @return the entry
   */
  private static ChangeRecord entry(Transfer transfer, Head head, Instant now) {
    return new ChangeRecord(
        ChangeActor.user(transfer.to()),
        SUBJECT_TYPE,
        head.id(),
        ChangeAction.TRANSFERRED,
        List.of(
            new FieldChange("ownerId", transfer.from().toString(), transfer.to().toString()),
            new FieldChange("transferReason", null, transfer.offer().reason().name()),
            new FieldChange("transferredBy", null, transfer.offer().by().toString())),
        head.dataKey(),
        Map.of(),
        now);
  }
}

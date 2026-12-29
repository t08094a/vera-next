package de.vera.next.mandate.internal.transfer;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The transfers (049 data-model.md: mandate_transfers). An index allows a mandate in one open
 * transfer only, and a decision is conditional on the transfer being open, so concurrent requests
 * never both succeed (FR-005, FR-011).
 */
@Component
public class TransferStore {

  /** Name of the collection. */
  public static final String COLLECTION = "mandate_transfers";

  /** Time a decided transfer is kept: two years like read accesses (docs/data-retention.md, D5). */
  static final Duration KEPT = Duration.ofDays(731);

  /** Most transfers of a list; a technical limit. */
  static final int MAX_LISTED = 200;

  private static final String MANDATE_IDS = Transfer.MANDATES + ".id";

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo the template; joins a running transaction
   */
  TransferStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Creates the collection and its indexes; idempotent.
   *
   * @param mongo the template
   */
  public static void createIndexes(MongoTemplate mongo) {
    // The collection exists before the first transaction writes to it.
    if (!mongo.collectionExists(COLLECTION)) {
      mongo.createCollection(COLLECTION);
    }
    IndexOperations indexes = mongo.indexOps(COLLECTION);
    indexes.createIndex(
        new Index()
            .named("one_open_transfer_per_mandate")
            .on(MANDATE_IDS, Sort.Direction.ASC)
            .unique()
            .partial(PartialIndexFilter.of(where(Transfer.STATUS).is(TransferStatus.OPEN.name()))));
    for (String field : List.of(Transfer.FROM, Transfer.TO, Transfer.BY_STAFF)) {
      indexes.createIndex(
          new Index().on(field, Sort.Direction.ASC).on(Transfer.OFFERED_AT, Sort.Direction.DESC));
    }
    indexes.createIndex(
        new Index().on(Transfer.EXPIRES_AT, Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
  }

  /**
   * Stores a new transfer.
   *
   * @param transfer the open transfer
   * @throws org.springframework.dao.DuplicateKeyException if one of its mandates is part of another
   *     open transfer
   */
  void insert(Transfer transfer) {
    mongo.insert(transfer.toBson(), COLLECTION);
  }

  /**
   * Finds a transfer.
   *
   * @param id the ID
   * @return the transfer, if there is one
   */
  Optional<Transfer> find(String id) {
    return Optional.ofNullable(mongo.findById(id, Document.class, COLLECTION))
        .map(Transfer::fromBson);
  }

  /**
   * The transfers from and to a trusted person.
   *
   * @param person the account
   * @return at most {@value #MAX_LISTED}, open ones first, then the newest
   */
  List<Transfer> of(UserId person) {
    return listed(
        new Criteria()
            .orOperator(
                where(Transfer.FROM).is(person.value()), where(Transfer.TO).is(person.value())));
  }

  /**
   * The transfers for Geschäftsführer and administrator (FR-016): all offered after an absence, and
   * the open ones of locked accounts.
   *
   * @param locked the locked accounts
   * @return at most {@value #MAX_LISTED}, open ones first, then the newest
   */
  List<Transfer> forStaff(Set<UserId> locked) {
    return listed(
        new Criteria()
            .orOperator(
                where(Transfer.BY_STAFF).is(true),
                where(Transfer.FROM)
                    .in(locked.stream().map(UserId::value).toList())
                    .and(Transfer.STATUS)
                    .is(TransferStatus.OPEN.name())));
  }

  /**
   * Counts the open transfers to a trusted person.
   *
   * @param to the account
   * @return the number
   */
  long countOpenTo(UserId to) {
    return mongo.count(Query.query(open(where(Transfer.TO).is(to.value()))), COLLECTION);
  }

  /**
   * Which mandates are part of an open transfer.
   *
   * @param mandateIds the mandates to look for
   * @return the IDs of those that are
   */
  Set<String> offered(Collection<String> mandateIds) {
    Query query = Query.query(open(where(MANDATE_IDS).in(mandateIds)));
    query.fields().include(MANDATE_IDS);
    return mongo.find(query, Document.class, COLLECTION).stream()
        .flatMap(found -> found.getList(Transfer.MANDATES, Document.class).stream())
        .map(item -> item.getString("id"))
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * Decides an open transfer; it then expires after {@link #KEPT}.
   *
   * @param id the transfer
   * @param status how it ends
   * @param decision who decided and what stayed behind
   * @return whether it was still open
   */
  boolean decide(String id, TransferStatus status, Transfer.Decision decision) {
    Update update =
        new Update()
            .set(Transfer.STATUS, status.name())
            .set(Transfer.DECIDED_BY, decision.by().value())
            .set(Transfer.DECIDED_AT, Date.from(decision.at()))
            .set(Transfer.EXPIRES_AT, Date.from(decision.at().plus(KEPT)));
    if (status == TransferStatus.ACCEPTED) {
      update.set(Transfer.KEPT_BACK, Transfer.toBson(decision.keptBack()));
    }
    return mongo
            .updateFirst(Query.query(open(where("_id").is(id))), update, COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Restricts a selection to open transfers.
   *
   * @param selected the selection
   * @return the criteria
   */
  private static Criteria open(Criteria selected) {
    return selected.and(Transfer.STATUS).is(TransferStatus.OPEN.name());
  }

  /**
   * Reads selected transfers, the open ones before the decided ones, so a waiting offer never hides
   * behind them.
   *
   * @param selected the selection
   * @return the transfers
   */
  private List<Transfer> listed(Criteria selected) {
    String open = TransferStatus.OPEN.name();
    List<Transfer> found =
        new ArrayList<>(
            page(selected, where(Transfer.STATUS).is(open), Transfer.OFFERED_AT, MAX_LISTED));
    int left = MAX_LISTED - found.size();
    if (left > 0) {
      found.addAll(page(selected, where(Transfer.STATUS).ne(open), Transfer.DECIDED_AT, left));
    }
    return List.copyOf(found);
  }

  /**
   * Reads the newest of the selected transfers.
   *
   * @param selected the selection
   * @param status which status they have
   * @param newestBy the time that orders them
   * @param limit the most to read, at least 1
   * @return the transfers, newest first
   */
  private List<Transfer> page(Criteria selected, Criteria status, String newestBy, int limit) {
    Query query =
        Query.query(new Criteria().andOperator(selected, status))
            .with(Sort.by(Sort.Order.desc(newestBy), Sort.Order.asc("_id")))
            .limit(limit);
    return mongo.find(query, Document.class, COLLECTION).stream().map(Transfer::fromBson).toList();
  }
}

package de.vera.next.catalog.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/** Reading and writing of the proposals (048 data-model.md: position_template_proposals). */
@Component
class ProposalStore {

  /** Collection of the proposals. */
  static final String COLLECTION = "position_template_proposals";

  /** Field of the trusted person. */
  static final String PROPOSED_BY = "proposedBy";

  /** Field of the time of the proposal. */
  static final String PROPOSED_AT = "proposedAt";

  /** Field of the position that exists only while the proposal is open; unique. */
  static final String OPEN_POSITION = "openPositionId";

  /** Field of the state. */
  static final String STATUS = "status";

  /** Field of who decided. */
  static final String DECIDED_BY = "decidedBy";

  /** Field of the time of the decision. */
  static final String DECIDED_AT = "decidedAt";

  /** Field of the template of an accepted or merged proposal. */
  static final String TEMPLATE_ID = "templateId";

  /** Field of the reason of a rejection. */
  static final String REASON = "reason";

  /** Field that tells whether the trusted person has seen the decision. */
  static final String SEEN = "seen";

  /** Field of the end, for the TTL index. */
  static final String EXPIRES_AT = "expiresAt";

  /** Lifetime after the proposal and again after the decision (FR-026). */
  static final Duration LIFETIME = TemplateHistory.LIFETIME;

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  ProposalStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores an open proposal.
   *
   * @param proposal the proposal
   * @throws org.springframework.dao.DuplicateKeyException if one for the position is open
   */
  void insert(Proposal proposal) {
    mongo.insert(
        proposal.toDocument().append(EXPIRES_AT, Date.from(proposal.proposedAt().plus(LIFETIME))),
        COLLECTION);
  }

  /**
   * Finds a proposal.
   *
   * @param id the ID
   * @return the proposal, if it exists
   */
  Optional<Proposal> find(String id) {
    return Optional.ofNullable(mongo.findById(id, Document.class, COLLECTION)).map(Proposal::from);
  }

  /**
   * Whether a proposal for a position is open.
   *
   * @param positionId the position
   * @return {@code true} if one is
   */
  boolean isOpen(String positionId) {
    return mongo.exists(Query.query(where(OPEN_POSITION).is(positionId)), COLLECTION);
  }

  /**
   * Stores the decision, if the proposal is still open.
   *
   * @param id the ID
   * @param status the new state
   * @param decision the decision
   * @return whether the proposal was open
   */
  boolean decide(String id, ProposalStatus status, Proposal.Decision decision) {
    Update update =
        new Update()
            .set(STATUS, status.name())
            .set(DECIDED_BY, decision.by().value())
            .set(DECIDED_AT, Date.from(decision.at()))
            .set(SEEN, false)
            .set(EXPIRES_AT, Date.from(decision.at().plus(LIFETIME)))
            .unset(OPEN_POSITION);
    if (decision.templateId() != null) {
      update.set(TEMPLATE_ID, decision.templateId());
    }
    if (decision.reason() != null) {
      update.set(REASON, decision.reason());
    }
    Query open = Query.query(where("_id").is(id).and(STATUS).is(ProposalStatus.OPEN.name()));
    return mongo.updateFirst(open, update, COLLECTION).getMatchedCount() == 1;
  }

  /**
   * Removes an open proposal of a trusted person.
   *
   * @param id the ID
   * @param owner the trusted person
   * @return whether there was one
   */
  boolean removeOpen(String id, UserId owner) {
    Query open =
        Query.query(
            where("_id")
                .is(id)
                .and(PROPOSED_BY)
                .is(owner.value())
                .and(STATUS)
                .is(ProposalStatus.OPEN.name()));
    return mongo.remove(open, COLLECTION).getDeletedCount() == 1;
  }

  /**
   * Lists the proposals of a trusted person.
   *
   * @param owner the trusted person
   * @param limit the most proposals
   * @return the newest first
   */
  List<Proposal> own(UserId owner, int limit) {
    return find(
        Query.query(where(PROPOSED_BY).is(owner.value()))
            .with(Sort.by(Sort.Direction.DESC, PROPOSED_AT, "_id"))
            .limit(limit));
  }

  /**
   * Counts the decisions a trusted person has not seen yet.
   *
   * @param owner the trusted person
   * @return the number
   */
  long countUnseen(UserId owner) {
    return mongo.count(unseen(owner), COLLECTION);
  }

  /**
   * Marks the decisions on the proposals of a trusted person as seen.
   *
   * @param owner the trusted person
   */
  void markSeen(UserId owner) {
    mongo.updateMulti(unseen(owner), Update.update(SEEN, true), COLLECTION);
  }

  /**
   * Counts the open or the decided proposals of everybody.
   *
   * @param open whether to count the open ones
   * @return the number
   */
  long count(boolean open) {
    return mongo.count(Query.query(state(open)), COLLECTION);
  }

  /**
   * Lists the open or the decided proposals of everybody.
   *
   * @param open whether to list the open ones, oldest first; else the decided ones, newest first
   * @param page the page, from 0
   * @param size the size of a page
   * @return the proposals
   */
  List<Proposal> page(boolean open, int page, int size) {
    Sort.Direction direction = open ? Sort.Direction.ASC : Sort.Direction.DESC;
    return find(
        Query.query(state(open))
            .with(Sort.by(direction, open ? PROPOSED_AT : DECIDED_AT, "_id"))
            .skip((long) page * size)
            .limit(size));
  }

  /**
   * Selects by state.
   *
   * @param open whether to select the open ones
   * @return the criteria
   */
  private static Criteria state(boolean open) {
    String name = ProposalStatus.OPEN.name();
    return open ? where(STATUS).is(name) : where(STATUS).ne(name);
  }

  /**
   * Selects the decisions a trusted person has not seen.
   *
   * @param owner the trusted person
   * @return the query
   */
  private static Query unseen(UserId owner) {
    return Query.query(where(PROPOSED_BY).is(owner.value()).and(SEEN).is(false));
  }

  /**
   * Runs a query.
   *
   * @param query the query
   * @return the proposals
   */
  private List<Proposal> find(Query query) {
    return mongo.find(query, Document.class, COLLECTION).stream().map(Proposal::from).toList();
  }
}

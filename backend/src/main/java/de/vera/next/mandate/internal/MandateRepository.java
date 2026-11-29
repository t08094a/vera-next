package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import java.util.Optional;
import java.util.UUID;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/**
 * Collection {@code mandates} (data-model.md: mandates).
 *
 * <p>Every read filters by the responsible trusted person, so a foreign mandate is never loaded
 * (FR-010, FR-013). There is no remove operation.
 */
@Repository
class MandateRepository {

  /** Name of the collection. */
  static final String COLLECTION = "mandates";

  private final MongoTemplate mongo;

  /**
   * Creates the repository.
   *
   * @param mongo the template; joins a running transaction
   */
  MandateRepository(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores a new mandate.
   *
   * @param mandate the mandate
   * @throws org.springframework.dao.DuplicateKeyException if number or creation request exist
   */
  void insert(MandateDocument mandate) {
    mongo.insert(mandate.toBson(), COLLECTION);
  }

  /**
   * Finds the mandate created by a form of the trusted person, in any status.
   *
   * @param owner the trusted person
   * @param creationRequestId the ID of the form
   * @return the mandate, if any
   */
  Optional<MandateDocument> findByCreationRequest(UserId owner, UUID creationRequestId) {
    Document found =
        mongo.findOne(
            Query.query(
                where("ownerId").is(owner.value()).and("creationRequestId").is(creationRequestId)),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(found).map(MandateDocument::fromBson);
  }
}

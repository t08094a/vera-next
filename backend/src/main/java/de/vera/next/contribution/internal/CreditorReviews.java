package de.vera.next.contribution.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import java.time.Clock;
import java.util.Date;
import org.bson.Document;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Notice after a change of the creditor details (009 FR-007; research R7).
 *
 * <p>Every administrator and every holder of the role „Lastschrift“ who did not make the change
 * sees it until they confirm that they checked the details. A file can only be created once the
 * current details were confirmed by someone other than the person who changed them.
 */
@ConditionalOnWebApplication
@Component
public class CreditorReviews {

  private final MongoTemplate mongo;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param clock time source
   */
  CreditorReviews(MongoTemplate mongo, Clock clock) {
    this.mongo = mongo;
    this.clock = clock;
  }

  /**
   * Tells whether a person still has to check a change of the creditor details.
   *
   * @param settings the stored settings
   * @param person the person
   * @return {@code true} if a change by someone else is not confirmed yet
   */
  public boolean pending(StoredSettings settings, UserId person) {
    String id = person.value().toString();
    if (settings.creditorVersion() == 0 || id.equals(settings.creditorChangedBy())) {
      return false;
    }
    return confirmed(id) < settings.creditorVersion();
  }

  /**
   * Tells whether a person may create a file with the current creditor details: no notice pending
   * for them, and if they changed the details themselves, someone else confirmed them.
   *
   * @param settings the stored settings
   * @param person the person
   * @return {@code true} if checked by a second person
   */
  public boolean checkedByOthers(StoredSettings settings, UserId person) {
    if (settings.creditorVersion() == 0) {
      return false;
    }
    String id = person.value().toString();
    if (!id.equals(settings.creditorChangedBy())) {
      return !pending(settings, person);
    }
    return mongo.exists(
        Query.query(where("_id").ne(id).and("creditorVersion").gte(settings.creditorVersion())),
        ContributionCollections.REVIEWS);
  }

  /**
   * Records that a person checked the creditor details at a version; a lower version never replaces
   * a higher one.
   *
   * @param person the person
   * @param version the version they checked
   */
  public void confirm(UserId person, long version) {
    mongo.upsert(
        Query.query(where("_id").is(person.value().toString())),
        new Update().max("creditorVersion", version).set("reviewedAt", Date.from(clock.instant())),
        ContributionCollections.REVIEWS);
  }

  /**
   * Reads the version a person confirmed.
   *
   * @param id the account ID as text
   * @return the version, or -1
   */
  private long confirmed(String id) {
    Document review = mongo.findById(id, Document.class, ContributionCollections.REVIEWS);
    return review == null ? -1 : review.get("creditorVersion", Number.class).longValue();
  }
}

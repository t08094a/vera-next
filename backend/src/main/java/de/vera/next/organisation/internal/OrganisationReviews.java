package de.vera.next.organisation.internal;

import de.vera.next.organisation.internal.OrganisationStore.StoredOrganisation;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.util.Date;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Notice to the other administrators after each change of the organisation (risk R-19): every
 * administrator who did not make the last change sees it until they confirm that they checked the
 * details. VERA sends no mail; the notice is shown in the administration.
 *
 * <p>One small document per administrator holds the highest version they confirmed; nothing else.
 */
@Component
public class OrganisationReviews {

  private final MongoTemplate mongo;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param clock time source
   */
  OrganisationReviews(MongoTemplate mongo, Clock clock) {
    this.mongo = mongo;
    this.clock = clock;
  }

  /**
   * Tells whether an administrator still has to check a change. The creation (version 0) and the
   * administrator's own change need no check.
   *
   * @param organisation the stored organisation
   * @param administrator the administrator
   * @return {@code true} if a change by someone else is not confirmed yet
   */
  public boolean pending(StoredOrganisation organisation, UserId administrator) {
    String id = administrator.value().toString();
    if (organisation.version() == 0 || id.equals(organisation.lastChangedBy())) {
      return false;
    }
    Document review = mongo.findById(id, Document.class, OrganisationCollections.REVIEWS);
    long reviewed = review == null ? -1 : review.get("version", Number.class).longValue();
    return reviewed < organisation.version();
  }

  /**
   * Records that an administrator checked the organisation at a version; a lower version never
   * replaces a higher one.
   *
   * @param administrator the administrator
   * @param version the version they checked
   */
  public void confirm(UserId administrator, long version) {
    mongo.upsert(
        Query.query(Criteria.where("_id").is(administrator.value().toString())),
        new Update().max("version", version).set("reviewedAt", Date.from(clock.instant())),
        OrganisationCollections.REVIEWS);
  }
}

package de.vera.next.organisation.localdev;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.organisation.internal.OrganisationCollections;
import java.time.Clock;
import java.util.Date;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * Creates the local test organisation and its letterhead unless they exist (006 tasks.md T019,
 * research R9, FR-017; 021 FR-021), so that invitation codes and mandates can be created right
 * away. All values are invented. {@code VERA_SEED=none} creates nothing, for the first setup of an
 * empty instance. Only in profile {@code local}, never in the production artifact.
 */
@Component
@Profile("local")
@Order(0) // before the retention test data: without letterhead no mandate is created (021 FR-021)
class LocalOrganisationSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(LocalOrganisationSeeder.class);

  /** Value of {@code VERA_SEED} that switches the test data off. */
  private static final String NONE = "none";

  /** Who created the test organisation, as shown on the page of the organisation. */
  private static final String SEEDER = "testdaten";

  private final MongoTemplate mongo;
  private final Clock clock;
  private final String mode;

  /**
   * Creates the seeder.
   *
   * @param mongo database access
   * @param clock time source
   * @param mode {@code VERA_SEED}
   */
  LocalOrganisationSeeder(
      MongoTemplate mongo, Clock clock, @Value("${vera.seed.mode:default}") String mode) {
    this.mongo = mongo;
    this.clock = clock;
    this.mode = mode;
  }

  /**
   * Creates the test organisation if none exists.
   *
   * @param args the application arguments
   */
  @Override
  public void run(ApplicationArguments args) {
    if (NONE.equals(mode)) {
      return;
    }
    Date now = Date.from(clock.instant());
    Document organisation =
        new Document("_id", OrganisationCollections.ID)
            .append("name", "Förderverein der Testfeuerwehr (lokal)")
            .append("shortName", "Testverein")
            .append(
                "accessContact",
                new Document("label", "Geschäftsstelle")
                    .append("email", "zugang@example.org")
                    .append("phone", "+49 911 123456"))
            .append("version", 0L)
            .append("createdAt", now)
            .append("createdBy", SEEDER)
            .append("createdByName", SEEDER)
            .append("lastChangedAt", now)
            .append("lastChangedBy", SEEDER)
            .append("lastChangedByName", SEEDER);
    insertOnce(organisation, "local_test_organisation_created");
    Document letterhead =
        new Document("_id", OrganisationCollections.LETTERHEAD_ID)
            .append("version", 1L)
            .append("website", "www.example.org")
            .append("managerName", "Gerda Geschäftsführung")
            .append("officeAddress", "Beispielweg 1\n12345 Musterstadt")
            .append("officePhone", "+49 911 123456")
            .append("chairman", "Max Vorsitz")
            .append("board", "Anna Zweit")
            .append("bankAccountHolder", "Förderverein der Testfeuerwehr")
            .append("bankIban", "DE02120300000000202051")
            .append("bankName", "Beispielbank")
            .append("mutualityText", LetterheadValues.DEFAULT_MUTUALITY_TEXT)
            .append("taxNoticeText", LetterheadValues.DEFAULT_TAX_NOTICE_TEXT)
            .append("receiptText", LetterheadValues.DEFAULT_RECEIPT_TEXT)
            .append("lastChangedAt", now)
            .append("lastChangedBy", SEEDER)
            .append("lastChangedByName", SEEDER);
    insertOnce(letterhead, "local_test_letterhead_created");
  }

  /**
   * Inserts a document of the organisation unless it exists.
   *
   * @param document the document
   * @param event the log event after the insert
   */
  private void insertOnce(Document document, String event) {
    try {
      mongo.getCollection(OrganisationCollections.ORGANISATION).insertOne(document);
      LOG.info(event);
    } catch (MongoWriteException failure) {
      if (failure.getError().getCategory() != ErrorCategory.DUPLICATE_KEY) {
        throw failure;
      }
      // Created in an earlier start or by an administrator; the seeder never changes it.
    }
  }
}

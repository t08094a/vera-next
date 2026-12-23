package de.vera.next.trustedperson.localdev;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.internal.TrustedPersonDetails;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsStore;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Gives every seeded trusted person invented details, name and phone, unless she has some (023
 * research R10): without them no mandate can be created (FR-007). The account {@code e2e.95} stays
 * without details for the E2E test of the feature. The seeded accounts have not completed their
 * setup yet, so they are read from {@code accounts} like in the other seeders of test data, not
 * through the directory of approved accounts. {@code VERA_SEED=none} creates nothing. Only in
 * profile {@code local}, never in the production artifact.
 */
@Component
@Profile("local")
@Order(2) // after the accounts, before the retention test data, which creates mandates
class LocalTrustedPersonSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(LocalTrustedPersonSeeder.class);

  /** Value of {@code VERA_SEED} that switches the test data off. */
  private static final String NONE = "none";

  /** Accounts that stay without details, for the E2E test of feature 023. */
  private static final Set<String> WITHOUT_DETAILS = Set.of("e2e.95");

  /** Invented phone number of every seeded trusted person. */
  private static final String PHONE = "+49 911 000000";

  private final MongoTemplate mongo;
  private final TrustedPersonDetailsStore store;
  private final Clock clock;
  private final String mode;

  /**
   * Creates the seeder.
   *
   * @param mongo the database, for the seeded accounts
   * @param store the details
   * @param clock time source
   * @param mode {@code VERA_SEED}
   */
  LocalTrustedPersonSeeder(
      MongoTemplate mongo,
      TrustedPersonDetailsStore store,
      Clock clock,
      @Value("${vera.seed.mode:default}") String mode) {
    this.mongo = mongo;
    this.store = store;
    this.clock = clock;
    this.mode = mode;
  }

  /**
   * Stores name and phone of each trusted person without details.
   *
   * @param args the application arguments
   */
  @Override
  public void run(ApplicationArguments args) {
    if (NONE.equals(mode)) {
      return;
    }
    Instant now = clock.instant();
    int created = 0;
    Query trustedPersons = Query.query(where("roles").is("TRUSTED_PERSON"));
    trustedPersons.fields().include("_id", "username");
    for (Document account : mongo.find(trustedPersons, Document.class, "accounts")) {
      String username = account.getString("username");
      if (WITHOUT_DETAILS.contains(username)) {
        continue;
      }
      TrustedPersonDetails details =
          new TrustedPersonDetails("Test " + username, PHONE, null, null, null, null);
      if (store.seedIfAbsent(new UserId(account.get("_id", UUID.class)), details, now)) {
        created++;
      }
    }
    LOG.info("local_trusted_person_details_created count={}", created);
  }
}

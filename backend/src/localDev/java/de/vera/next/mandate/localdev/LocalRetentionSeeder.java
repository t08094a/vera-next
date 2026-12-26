package de.vera.next.mandate.localdev;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.internal.MandateService;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.ContactInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Creates archived mandates and an erroneous mandate deleted long ago for the end-to-end tests of
 * the retention run (004 tasks.md T039, quickstart.md: Voraussetzungen).
 *
 * <p>For each trusted person of {@code VERA_SEED_RETENTION_OWNERS} it creates, relative to the
 * current year J in Berlin: a mandate ended in J−12 (due for erasure), one ended in J−5 (due for
 * reduction), one ended in J−1 (not due) and an erroneous mandate deleted in J−5 (residue due for
 * removal). The content is invented and encrypted by the normal creation; only the unencrypted
 * status, termination and times are dated back afterwards. Nothing is created for an account that
 * already has mandates. Only in profile {@code local} and only in the web application, never in the
 * maintenance tool or the retention process, and never in the production artifact (001 FR-059).
 */
@Component
@Profile("local")
@ConditionalOnWebApplication
@Order(LocalRetentionSeeder.AFTER_ACCOUNTS)
class LocalRetentionSeeder implements ApplicationRunner {

  /** Runs after the account seeder, which creates the owner. */
  static final int AFTER_ACCOUNTS = 3;

  private static final Logger LOG = LoggerFactory.getLogger(LocalRetentionSeeder.class);

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Value of {@code VERA_SEED} that switches the test data off. */
  private static final String NONE = "none";

  private static final String MANDATES = "mandates";

  /** Years before the current year: ended long ago, ended a while ago, ended recently. */
  private static final int ERASE_YEARS = 12;

  private static final int REDUCE_YEARS = 5;

  private static final int KEEP_YEARS = 1;

  /** Years a mandate ran before its end; only for plausible dates. */
  private static final int RUNNING_YEARS = 3;

  /** Day of the year on which the seeded contracts end. */
  private static final int END_MONTH = 6;

  private static final int END_DAY = 30;

  /** Hour of the seeded times. */
  private static final int NOON = 12;

  /** Day on which the erroneous mandate was created and deleted. */
  private static final int ERRONEOUS_MONTH = 3;

  /**
   * One mandate of the test data.
   *
   * @param policyholder name shown in the lists, tells the end-to-end tests the case
   * @param yearsAgo years before the current year in which it ended or was deleted
   * @param archived whether it is archived; otherwise an erroneous mandate deleted then
   */
  record Seed(String policyholder, int yearsAgo, boolean archived) {}

  /** The seeded mandates. */
  static final List<Seed> SEEDS =
      List.of(
          new Seed("Aufbewahrung Ende vor zwölf Jahren", ERASE_YEARS, true),
          new Seed("Aufbewahrung Ende vor fünf Jahren", REDUCE_YEARS, true),
          new Seed("Aufbewahrung Ende im Vorjahr", KEEP_YEARS, true),
          new Seed("Aufbewahrung Fehlanlage vor fünf Jahren", REDUCE_YEARS, false));

  private final MandateService mandates;
  private final MongoTemplate mongo;
  private final Clock clock;
  private final String mode;
  private final List<String> owners;

  /**
   * Creates the seeder.
   *
   * @param mandates creation of mandates
   * @param mongo the database, for the unencrypted dates and the owner lookup
   * @param clock time source
   * @param mode {@code VERA_SEED}
   * @param owners user names of {@code VERA_SEED_RETENTION_OWNERS}, empty for no data
   */
  LocalRetentionSeeder(
      MandateService mandates,
      MongoTemplate mongo,
      Clock clock,
      @Value("${vera.seed.mode:default}") String mode,
      @Value("${vera.seed.retention-owners:}") List<String> owners) {
    this.mandates = mandates;
    this.mongo = mongo;
    this.clock = clock;
    this.mode = mode;
    this.owners = owners.stream().filter(owner -> !owner.isBlank()).toList();
  }

  /**
   * Creates the test data unless switched off or already present.
   *
   * @param args the application arguments
   */
  @Override
  public void run(ApplicationArguments args) {
    if (NONE.equals(mode) || owners.isEmpty()) {
      return;
    }
    int year = LocalDate.now(clock.withZone(BERLIN)).getYear();
    for (String owner : owners) {
      seed(owner, year);
    }
    LOG.info("local_retention_test_data_created");
  }

  /**
   * Creates the mandates of one trusted person unless it has some.
   *
   * @param owner the user name
   * @param year the current year
   */
  private void seed(String owner, int year) {
    Document account =
        mongo.findOne(Query.query(where("username").is(owner)), Document.class, "accounts");
    if (account == null) {
      throw new IllegalStateException("VERA_SEED_RETENTION_OWNERS names no seeded account");
    }
    UserId ownerId = new UserId(account.get("_id", UUID.class));
    if (mongo.exists(Query.query(where("ownerId").is(ownerId.value())), MANDATES)) {
      return;
    }
    AuthenticatedUser principal = () -> ownerId;
    SecurityContextHolder.getContext()
        .setAuthentication(
            new TestingAuthenticationToken(
                principal,
                null,
                Authorities.TRUSTED_PERSON_ROLE,
                Authorities.PASSWORD_FACTOR,
                Authorities.PASSKEY_FACTOR));
    try {
      for (Seed seed : SEEDS) {
        create(seed, year - seed.yearsAgo());
      }
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  /**
   * Creates one mandate and dates it back.
   *
   * @param seed the case
   * @param year the year in which it ended or was deleted
   */
  private void create(Seed seed, int year) {
    String id =
        mandates
            .create(UUID.randomUUID(), input(seed.policyholder(), year - RUNNING_YEARS))
            .mandate()
            .document()
            .id();
    Update update;
    if (seed.archived()) {
      LocalDate endsOn = LocalDate.of(year, END_MONTH, END_DAY);
      update =
          new Update()
              .set("status", "ARCHIVED")
              .set(
                  "termination",
                  new Document("kind", "ORDINARY").append("endsOn", endsOn.toString()))
              .set("createdAt", at(LocalDate.of(year - RUNNING_YEARS, 1, 2)))
              .set("updatedAt", at(endsOn.minusMonths(RUNNING_YEARS)))
              // Without open version the start of the web application gives it a closed version
              // 1 from this content (020 research R8), so it counts for the export.
              .unset("openVersion");
    } else {
      Date deletedAt = at(LocalDate.of(year, ERRONEOUS_MONTH, 2));
      update =
          new Update()
              .set("status", "DELETED")
              .set("createdAt", at(LocalDate.of(year, ERRONEOUS_MONTH, 1)))
              .set("updatedAt", deletedAt)
              .set("deletedAt", deletedAt)
              .inc("version", 1)
              .unset("content")
              .unset("dataKey");
    }
    mongo.updateFirst(Query.query(where("_id").is(id)), update, MANDATES);
  }

  /**
   * Noon of a day in Berlin.
   *
   * @param day the day
   * @return the time
   */
  private static Date at(LocalDate day) {
    return Date.from(day.atTime(NOON, 0).atZone(BERLIN).toInstant());
  }

  /**
   * Invented content of a mandate.
   *
   * @param policyholder the last name, shown alone
   * @param startYear the year in which the insurance started
   * @return the input
   */
  private static MandateInput input(String policyholder, int startYear) {
    String validFrom = LocalDate.of(startYear, 1, 1).toString();
    return new MandateInput(
        new PolicyholderInput(
            null, null, policyholder, new ContactInput("+49 89 123456", null, "test@example.org")),
        new AddressInput("Musterweg", "1", "80331", "München"),
        true,
        new BankAccountInput(policyholder, "DE89370400440532013000"),
        validFrom,
        validFrom,
        null,
        "öffentliche Bemerkung",
        "interne Bemerkung",
        true,
        // The sums 1 to 4 of a new mandate are 0.00 (017 FR-002); the single values keep the
        // total of 900 € with clearance costs below the highest share.
        new InsuredSumsInput("0", "0", "0", "0", "0", "0", "400", "400", "100"));
  }
}

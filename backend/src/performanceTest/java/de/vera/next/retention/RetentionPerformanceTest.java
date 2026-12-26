package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.RetentionTestMandates;
import de.vera.next.protection.DataProtector;
import de.vera.next.retention.internal.RetentionCommand;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.support.MongoTestSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Performance test of spec 004 SC-005: one run deletes 10,000 due mandates with about 20 change log
 * entries each in less than 15 minutes, while list and opened mandate of a trusted person stay
 * within the limit of 001 SC-004 (tasks.md T066; research R16).
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}. The retention process is started as its
 * own context with the role {@code veraRetention}, exactly as {@code RetentionApplication run}
 * does, in a second thread; the web application measures meanwhile. The run uses the system clock,
 * so the test data end in 2015 (erasure) and 2021 (reduction). 9,000 mandates are erased and 1,000
 * reduced; the reduced ones have encrypted contents and change log values, which the run decrypts,
 * filters and encrypts again. The approval of the run is stored beforehand.
 */
class RetentionPerformanceTest extends MandateIntegrationTest {

  /** Due mandates of SC-005. */
  private static final int DUE = 10_000;

  /** Of these, mandates due for the reduction only. */
  private static final int REDUCED = 1_000;

  /** Change log entries per due mandate. */
  private static final int ENTRIES = 20;

  /** Own mandates of the measuring trusted person (001 SC-004). */
  private static final int OWN = 1_000;

  /** Limit of SC-005. */
  private static final Duration RUN_LIMIT = Duration.ofMinutes(15);

  /** Limit of 001 SC-004. */
  private static final Duration READ_LIMIT = Duration.ofSeconds(2);

  /** Documents per insert. */
  private static final int BATCH = 1_000;

  @MockitoBean private UsageLimiter limiter;

  @Autowired private DataProtector protector;

  /**
   * SC-005 together with 001 SC-004.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("10.000 fällige Mandate in unter 15 Minuten, Liste und Ansicht weiter unter 2 s")
  void tenThousandWithinFifteenMinutes() throws Exception {
    TrustedPerson person = loggedIn();
    List<String> own = new ArrayList<>();
    for (int i = 0; i < OWN; i++) {
      own.add(create(person));
    }
    List<String> due = seedDue();

    CompletableFuture<Duration> run = CompletableFuture.supplyAsync(RetentionPerformanceTest::run);
    List<Duration> list = new ArrayList<>();
    List<Duration> view = new ArrayList<>();
    int call = 0;
    while (!run.isDone()) {
      long start = System.nanoTime();
      MvcResult result = list(person, "{\"size\":100,\"page\":" + call % (OWN / 100) + "}");
      list.add(Duration.ofNanos(System.nanoTime() - start));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
      start = System.nanoTime();
      result = get(person, "/api/mandates/" + own.get((call * 37) % OWN));
      view.add(Duration.ofNanos(System.nanoTime() - start));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
      call++;
    }
    Duration duration = run.get(1, TimeUnit.SECONDS);

    Duration listP95 = percentile95(list);
    Duration viewP95 = percentile95(view);
    System.out.printf(
        "SC-005: %d Mandate mit je %d Einträgen in %d s; während des Laufs Liste p95 = %d ms,"
            + " Ansicht p95 = %d ms, je %d Aufrufe%n",
        DUE, ENTRIES, duration.toSeconds(), listP95.toMillis(), viewP95.toMillis(), call);
    assertThat(duration).isLessThan(RUN_LIMIT);
    assertThat(call).as("Messungen während des Laufs").isPositive();
    assertThat(listP95).isLessThan(READ_LIMIT);
    assertThat(viewP95).isLessThan(READ_LIMIT);
    assertThat(adminCount("mandates", new Document("erased", true))).isEqualTo(DUE - REDUCED);
    assertThat(
            adminCount(
                "mandates", new Document("retention.reducedAt", new Document("$exists", true))))
        .isEqualTo(REDUCED);
    assertThat(adminCount("change_log", new Document("subjectId", new Document("$in", due))))
        .isEqualTo((long) REDUCED * ENTRIES);
    assertThat(adminCount("deletion_records", new Document())).isEqualTo(DUE);
    assertThat(adminCount("retention_runs", new Document("outcome", "SUCCEEDED"))).isEqualTo(1);
  }

  /**
   * Runs the retention process with the command {@code run}.
   *
   * @return the duration of the process
   */
  private static Duration run() {
    Map<String, Object> properties =
        new HashMap<>(new RetentionCommand(RetentionCommand.Kind.RUN).properties());
    properties.put("spring.mongodb.uri", MongoTestSupport.retentionConnectionString());
    long start = System.nanoTime();
    try (ConfigurableApplicationContext context = RetentionApplication.start(properties)) {
      assertThat(SpringApplication.exit(context)).isZero();
    }
    return Duration.ofNanos(System.nanoTime() - start);
  }

  /**
   * Stores the due mandates with their change logs and the approval of the run.
   *
   * @return the IDs of the due mandates
   */
  private List<String> seedDue() {
    List<String> ids = new ArrayList<>();
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids()) {
      MongoDatabase db = client.getDatabase(MongoTestSupport.DATABASE);
      List<Document> mandates = new ArrayList<>();
      List<Document> entries = new ArrayList<>();
      for (int i = 0; i < DUE; i++) {
        String id = "perf-" + i;
        ids.add(id);
        boolean reduce = i < REDUCED;
        Document mandate = mandate(id, 50_000 + i, reduce ? "2021-06-30" : "2015-06-30");
        mandates.add(mandate);
        for (int e = 0; e < ENTRIES; e++) {
          entries.add(
              reduce
                  ? RetentionTestMandates.changeLogEntry(
                      protector,
                      mandate,
                      Map.of(
                          "policyholder.contact.phone",
                          List.of("089 " + e, RetentionTestMandates.PHONE),
                          "address.city",
                          List.of("Alt", "Neu")))
                  : new Document("_id", UUID.randomUUID())
                      .append("subjectType", "MANDATE")
                      .append("subjectId", id)
                      .append("action", "UPDATED")
                      .append("fields", List.of("address.city"))
                      .append("changes", new Binary(new byte[64])));
        }
        if (mandates.size() == BATCH) {
          db.getCollection("mandates").insertMany(mandates);
          db.getCollection("change_log").insertMany(entries);
          mandates.clear();
          entries.clear();
        }
      }
      db.getCollection("retention_approvals")
          .insertOne(
              new Document("_id", UUID.randomUUID().toString())
                  .append("status", "APPROVED")
                  .append("createdAt", Date.from(Instant.now()))
                  .append(
                      "counts",
                      new Document("mandates", DUE)
                          .append("reduce", REDUCED)
                          .append("restrict", 0)
                          .append("erase", DUE - REDUCED)
                          .append("eraseResidue", 0))
                  .append(
                      "items",
                      ids.stream()
                          .map(id -> (number(id) < REDUCED ? "REDUCE:" : "ERASE:") + id)
                          .toList())
                  .append("firstRun", true)
                  .append("approvedBy", UUID.randomUUID())
                  .append("approvedByName", "admin.perf")
                  .append("approvedAt", Date.from(Instant.now())));
      db.getCollection("retention_state")
          .updateOne(
              new Document("_id", "guard"),
              new Document("$setOnInsert", new Document("seq", 0L)),
              new com.mongodb.client.model.UpdateOptions().upsert(true));
    }
    return ids;
  }

  /**
   * The running number of a due test mandate.
   *
   * @param id the ID {@code perf-<n>}
   * @return n
   */
  private static int number(String id) {
    return Integer.parseInt(id.substring("perf-".length()));
  }

  /**
   * An archived mandate with encrypted content.
   *
   * @param id the ID
   * @param number the mandate number
   * @param endsOn the end of the contract
   * @return the document
   */
  private Document mandate(String id, int number, String endsOn) {
    Document mandate =
        new Document("_id", id)
            .append("mandateNumber", number)
            .append("ownerId", UUID.randomUUID())
            .append("status", "ARCHIVED")
            .append("version", 5L)
            .append("creationRequestId", UUID.randomUUID())
            .append("createdAt", Date.from(Instant.parse("2010-01-01T10:00:00Z")))
            .append("updatedAt", Date.from(Instant.parse("2015-01-01T10:00:00Z")))
            .append("documentsHandedOverOn", "2010-02-01")
            .append("termination", new Document("kind", "ORDINARY").append("endsOn", endsOn));
    mandate.putAll(RetentionTestMandates.encryptedContent(protector, id));
    return mandate;
  }

  /**
   * Creates a mandate over HTTP.
   *
   * @param person the person
   * @return the public ID
   * @throws Exception if the request fails
   */
  private String create(TrustedPerson person) throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates",
            MandateTestData.json(
                MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid())));
    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    return JsonPath.read(body(result), "$.id");
  }

  /**
   * Counts documents as database administrator; the web role may not read every collection.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the number
   */
  private static long adminCount(String collection, Document filter) {
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids()) {
      return client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection(collection)
          .countDocuments(filter);
    }
  }

  /**
   * The 95th percentile of durations.
   *
   * @param durations the durations
   * @return the percentile
   */
  private static Duration percentile95(List<Duration> durations) {
    List<Duration> sorted = new ArrayList<>(durations);
    Collections.sort(sorted);
    return sorted.get((int) Math.ceil(sorted.size() * 0.95) - 1);
  }
}

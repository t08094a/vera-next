package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import de.vera.next.mandate.internal.RetentionTestMandates;
import de.vera.next.protection.DataProtector;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.support.MongoTestSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Performance test of spec 005 SC-001: an export of 10,000 mandates with about 20 change log
 * entries each takes less than 10 minutes, while list and opened mandate of a trusted person stay
 * within the limit of 001 SC-004 (tasks.md T065; research R10).
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}. The mandates are stored directly with
 * encrypted contents and change log values, which the export decrypts; the measuring person owns
 * 1,000 of her own mandates created over HTTP and also holds the role „Export“. Every mandate has a
 * closed version 1 that applies today, as in operation; without one the export for the tax office
 * leaves it out (020 FR-015).
 */
class ExportPerformanceTest extends ExportWebTest {

  /** Mandates of SC-001 besides the own ones. */
  private static final int MANDATES = 10_000;

  /** Change log entries per mandate. */
  private static final int ENTRIES = 20;

  /** Own mandates of the measuring trusted person (001 SC-004). */
  private static final int OWN = 1_000;

  /** Limit of SC-001. */
  private static final Duration EXPORT_LIMIT = Duration.ofMinutes(10);

  /** Limit of 001 SC-004. */
  private static final Duration READ_LIMIT = Duration.ofSeconds(2);

  /** Documents per insert. */
  private static final int BATCH = 1_000;

  @MockitoBean private UsageLimiter limiter;

  @Autowired private DataProtector protector;

  /**
   * SC-001 together with 001 SC-004.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "10.000 Mandate mit je 20 Einträgen in unter 10 Minuten, Liste und Ansicht unter 2 s")
  void tenThousandWithinTenMinutes() throws Exception {
    TrustedPerson person = exporter();
    List<String> own = new ArrayList<>();
    for (int i = 0; i < OWN; i++) {
      own.add(createClosedMandate(person));
    }
    seed();
    renew(person);

    long start = System.nanoTime();
    MvcResult accepted = request(person, TAX_AUDIT_ALL);
    assertThat(accepted.getResponse().getStatus()).isEqualTo(202);
    String id = JsonPath.read(body(accepted), "$.export.id");
    List<Duration> list = new ArrayList<>();
    List<Duration> view = new ArrayList<>();
    String status = "RUNNING";
    String state = "";
    int call = 0;
    while ("RUNNING".equals(status)
        && Duration.ofNanos(System.nanoTime() - start).compareTo(EXPORT_LIMIT) < 0) {
      long begin = System.nanoTime();
      MvcResult result = list(person, "{\"size\":100,\"page\":" + call % (OWN / 100) + "}");
      list.add(Duration.ofNanos(System.nanoTime() - begin));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
      begin = System.nanoTime();
      result = get(person, "/api/mandates/" + own.get((call * 37) % OWN));
      view.add(Duration.ofNanos(System.nanoTime() - begin));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
      state = body(get(person, "/api/exports/" + id));
      status = JsonPath.read(state, "$.status");
      call++;
    }
    Duration duration = Duration.ofNanos(System.nanoTime() - start);

    Duration listP95 = percentile95(list);
    Duration viewP95 = percentile95(view);
    System.out.printf(
        "SC-001: %d Mandate mit je %d Einträgen in %d s; während des Exports Liste p95 = %d ms,"
            + " Ansicht p95 = %d ms, je %d Aufrufe%n",
        MANDATES + OWN,
        ENTRIES,
        duration.toSeconds(),
        listP95.toMillis(),
        viewP95.toMillis(),
        call);
    assertThat(status).isEqualTo("READY");
    assertThat(duration).isLessThan(EXPORT_LIMIT);
    assertThat(call).as("Messungen während des Exports").isPositive();
    assertThat(listP95).isLessThan(READ_LIMIT);
    assertThat(viewP95).isLessThan(READ_LIMIT);
    assertThat(JsonPath.<Integer>read(state, "$.counts.mandates")).isEqualTo(MANDATES + OWN);
    assertThat(JsonPath.<Integer>read(state, "$.counts.history"))
        .isGreaterThanOrEqualTo(MANDATES * ENTRIES);
    assertVersionsExported(person, id, JsonPath.read(body(accepted), "$.password"));
  }

  /**
   * Every exported mandate carries its closed version (020 FR-015); the counts of the export do not
   * tell the versions, so the file is opened.
   *
   * @param person the exporter
   * @param id the export
   * @param password the password of the archive
   * @throws Exception if the file cannot be read
   */
  private static void assertVersionsExported(TrustedPerson person, String id, String password)
      throws Exception {
    byte[] archive = download(person, id).getResponse().getContentAsByteArray();
    JsonNode mandates = JSON.readTree(open(archive, password).get("export.json")).path("mandate");
    int withVersion = 0;
    for (JsonNode mandate : mandates) {
      if (mandate.path("versionen").size() == 1) {
        withVersion++;
      }
    }
    assertThat(withVersion).as("Mandate mit Version 1 in der Datei").isEqualTo(MANDATES + OWN);
  }

  /**
   * Stores the mandates with their closed version 1 and their change logs; the phone changes are
   * not mandatory.
   */
  private void seed() {
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids()) {
      MongoDatabase db = client.getDatabase(MongoTestSupport.DATABASE);
      List<Document> mandates = new ArrayList<>();
      List<Document> versions = new ArrayList<>();
      List<Document> entries = new ArrayList<>();
      Instant at = Instant.parse("2020-01-01T10:00:00Z");
      for (int i = 0; i < MANDATES; i++) {
        String id = "perf-" + i;
        Document mandate = mandate(id, 50_000 + i);
        mandates.add(mandate);
        versions.add(RetentionTestMandates.closedVersion(protector, mandate));
        for (int e = 0; e < ENTRIES; e++) {
          entries.add(
              RetentionTestMandates.changeLogEntry(
                      protector,
                      mandate,
                      Map.of(
                          "policyholder.contact.phone",
                          List.of("089 " + e, RetentionTestMandates.PHONE),
                          "address.city",
                          List.of("Alt " + e, "Neu " + e)))
                  .append("occurredAt", Date.from(at.plus(Duration.ofDays(e)))));
        }
        if (mandates.size() == BATCH) {
          db.getCollection("mandates").insertMany(mandates);
          db.getCollection("mandate_versions").insertMany(versions);
          db.getCollection("change_log").insertMany(entries);
          mandates.clear();
          versions.clear();
          entries.clear();
        }
      }
    }
  }

  /**
   * An active mandate with encrypted content.
   *
   * @param id the ID
   * @param number the mandate number
   * @return the document
   */
  private Document mandate(String id, int number) {
    Document mandate =
        new Document("_id", id)
            .append("mandateNumber", number)
            .append("ownerId", UUID.randomUUID())
            .append("status", "ACTIVE")
            .append("version", 5L)
            .append("creationRequestId", UUID.randomUUID())
            .append("createdAt", Date.from(Instant.parse("2019-01-01T10:00:00Z")))
            .append("updatedAt", Date.from(Instant.parse("2020-01-01T10:00:00Z")));
    mandate.putAll(RetentionTestMandates.encryptedContent(protector, id));
    return mandate;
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

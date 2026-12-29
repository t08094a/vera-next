package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.support.MongoTestSupport;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Performance test of 040 SC-005: list and number of due reviews with 1,000 mandates (tasks.md
 * T015; research R1). The data are stored directly; the usage limit is replaced.
 *
 * <p>Measured is the most expensive case: The prices for grain changed so much that VERA has to
 * decrypt the last closed version of every mandate. Run with {@code ./gradlew -p backend
 * performanceTest}.
 */
class SumReviewPerformanceTest extends MandateIntegrationTest {

  private static final int MANDATES = 1000;

  private static final int POSITIONS = 50;

  /** Calls per measured request. */
  private static final int CALLS = 20;

  private static final Duration LIMIT = Duration.ofSeconds(2);

  @MockitoBean private UsageLimiter limiter;
  @Autowired private MandateRepository mandates;
  @Autowired private ContentProtection protection;

  /** Removes the prices, which the application may not delete. */
  @AfterEach
  void removePrices() {
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(mongo.getDb().getName())
          .getCollection("reference_price_issues")
          .deleteMany(new Document());
    }
  }

  /** SC-005: 95 % of the calls below 2 seconds, also when every mandate must be decrypted. */
  @Test
  @DisplayName("Überprüfung bei 1.000 Mandaten: 95 % unter 2 s für Liste und Zahl")
  void withinLimit() throws Exception {
    TrustedPerson person = loggedIn();
    String first = createClosedMandate(person);
    closedAt(first, "2024-01-15T09:00:00Z");
    MandateDocument template = mandates.findOwn(person.id(), first).orElseThrow();
    StoredContent content = protection.decrypt(template);
    List<Document> versions = new ArrayList<>();
    for (int i = 0; i < MANDATES; i++) {
      store(template, content, i);
      versions.add(
          new Document("_id", UUID.randomUUID())
              .append("mandateId", id(i))
              .append("number", 1)
              .append("closedAt", Date.from(Instant.parse("2024-01-15T09:00:00Z"))));
    }
    mongo.getCollection("mandate_versions").insertMany(versions);
    price("2024-01", "20.00", "2024-01-10T08:00:00Z");
    price("2026-10", "40.00", "2026-11-01T08:00:00Z");

    expectWithinLimit("Liste", person, "/api/mandates/reviews", "$.totalItems");
    expectWithinLimit("Zahl", person, "/api/mandates/reviews/count", "$.dueItems");
  }

  /**
   * Measures a request, prints the result and compares it with the limit.
   *
   * @param name what is measured
   * @param person the trusted person
   * @param path the address
   * @param number where the answer names the number of due mandates; an empty answer cannot pass
   * @throws Exception if a request fails
   */
  private void expectWithinLimit(String name, TrustedPerson person, String path, String number)
      throws Exception {
    List<Duration> durations = new ArrayList<>();
    for (int i = 0; i < CALLS; i++) {
      long start = System.nanoTime();
      MvcResult result = get(person, path);
      durations.add(Duration.ofNanos(System.nanoTime() - start));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
      assertThat((Integer) JsonPath.read(body(result), number)).isEqualTo(MANDATES);
    }
    Collections.sort(durations);
    Duration measured = durations.get((int) Math.ceil(CALLS * 0.95) - 1);
    System.out.printf("040 SC-005: %s p95 = %d ms, %d Aufrufe%n", name, measured.toMillis(), CALLS);
    assertThat(measured).as(name).isLessThan(LIMIT);
  }

  /**
   * Stores a mandate whose harvest value depends on the prices for grain.
   *
   * @param template a mandate of the owner
   * @param content its content
   * @param index the index of the mandate
   */
  private void store(MandateDocument template, StoredContent content, int index) {
    List<Position> positions = new ArrayList<>();
    for (int i = 0; i < POSITIONS; i++) {
      positions.add(grain(index * 100 + i));
    }
    String id = id(index);
    WrappedDataKey key = protection.newDataKey();
    mandates.insert(
        new MandateDocument(
            id,
            90_000 + index,
            template.ownerId(),
            MandateStatus.ACTIVE,
            null,
            null,
            List.of(),
            key,
            1,
            UUID.randomUUID(),
            template.createdAt(),
            template.updatedAt(),
            protection.encrypt(
                new StoredContent(content.content().withPositions(positions), content.totals()),
                key,
                id),
            null,
            null,
            List.of()));
  }

  /**
   * Stores adopted prices for grain.
   *
   * @param month the month
   * @param price the price of every kind of grain
   * @param adoptedAt the time of the adoption
   */
  private void price(String month, String price, String adoptedAt) {
    mongo
        .getCollection("reference_price_issues")
        .insertOne(
            new Document("_id", month)
                .append("issueMonth", month)
                .append("calendarWeek", 48)
                .append(
                    "prices",
                    new Document("WHEAT_BREAD", price)
                        .append("MALTING_BARLEY", price)
                        .append("FEED_BARLEY", price)
                        .append("GRAIN_MAIZE", price))
                .append("adoptedAt", Date.from(Instant.parse(adoptedAt))));
  }

  /**
   * An ID of 22 characters.
   *
   * @param number the number
   * @return the ID
   */
  private static String id(int number) {
    return String.format(Locale.ROOT, "%022d", number);
  }

  /**
   * An invented position with grain.
   *
   * @param number the number for ID and title
   * @return the position
   */
  private static Position grain(int number) {
    return new Position(
        id(number),
        PositionKind.HARVEST,
        "harvestValue",
        "Getreide Schlag " + number,
        new BigDecimal("1600.00"),
        1,
        null,
        "Beschreibung mit einigen Wörtern zu Schlag, Sorte und Lager auf dem Hof",
        null,
        null,
        null,
        null,
        null,
        null,
        new HarvestDetails(
            CropType.GRAIN, BigDecimal.ONE, new BigDecimal("80"), null, null, new BigDecimal("20")),
        Instant.EPOCH,
        null,
        null);
  }
}

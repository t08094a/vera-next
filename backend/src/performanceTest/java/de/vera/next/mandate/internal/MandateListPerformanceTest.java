package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.internal.list.ListSort;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UsageLimiter;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Performance test of 028 SC-002: list with 1,000 mandates of 50 positions (tasks.md T028; research
 * R1). The data are stored directly; the usage limit is replaced.
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}. The times are measured in the
 * application with a real MongoDB, without network and browser.
 */
class MandateListPerformanceTest extends MandateIntegrationTest {

  private static final int MANDATES = 1000;

  private static final int POSITIONS = 50;

  /** Calls per measured list. */
  private static final int CALLS = 20;

  private static final Duration LIMIT = Duration.ofSeconds(2);

  @MockitoBean private UsageLimiter limiter;
  @Autowired private MandateRepository mandates;
  @Autowired private ContentProtection protection;

  /** SC-002: 95 % of the calls below 2 seconds, with and without term. */
  @Test
  @DisplayName(
      "Liste bei 1.000 Mandaten: 95 % unter 2 s, in jeder Sortierung, mit und ohne Begriff")
  void listWithinLimit() throws Exception {
    TrustedPerson person = loggedIn();
    MandateDocument template = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    StoredContent content = protection.decrypt(template);
    for (int i = 0; i < MANDATES; i++) {
      store(template, content, i);
    }

    for (ListSort sort : ListSort.values()) {
      expectWithinLimit(sort.name(), person, "{\"sort\":\"" + sort + "\"}", MANDATES + 1);
    }
    expectWithinLimit(
        "Begriff",
        person,
        "{\"query\":\"mustermann 9000\",\"sort\":\"TOTAL_SUM\",\"status\":\"ALL\"}",
        10);
  }

  /**
   * Measures a list, prints the result and compares it with the limit.
   *
   * @param name what is measured
   * @param person the trusted person
   * @param json the body
   * @param expected the number of matching mandates
   * @throws Exception if a request fails
   */
  private void expectWithinLimit(String name, TrustedPerson person, String json, int expected)
      throws Exception {
    Duration measured = percentile95(person, json, expected);
    System.out.printf("028 SC-002: %s p95 = %d ms, %d Aufrufe%n", name, measured.toMillis(), CALLS);
    assertThat(measured).as(name).isLessThan(LIMIT);
  }

  /**
   * Measures a list.
   *
   * @param person the trusted person
   * @param json the body
   * @param expected the number of matching mandates, so an empty list cannot pass
   * @return the 95th percentile of the durations
   * @throws Exception if a request fails
   */
  private Duration percentile95(TrustedPerson person, String json, int expected) throws Exception {
    List<Duration> durations = new ArrayList<>();
    for (int i = 0; i < CALLS; i++) {
      long start = System.nanoTime();
      MvcResult result = list(person, json);
      durations.add(Duration.ofNanos(System.nanoTime() - start));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
      assertThat((Integer) JsonPath.read(body(result), "$.totalItems")).isEqualTo(expected);
      assertThat((Integer) JsonPath.read(body(result), "$.unreadableItems")).isZero();
    }
    Collections.sort(durations);
    return durations.get((int) Math.ceil(CALLS * 0.95) - 1);
  }

  /**
   * Stores a mandate with positions.
   *
   * @param template a mandate of the owner
   * @param content its content
   * @param index the index of the mandate
   */
  private void store(MandateDocument template, StoredContent content, int index) {
    List<Position> positions = new ArrayList<>();
    for (int i = 0; i < POSITIONS; i++) {
      positions.add(position(index * 100 + i));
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
   * An ID of 22 characters.
   *
   * @param number the number
   * @return the ID
   */
  private static String id(int number) {
    return String.format(Locale.ROOT, "%022d", number);
  }

  /**
   * An invented position with texts of usual length.
   *
   * @param number the number for ID and title
   * @return the position
   */
  private static Position position(int number) {
    return new Position(
        id(number),
        PositionKind.GENERAL,
        "deadStock",
        "Mähwerk Nummer " + number + " im Mandat",
        new BigDecimal("1234.50"),
        1,
        null,
        "Beschreibung mit einigen Wörtern zu Gegenstand, Zustand und Standort auf dem Hof",
        "interne Bemerkung zur Bewertung des Gegenstands",
        null,
        null,
        null,
        null,
        null,
        null,
        Instant.EPOCH,
        null);
  }
}

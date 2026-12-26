package de.vera.next;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.shared.UsageLimiter;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Performance test of SC-004: list and opened mandate within 2 seconds in 95 % of the calls with
 * 1,000 mandates per trusted person, including the read access log (tasks.md T109; research R15).
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}. The usage limit is replaced so that
 * 1,000 mandates can be created at once; every read still records its security event before the
 * answer. The times are measured in the application with a real MongoDB, without network and
 * browser; the result is printed.
 */
class MandatePerformanceTest extends MandateIntegrationTest {

  /** Mandates per trusted person of SC-004. */
  private static final int MANDATES = 1000;

  /** Calls per measured operation. */
  private static final int CALLS = 200;

  /** Limit of SC-004. */
  private static final Duration LIMIT = Duration.ofSeconds(2);

  @MockitoBean private UsageLimiter limiter;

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

  /** SC-004 with 1,000 own mandates and a second person with as many. */
  @Test
  @DisplayName("Liste und Ansicht bei 1.000 Mandaten in 95 % der Aufrufe unter 2 Sekunden")
  void listAndViewWithinTwoSeconds() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    List<String> ids = new ArrayList<>();
    for (int i = 0; i < MANDATES; i++) {
      ids.add(create(a));
      create(b);
    }
    assertThat(count("mandates", new Document("ownerId", a.id().value()))).isEqualTo(MANDATES);

    List<Duration> list = new ArrayList<>();
    List<Duration> view = new ArrayList<>();
    for (int i = 0; i < CALLS; i++) {
      int page = i % (MANDATES / 100);
      long start = System.nanoTime();
      MvcResult result = list(a, "{\"size\":100,\"page\":" + page + "}");
      list.add(Duration.ofNanos(System.nanoTime() - start));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
      String id = ids.get((i * 37) % MANDATES);
      start = System.nanoTime();
      result = get(a, "/api/mandates/" + id);
      view.add(Duration.ofNanos(System.nanoTime() - start));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    Duration listP95 = percentile95(list);
    Duration viewP95 = percentile95(view);
    System.out.printf(
        "SC-004: Liste (100 Einträge) p95 = %d ms, Ansicht p95 = %d ms, je %d Aufrufe%n",
        listP95.toMillis(), viewP95.toMillis(), CALLS);
    assertThat(listP95).isLessThan(LIMIT);
    assertThat(viewP95).isLessThan(LIMIT);
    assertThat(count("security_events", new Document("type", "MANDATE_LIST_READ")))
        .isEqualTo(CALLS);
    assertThat(count("security_events", new Document("type", "MANDATE_READ")))
        .isEqualTo(CALLS + 2L * MANDATES);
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
}

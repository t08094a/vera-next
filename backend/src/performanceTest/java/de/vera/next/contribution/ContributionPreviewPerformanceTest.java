package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.VersionedTestMandates;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import de.vera.next.shared.UsageLimiter;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;

/**
 * Performance test of 027 SC-005: preview for 1,000 running mandates with 5 closed versions of 50
 * positions each (tasks.md T035; research R3). Every mandate was reduced after the cutoff, so two
 * versions of each are decrypted and all of them are listed: the most work a preview can have. The
 * versions are stored directly and the usage limit is replaced.
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}. The times are measured in the
 * application with a real MongoDB, without network and browser.
 */
class ContributionPreviewPerformanceTest extends ContributionTestSupport {

  private static final int MANDATES = 1000;

  private static final int POSITIONS = 50;

  /** Previews measured; the slowest one counts. */
  private static final int CALLS = 5;

  /** Limit of SC-005. */
  private static final Duration LIMIT = Duration.ofSeconds(10);

  /** The closed versions of every mandate; the last one reduces after the cutoff. */
  private static final TestVersion[] VERSIONS = {
    new TestVersion("2022-01-01", "110000.00"),
    new TestVersion("2023-01-01", "120000.00"),
    new TestVersion("2024-01-01", "130000.00"),
    new TestVersion("2026-01-01", "150000.00"),
    new TestVersion("2026-06-01", "120000.00")
  };

  @MockitoBean private UsageLimiter limiter;

  /**
   * SC-005: below 10 seconds, also for the slowest call.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Vorschau für 1.000 Mandate mit je fünf Versionen unter 10 s")
  void previewWithinLimit() throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    for (int i = 0; i < MANDATES; i++) {
      VersionedTestMandates.replaceVersions(
          mongo, protector, createMandate(owner), POSITIONS, VERSIONS);
    }

    List<Duration> durations = new ArrayList<>();
    for (int i = 0; i < CALLS; i++) {
      long start = System.nanoTime();
      JsonNode preview = preview(debit, "2026-11-29");
      durations.add(Duration.ofNanos(System.nanoTime() - start));
      assertThat(preview.path("debitCount").asInt()).isEqualTo(MANDATES);
      assertThat(preview.path("debitSum").asString()).isEqualTo("90000.00");
      assertThat(preview.path("raised")).hasSize(MANDATES);
    }

    Duration slowest = Collections.max(durations);
    System.out.printf(
        "027 SC-005: Vorschau für %d Mandate, langsamster von %d Aufrufen = %d ms%n",
        MANDATES, CALLS, slowest.toMillis());
    assertThat(slowest).isLessThan(LIMIT);
  }
}

package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UsageLimiter;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Performance test of 026 SC-002: search with 1,000 mandates of 50 positions and 5 closed versions
 * each (tasks.md T032; research R1). The data are stored directly, because creating them over HTTP
 * would take far longer than the measurement; the usage limit is replaced.
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}. The times are measured in the
 * application with a real MongoDB, without network and browser.
 */
class PositionSearchPerformanceTest extends MandateIntegrationTest {

  private static final int MANDATES = 1000;

  private static final int POSITIONS = 50;

  private static final int VERSIONS = 5;

  /** Calls per measured search. */
  private static final int CALLS = 20;

  @MockitoBean private UsageLimiter limiter;
  @Autowired private MandateRepository mandates;
  @Autowired private MandateVersionStore versions;
  @Autowired private ContentProtection protection;

  /** SC-002: 3 s for the current state, 10 s with earlier versions, 2 s in one mandate. */
  @Test
  @DisplayName("Suche bei 1.000 Mandaten: 95 % unter 3 s, mit früheren Versionen unter 10 s")
  void searchWithinLimits() throws Exception {
    TrustedPerson person = loggedIn();
    MandateDocument template = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    StoredContent content = protection.decrypt(template);
    for (int i = 0; i < MANDATES; i++) {
      store(template, content, i);
    }

    Duration current = percentile95(person, "\"kz 77\"", "", POSITIONS);
    Duration earlier =
        percentile95(person, "\"mähwerk nummer 7\"", ",\"includeEarlierVersions\":true", MANDATES);
    Duration one =
        percentile95(
            person,
            "\"mähwerk nummer 7\"",
            ",\"includeEarlierVersions\":true,\"mandateId\":\"" + id(5) + "\"",
            1);

    System.out.printf(
        "026 SC-002: aktuell p95 = %d ms, mit früheren Versionen p95 = %d ms, ein Mandat p95 ="
            + " %d ms, je %d Aufrufe%n",
        current.toMillis(), earlier.toMillis(), one.toMillis(), CALLS);
    assertThat(current).isLessThan(Duration.ofSeconds(3));
    assertThat(earlier).isLessThan(Duration.ofSeconds(10));
    assertThat(one).isLessThan(Duration.ofSeconds(2));
  }

  /**
   * Measures a search.
   *
   * @param person the trusted person
   * @param query the term as JSON text
   * @param options further fields of the body
   * @param atLeast the fewest hits expected, so an empty search cannot pass
   * @return the 95th percentile of the durations
   * @throws Exception if a request fails
   */
  private Duration percentile95(TrustedPerson person, String query, String options, int atLeast)
      throws Exception {
    List<Duration> durations = new ArrayList<>();
    for (int i = 0; i < CALLS; i++) {
      long start = System.nanoTime();
      MvcResult result =
          postJson(person, "/api/mandates/position-search", "{\"query\":" + query + options + "}");
      durations.add(Duration.ofNanos(System.nanoTime() - start));
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
      assertThat((Integer) JsonPath.read(body(result), "$.total")).isGreaterThanOrEqualTo(atLeast);
      assertThat((Boolean) JsonPath.read(body(result), "$.complete")).isTrue();
    }
    Collections.sort(durations);
    return durations.get((int) Math.ceil(CALLS * 0.95) - 1);
  }

  /**
   * Stores a mandate with positions and closed versions.
   *
   * @param template a mandate of the owner
   * @param content its content
   * @param index the index of the mandate
   */
  private void store(MandateDocument template, StoredContent content, int index) {
    List<Position> positions = new ArrayList<>();
    for (int i = 0; i < POSITIONS; i++) {
      positions.add(position(index, i));
    }
    StoredContent filled =
        new StoredContent(content.content().withPositions(positions), content.totals());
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
            protection.encrypt(filled, key, id),
            null,
            null,
            List.of()));
    for (int number = 1; number <= VERSIONS; number++) {
      versions.insert(
          new MandateVersion(
              id(index * 10 + number),
              id,
              number,
              Instant.EPOCH,
              Instant.EPOCH,
              LocalDate.of(2020 + number, 1, 1),
              VersionKind.NEW,
              BigDecimal.ONE.setScale(2),
              BigDecimal.ONE.setScale(2),
              protection.encryptVersion(filled, key, id, number),
              new byte[8000],
              null));
    }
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
   * An invented position with typical texts, every third one a machine, every fourth a vehicle.
   *
   * @param mandate the index of the mandate
   * @param index the index of the position
   * @return the position
   */
  private static Position position(int mandate, int index) {
    boolean machine = index % 3 == 0;
    boolean vehicle = !machine && index % 4 == 0;
    @Nullable MachineDetails machineDetails =
        machine
            ? new MachineDetails(
                "Hersteller " + index,
                "Typ " + index,
                "SN-" + mandate + "/" + index,
                2010,
                "Ausführung A",
                MachineType.HARVESTER)
            : null;
    @Nullable VehicleDetails vehicleDetails =
        vehicle
            ? new VehicleDetails(
                "KZ-" + mandate + " " + index,
                "Hersteller",
                "Modell",
                VehicleType.TRACTOR,
                null,
                null)
            : null;
    PositionKind kind = PositionKind.GENERAL;
    if (machine) {
      kind = PositionKind.MACHINE;
    } else if (vehicle) {
      kind = PositionKind.VEHICLE;
    }
    return new Position(
        id(mandate * 100 + index),
        kind,
        "deadStock",
        "Mähwerk Nummer " + index + " im Mandat",
        new BigDecimal("1234.50"),
        1,
        null,
        "Beschreibung mit einigen Wörtern zu Gegenstand, Zustand und Standort auf dem Hof",
        "interne Bemerkung zur Bewertung des Gegenstands",
        null,
        null,
        vehicleDetails,
        machineDetails,
        null,
        null,
        Instant.EPOCH,
        null);
  }
}

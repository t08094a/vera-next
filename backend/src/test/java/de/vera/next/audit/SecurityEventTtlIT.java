package de.vera.next.audit;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.ApplicationConfiguration;
import de.vera.next.support.MongoTestSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Security events and read accesses are removed by the database 731 days after they occurred
 * (tasks.md T020, spec 004 FR-013, US4, research R9).
 *
 * <p>The TTL monitor is switched off in the tests (MongoTestSupport); the test checks the index the
 * server acts on and that the events carry the indexed date. That the server removes expired
 * entries is MongoDB's own behaviour.
 */
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@Import(ApplicationConfiguration.class)
class SecurityEventTtlIT {

  private static final long TWO_YEARS_WITH_LEAP_DAY = Duration.ofDays(731).toSeconds();

  @Autowired private MongoTemplate mongo;
  @Autowired private SecurityEventLog events;

  /**
   * Connects as the application user.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** TTL-Index auf occurredAt mit 731 Tagen; der Index auf expiresAt bleibt. */
  @Test
  @DisplayName("TTL-Index auf occurredAt mit 731 Tagen; der Index auf expiresAt bleibt")
  void ttlOnOccurrence() {
    Map<String, Long> ttlByField = new java.util.HashMap<>();
    for (Document index :
        mongo.getCollection("security_events").listIndexes().into(new ArrayList<>())) {
      Document key = index.get("key", Document.class);
      if (index.containsKey("expireAfterSeconds") && key.size() == 1) {
        ttlByField.put(
            key.keySet().iterator().next(),
            index.get("expireAfterSeconds", Number.class).longValue());
      }
    }

    assertThat(ttlByField)
        .containsEntry("occurredAt", TWO_YEARS_WITH_LEAP_DAY)
        .containsEntry("expiresAt", 0L);
  }

  /** Lesezugriffe und Ereignisse tragen occurredAt als Datum, auf das der Index wirkt. */
  @Test
  @DisplayName("Lesezugriffe und Ereignisse tragen occurredAt als Datum, auf das der Index wirkt")
  void eventsCarryTheIndexedDate() {
    MongoTestSupport.resetDatabase();
    events.record(
        new SecurityEvent(
            Instant.parse("2039-01-01T10:00:00Z"),
            SecurityEventType.MANDATE_READ,
            null,
            null,
            null,
            List.of("m-1"),
            null,
            Map.of(),
            null));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.get("occurredAt")).isInstanceOf(java.util.Date.class);
  }
}

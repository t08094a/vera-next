package de.vera.next.reference;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.MongoTestSupport;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Date;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Published prices for grain from the adopted issues (040 FR-003, research R4). */
class GrainPriceHistoryIT extends IdentityIntegrationTest {

  @Autowired private GrainPrices prices;

  /** Every test starts with an empty database. */
  @BeforeEach
  void reset() {
    MongoTestSupport.resetDatabase();
  }

  /** While the fetch is switched off there are no issues. */
  @Test
  @DisplayName("ohne übernommene Ausgabe gibt es keine Preise")
  void none() {
    assertThat(prices.issues()).isEmpty();
  }

  /** The newest month comes first; the day of adoption is a calendar day in Berlin. */
  @Test
  @DisplayName("neuester Monat zuerst, Tag der Übernahme in Berlin, nur die vier Getreidearten")
  void newestFirst() {
    adopt("2023-11", "2023-12-03T23:30:00Z", new Document("WHEAT_BREAD", "20.0"));
    adopt(
        "2026-11",
        "2026-12-03T05:15:00Z",
        new Document("WHEAT_BREAD", "25.0")
            .append("MALTING_BARLEY", "24.0")
            .append("FEED_BARLEY", "18.5")
            .append("GRAIN_MAIZE", "19.0")
            .append("RAPESEED", "45.0"));

    assertThat(prices.issues())
        .containsExactly(
            new GrainPriceIssue(
                YearMonth.of(2026, 11),
                LocalDate.of(2026, 12, 3),
                Map.of(
                    Grain.WHEAT_BREAD, new BigDecimal("25.0"),
                    Grain.MALTING_BARLEY, new BigDecimal("24.0"),
                    Grain.FEED_BARLEY, new BigDecimal("18.5"),
                    Grain.GRAIN_MAIZE, new BigDecimal("19.0"))),
            new GrainPriceIssue(
                YearMonth.of(2023, 11),
                LocalDate.of(2023, 12, 4),
                Map.of(Grain.WHEAT_BREAD, new BigDecimal("20.0"))));
  }

  /**
   * Stores an adopted issue.
   *
   * @param month the month
   * @param adoptedAt when adopted
   * @param values the prices by row
   */
  private void adopt(String month, String adoptedAt, Document values) {
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(mongo.getDb().getName())
          .getCollection("reference_price_issues")
          .insertOne(
              new Document("_id", month)
                  .append("issueMonth", month)
                  .append("calendarWeek", 48)
                  .append("prices", values)
                  .append("adoptedAt", Date.from(Instant.parse(adoptedAt))));
    }
  }
}

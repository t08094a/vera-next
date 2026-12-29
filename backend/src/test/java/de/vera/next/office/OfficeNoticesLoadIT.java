package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Load of the list of notices (046 SC-005): 5,000 notices open in at most two seconds. */
class OfficeNoticesLoadIT extends OfficeIntegrationTest {

  private static final int NOTICES_STORED = 5_000;

  /** Each of the trusted persons may create ten mandates a day. */
  private static final int PERSONS = 5;

  private static final int MANDATES_EACH = 10;

  /**
   * The first page names 50 different mandates, so every row decrypts a snapshot of its own; a late
   * page is as fast.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Liste mit 5.000 Meldungen in höchstens 2 Sekunden")
  void listsQuickly() throws Exception {
    for (int person = 0; person < PERSONS; person++) {
      TrustedPerson owner = loggedIn();
      for (int mandate = 0; mandate < MANDATES_EACH; mandate++) {
        createClosedMandate(owner);
      }
    }
    addOlderNotices();
    TrustedPerson reader = clerk();
    json(reader, NOTICES + "?status=OPEN&page=0");

    for (int page : List.of(0, 99)) {
      long started = System.nanoTime();
      String list = body(get(reader, NOTICES + "?status=OPEN&page=" + page));
      long millis = (System.nanoTime() - started) / 1_000_000;

      assertThat(JsonPath.<Integer>read(list, "$.totalItems")).isEqualTo(NOTICES_STORED);
      assertThat(JsonPath.<List<Object>>read(list, "$.items[?(@.mandateState=='AVAILABLE')]"))
          .hasSize(50);
      assertThat(millis).as("page %d", page).isLessThanOrEqualTo(2_000);
    }
  }

  /** Fills up with older notices of the same mandates. */
  private void addOlderNotices() {
    List<Document> newest = stored();
    assertThat(newest).hasSize(PERSONS * MANDATES_EACH);
    List<Document> older = new ArrayList<>();
    for (int i = 0; i < NOTICES_STORED - newest.size(); i++) {
      Document copy = new Document(newest.get(i % newest.size()));
      copy.put("_id", String.format("load%018d", i));
      copy.put("occurredAt", Date.from(clock.instant().minus(i + 1L, ChronoUnit.HOURS)));
      older.add(copy);
    }
    mongo.getCollection("office_notices").insertMany(older);
  }
}

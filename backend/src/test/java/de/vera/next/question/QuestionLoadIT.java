package de.vera.next.question;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Load of the lists (050 SC-005): 5,000 questions open in at most two seconds. */
class QuestionLoadIT extends QuestionIntegrationTest {

  private static final int QUESTIONS = 5_000;

  /** First and last page of the office and of who asked. */
  @Test
  @DisplayName("Listen mit 5.000 Fragen in höchstens 2 Sekunden")
  void listsQuickly() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson reader = clerk();
    copies(asked(person, "Rabatt"));
    read(reader, OFFICE);
    read(person, OWN);

    for (int page : List.of(0, 99)) {
      quick(reader, OFFICE + "?page=" + page);
      quick(person, OWN + "?page=" + page);
    }
  }

  /**
   * Reads a full page and measures it.
   *
   * @param person who reads
   * @param path the list
   * @throws Exception if the request fails
   */
  private void quick(TrustedPerson person, String path) throws Exception {
    long started = System.nanoTime();
    JsonNode list = read(person, path);
    long millis = (System.nanoTime() - started) / 1_000_000;

    assertThat(list.path("totalItems").asInt()).isEqualTo(QUESTIONS);
    assertThat(list.path("items").size()).isEqualTo(50);
    assertThat(millis).as(path).isLessThanOrEqualTo(2_000);
  }

  /**
   * Fills up with older copies; their texts are bound to the first one and stay unreadable, which
   * costs the same work.
   *
   * @param id the question
   */
  private void copies(String id) {
    List<Document> copies = new ArrayList<>();
    for (int i = 1; i < QUESTIONS; i++) {
      Document copy = new Document(stored(id));
      copy.put("_id", String.format("load%018d", i));
      Date at = Date.from(clock.instant().minus(i, ChronoUnit.HOURS));
      copy.put("since", at);
      copy.put("changedAt", at);
      copies.add(copy);
    }
    mongo.getCollection(COLLECTION).insertMany(copies);
  }
}

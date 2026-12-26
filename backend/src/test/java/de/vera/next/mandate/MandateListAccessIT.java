package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.support.MongoTestSupport;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The list never says anything about mandates of others and returns nothing without a record (028
 * US5; FR-015, FR-016; SC-004; tasks.md T034).
 */
class MandateListAccessIT extends MandateIntegrationTest {

  private static final String ALL = "{\"status\":\"ALL\",\"query\":\"mustermann\"}";

  @MockitoSpyBean private SecurityEventLog events;

  /** Mandates of others with the same values change neither entries nor numbers. */
  @Test
  @DisplayName("gleiche Werte in fremden Mandaten ohne Einfluss auf Einträge und Anzahlen")
  void foreignMandatesHaveNoInfluence() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String own = createMandate(a);
    String before = body(list(a, ALL));
    String running = createMandate(b);
    String archived = createMandate(b);
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    String broken = createMandate(b);
    storeDirectly(broken, new Document("content", new org.bson.types.Binary(new byte[64])));

    String after = body(list(a, ALL));

    assertThat(after).isEqualTo(before).doesNotContain(running, archived, broken);
    assertThat(JsonPath.<List<String>>read(after, "$.items[*].id")).containsExactly(own);
  }

  /** Restricted and deleted mandates are missing in every status and every number (FR-015). */
  @Test
  @DisplayName("eingeschränkte und gelöschte Mandate in keinem Status und keiner Anzahl")
  void restrictedAndDeleted() throws Exception {
    TrustedPerson person = loggedIn();
    String restricted = createMandate(person);
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    storeDirectly(createMandate(person), new Document("status", "DELETED"));

    for (String status : List.of("RUNNING", "TERMINATED", "ARCHIVED", "ALL")) {
      String page = body(list(person, "{\"status\":\"" + status + "\"}"));
      assertThat(JsonPath.<List<Object>>read(page, "$.items")).as(status).isEmpty();
      assertThat((Integer) JsonPath.read(page, "$.totalInStatus")).as(status).isZero();
      assertThat((Integer) JsonPath.read(page, "$.unreadableItems")).as(status).isZero();
    }
  }

  /** Without recorded read there is no list, also with a term (FR-016). */
  @Test
  @DisplayName("ohne Protokolleintrag 503 und keine Mandatsdaten")
  void nothingWithoutEvent() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.MANDATE_LIST_READ, new IllegalStateException()))
        .when(events)
        .record(argThat(event -> event.type() == SecurityEventType.MANDATE_LIST_READ));

    MvcResult result = list(person, ALL);

    assertThat(result.getResponse().getStatus()).isEqualTo(503);
    assertThat(body(result))
        .doesNotContainIgnoringCase("mustermann")
        .doesNotContain("totalItems", id);
  }

  /** The list stores nothing but the counter and the event (FR-017, FR-019). */
  @Test
  @DisplayName("ein Abruf speichert nur Zähler und Ereignis, beide ohne Begriff und Mandatsdaten")
  void storesOnlyCounterAndEvent() throws Exception {
    TrustedPerson person = loggedIn();
    createMandate(person);
    Map<String, List<String>> before = storedOutsideOfSessions();

    assertThat(list(person, ALL).getResponse().getStatus()).isEqualTo(200);

    Map<String, List<String>> after = storedOutsideOfSessions();
    List<String> added = new ArrayList<>();
    for (String collection : List.of("usage_limits", "security_events")) {
      List<String> now = new ArrayList<>(after.remove(collection));
      now.removeAll(before.getOrDefault(collection, List.of()));
      before.remove(collection);
      assertThat(now).as(collection).hasSize(1);
      added.addAll(now);
    }
    assertThat(after).isEqualTo(before);
    assertThat(String.join("", added))
        .doesNotContainIgnoringCase("mustermann")
        .contains("MANDATE_LIST");
  }

  /**
   * Everything the application stored. The session is left out: it notes every request.
   *
   * @return the documents by collection
   */
  private Map<String, List<String>> storedOutsideOfSessions() {
    Map<String, List<String>> stored = new TreeMap<>();
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      var database = admin.getDatabase(MongoTestSupport.DATABASE);
      for (String collection : database.listCollectionNames()) {
        if (!"sessions".equals(collection)) {
          List<String> documents = new ArrayList<>();
          database.getCollection(collection).find().forEach(entry -> documents.add(entry.toJson()));
          stored.put(collection, documents);
        }
      }
    }
    return stored;
  }
}

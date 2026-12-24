package de.vera.next.mandate;

import static de.vera.next.mandate.DraftServiceIT.idOf;
import static de.vera.next.mandate.DraftServiceIT.save;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Load of saving and listing drafts (025 plan Performance Goals, SC-007): a large position draft is
 * saved quickly, a list of 500 drafts comes in under a second.
 */
class DraftLoadIT extends MandateIntegrationTest {

  /** 100 saves of a large draft take under 300 ms each on average. */
  @Test
  @DisplayName("100 Sicherungen eines großen Entwurfs im Mittel unter 300 ms")
  void savesQuickly() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String note = "Ä".repeat(1990);
    long started = System.nanoTime();

    for (int i = 0; i < 100; i++) {
      MvcResult result =
          save(
              person,
              "{\"form\":\"POSITION\",\"mandateId\":\""
                  + mandate
                  + "\",\"baseVersion\":0,\"values\":{\"title\":\"Pflug "
                  + i
                  + "\",\"description\":\""
                  + note
                  + "\",\"publicNote\":\""
                  + note
                  + "\",\"internalNote\":\""
                  + note
                  + "\"}}");
      assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    long averageMillis = (System.nanoTime() - started) / 100 / 1_000_000;
    assertThat(averageMillis).isLessThan(300);
  }

  /** A list of 500 drafts comes in under a second. */
  @Test
  @DisplayName("Liste mit 500 Entwürfen unter 1 Sekunde")
  void listsQuickly() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String first =
        idOf(
            save(
                person,
                "{\"form\":\"POSITION\",\"mandateId\":\""
                    + mandate
                    + "\",\"baseVersion\":0,\"values\":{\"title\":\"x\"}}"));
    Document template =
        mongo.getCollection("mandate_drafts").find(new Document("_id", first)).first();
    assertThat(template).isNotNull();
    for (int i = 1; i < 500; i++) {
      Document copy = new Document(template);
      copy.put("_id", String.format("load%018d", i));
      copy.put("targetKey", "POSITION/" + mandate + "/load" + i);
      mongo.getCollection("mandate_drafts").insertOne(copy);
    }
    get(person, "/api/drafts");
    long started = System.nanoTime();

    String list = body(get(person, "/api/drafts"));

    long millis = (System.nanoTime() - started) / 1_000_000;
    assertThat(JsonPath.<List<Object>>read(list, "$.drafts")).hasSize(500);
    assertThat(millis).isLessThan(1000);
  }
}

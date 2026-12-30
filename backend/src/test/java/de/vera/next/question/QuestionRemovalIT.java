package de.vera.next.question;

import static org.assertj.core.api.Assertions.assertThat;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** Questions go with their mandate (050 FR-020, plan T-Q10). */
class QuestionRemovalIT extends QuestionIntegrationTest {

  /** An erroneous creation takes only the questions about it along. */
  @Test
  @DisplayName("Fehlanlage gelöscht: Fragen dazu auch, die übrigen bleiben")
  void removedWithErroneousMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createClosedMandate(person);
    String other = asked(person, "Anderes Mandat", createClosedMandate(person));
    String general = asked(person, "Allgemein");
    asked(person, "Dazu", mandate);
    asked(person, "Auch dazu", mandate);

    MvcResult deleted =
        postJson(
            person,
            "/api/mandates/" + mandate + "/deletion",
            "{\"version\":" + versionOf(person, mandate) + ",\"confirmed\":true}");

    assertThat(deleted.getResponse().getStatus()).as(body(deleted)).isEqualTo(204);
    assertThat(mongo.getCollection(COLLECTION).distinct("_id", String.class))
        .containsExactlyInAnyOrder(other, general);
  }

  /** An objection too. */
  @Test
  @DisplayName("Widerspruch: Fragen zum Mandat gelöscht")
  void removedWithObjection() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createClosedMandate(person);
    asked(person, "Dazu", mandate);

    MvcResult objection =
        postJson(
            person,
            "/api/mandates/" + mandate + "/objection",
            "{\"version\":"
                + versionOf(person, mandate)
                + ",\"confirmed\":true,\"receivedOn\":\""
                + berlinToday()
                + "\"}");

    assertThat(objection.getResponse().getStatus()).as(body(objection)).isEqualTo(204);
    assertThat(count(COLLECTION, new Document())).isZero();
  }
}

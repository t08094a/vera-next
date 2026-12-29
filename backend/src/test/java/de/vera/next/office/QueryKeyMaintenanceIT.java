package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateKeyMaintenance;
import de.vera.next.support.MongoTestSupport;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

/** The key maintenance re-encrypts the texts of the queries (046 FR-024, plan T-G14). */
class QueryKeyMaintenanceIT extends OfficeIntegrationSupport {

  @Autowired private MandateKeyMaintenance maintenance;

  /**
   * Connects with the role of the maintenance, which may change the change log.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void maintenanceDatabase(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerMaintenanceConnection(registry);
  }

  /** Question and answer get the new key of their mandate and stay readable. */
  @Test
  @DisplayName("Frage und Antwort nach dem Schlüsselwechsel neu verschlüsselt und lesbar")
  void reencrypts() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    TrustedPerson manager = manager();
    String notice = onlyNotice();
    open(manager, notice);
    json(ask(manager, notice, "Frage eins"));
    JsonNode first = json(person, "/api/mandates/" + id + "/queries").path("queries").get(0);
    json(answer(person, id, first.path("id").asString(), "Antwort eins"));
    open(manager, notice);
    json(ask(manager, notice, "Frage zwei"));
    final Document before = answered();

    MandateKeyMaintenance.Report report = maintenance.reencryptAll();

    assertThat(report.skipped()).isZero();
    for (String field : new String[] {"question", "answer"}) {
      assertThat(answered().get(field, Binary.class)).isNotEqualTo(before.get(field, Binary.class));
    }
    JsonNode queries = json(logInAgain(person), "/api/mandates/" + id + "/queries").path("queries");
    assertThat(queries.valueStream().map(query -> query.path("question").asString()))
        .containsExactlyInAnyOrder("Frage eins", "Frage zwei");
    assertThat(queries.toString()).contains("Antwort eins");
  }

  /**
   * The stored answered query.
   *
   * @return the document
   */
  private Document answered() {
    Document found =
        mongo.getCollection("mandate_queries").find(new Document("status", "ANSWERED")).first();
    assertThat(found).isNotNull();
    return found;
  }
}

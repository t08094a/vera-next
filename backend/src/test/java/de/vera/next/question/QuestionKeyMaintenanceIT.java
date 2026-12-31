package de.vera.next.question;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.MongoTestSupport;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * Key maintenance of the questions (050 FR-017, plan T-Q11), with the database role {@code
 * veraMaintenance}.
 */
class QuestionKeyMaintenanceIT extends QuestionIntegrationSupport {

  @Autowired private QuestionKeyMaintenance maintenance;

  /**
   * Connects the context with the maintenance role.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void maintenanceDatabase(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerMaintenanceConnection(registry);
  }

  /** A new key and new ciphertexts, the same contents; a damaged question stops nothing. */
  @Test
  @DisplayName("neuer Schlüssel, gleicher Inhalt; beschädigte Frage übersprungen und unverändert")
  void reencrypts() throws Exception {
    TrustedPerson person = loggedIn();
    String id = asked(person, "Rabatt");
    ok(write(person, OWN, id, "Nachtrag", 1));
    String damaged = asked(person, "Beschädigt");
    mongo
        .getCollection(COLLECTION)
        .updateOne(
            new Document("_id", damaged),
            new Document("$set", new Document("subject", new Binary(new byte[64]))));
    JsonNode contents = read(person, OWN + "/" + id);
    Document before = stored(id);
    Document damagedBefore = stored(damaged);

    QuestionKeyMaintenance.Report report = maintenance.reencryptAll();

    assertThat(report).isEqualTo(new QuestionKeyMaintenance.Report(1, 1));
    Document after = stored(id);
    for (String field : new String[] {"dataKey", "subject", "entries"}) {
      assertThat(after.get(field)).as(field).isNotEqualTo(before.get(field));
    }
    assertThat(after.get("changedAt")).isEqualTo(before.get("changedAt"));
    assertThat(read(person, OWN + "/" + id)).isEqualTo(contents);
    assertThat(stored(damaged)).isEqualTo(damagedBefore);
    ok(write(person, OWN, id, "Noch etwas", 2));
  }
}

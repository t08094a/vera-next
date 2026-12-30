package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.ManyMandates;
import de.vera.next.protection.DataProtector;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** Load of the evaluation (048 SC-004): 1,000 mandates with 50 positions each in five seconds. */
class OtherPositionsLoadIT extends ProposalIntegrationTest {

  private static final int MANDATES = 1_000;

  private static final int POSITIONS = 50;

  @Autowired private DataProtector protector;

  /** Many different titles are the worst case for the comparison of similar ones. */
  @Test
  @DisplayName("1.000 Mandate mit je 50 Positionen in höchstens 5 Sekunden")
  void evaluatesQuickly() throws Exception {
    TrustedPerson person = loggedIn();
    String pattern = createMandate(person);
    added(person, pattern, position("Muster"));
    Document stored = mongo.getCollection("mandates").find(new Document("_id", pattern)).first();
    mongo
        .getCollection("mandates")
        .insertMany(
            ManyMandates.copies(
                protector, stored, MANDATES, POSITIONS, i -> "Gerätschaft " + (i % 10_000)));
    TrustedPerson manager = manager();
    json(get(manager, OTHER));

    long started = System.nanoTime();
    JsonNode answer = json(get(manager, OTHER));
    long millis = (System.nanoTime() - started) / 1_000_000;

    assertThat(answer.path("mandates").asInt()).isEqualTo(MANDATES + 1);
    assertThat(answer.path("rows")).hasSize(1_000);
    assertThat(answer.path("totalRows").asInt()).isEqualTo(10_001);
    assertThat(millis).isLessThanOrEqualTo(5_000);
  }
}

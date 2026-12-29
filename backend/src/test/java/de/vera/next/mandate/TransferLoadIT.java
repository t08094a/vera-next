package de.vera.next.mandate;

import static de.vera.next.mandate.TransferRequests.TRANSFERS;
import static de.vera.next.mandate.TransferRequests.decide;
import static de.vera.next.mandate.TransferRequests.offered;
import static de.vera.next.mandate.TransferRequests.ok;
import static de.vera.next.mandate.TransferRequests.read;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Load of a transfer (049 SC-005, plan T-H13): the largest offer of 1,000 mandates is shown,
 * offered and accepted, each within ten seconds.
 */
class TransferLoadIT extends MandateIntegrationTest {

  private static final int MANDATES = 1000;
  private static final Duration LIMIT = Duration.ofSeconds(10);

  /** All mandates of a person change hands at once. */
  @Test
  @DisplayName("1.000 Mandate auswählen, anbieten und annehmen, je unter 10 Sekunden")
  void largestTransfer() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String[] ids = mandates(createClosedMandate(from));

    long started = System.nanoTime();
    assertThat(read(from, TRANSFERS + "/candidates").path("mandates").size()).isEqualTo(MANDATES);
    assertThat(since(started)).isLessThan(LIMIT);
    started = System.nanoTime();
    String id = offered(from, to, ids);
    assertThat(since(started)).isLessThan(LIMIT);
    started = System.nanoTime();
    ok(decide(to, id, "acceptance"));
    assertThat(since(started)).isLessThan(LIMIT);

    assertThat(count("mandates", new Document("ownerId", to.id().value()))).isEqualTo(MANDATES);
    assertThat(count("change_log", new Document("action", "TRANSFERRED"))).isEqualTo(MANDATES);
  }

  /**
   * Copies a mandate, with its content under the same data key.
   *
   * @param id the mandate
   * @return the IDs of all mandates
   */
  private String[] mandates(String id) {
    Document template = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(template).isNotNull();
    List<Document> copies = new ArrayList<>();
    List<String> ids = new ArrayList<>(List.of(id));
    for (int i = 1; i < MANDATES; i++) {
      Document copy = new Document(template);
      copy.put("_id", "load%018d".formatted(i));
      copy.put("mandateNumber", template.getInteger("mandateNumber") + i);
      copy.put("creationRequestId", UUID.randomUUID());
      copies.add(copy);
      ids.add(copy.getString("_id"));
    }
    mongo.getCollection("mandates").insertMany(copies);
    return ids.toArray(String[]::new);
  }

  /**
   * Time since a start.
   *
   * @param started the value of {@link System#nanoTime()} then
   * @return the duration
   */
  private static Duration since(long started) {
    return Duration.ofNanos(System.nanoTime() - started);
  }
}

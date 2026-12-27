package de.vera.next.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.support.MongoTestSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Reading of the change log with values for an export (005 tasks.md T048; contracts/modules.md,
 * {@code audit}).
 */
class ChangeLogExportIT extends MandateIntegrationTest {

  @Autowired private ChangeLogExport changeLog;

  /**
   * Values are decrypted with the given key, only entries up to the time, oldest first; entries
   * without values are marked.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("entschlüsselt, nur bis until, sortiert; Einträge ohne Werte gekennzeichnet")
  void entries() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    Instant created = clock.instant();
    clock.advance(Duration.ofDays(1));
    person = logInAgain(person);
    updateMandate(person, id, 0, MandateTestData.named("Erika Musterfrau"));
    WrappedDataKey key = key(id);

    List<ChangeLogEntryValues> all = changeLog.entries(id, key, clock.instant());

    assertThat(all)
        .extracting(ChangeLogEntryValues::action)
        .containsExactly(ChangeAction.CREATED, ChangeAction.UPDATED);
    assertThat(all.getFirst().changes())
        .anySatisfy(change -> {
          assertThat(change.field()).isEqualTo("policyholder.lastName");
          assertThat(change.newValue()).isEqualTo(MandateTestData.NAME);
        });
    assertThat(all.get(1).changes())
        .singleElement()
        .satisfies(change -> assertThat(change.newValue()).isEqualTo("Erika Musterfrau"));
    assertThat(changeLog.entries(id, key, created)).hasSize(1);

    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("change_log")
          .updateOne(
              new Document("subjectId", id).append("action", "UPDATED"),
              new Document("$unset", new Document("changes", "")));
    }
    ChangeLogEntryValues stripped = changeLog.entries(id, key, clock.instant()).get(1);
    assertThat(stripped.valuesRemoved()).isTrue();
    assertThat(stripped.changes()).isEmpty();
  }

  /**
   * The data key of a mandate.
   *
   * @param id the public ID
   * @return the key
   */
  private WrappedDataKey key(String id) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    return WrappedDataKey.of(mandate.get("dataKey", Binary.class).getData());
  }

  /**
   * Only subjects with an entry of the action are named, each once.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("033: nennt nur Mandate mit einem Eintrag der Art")
  void subjectsWith() throws Exception {
    TrustedPerson person = loggedIn();
    String changed = createMandate(person);
    String created = createMandate(person);
    updateMandate(person, changed, 0, MandateTestData.named("Erika Musterfrau"));
    List<String> both = List.of(changed, created);

    assertThat(changeLog.subjectsWith(ChangeAction.UPDATED, both)).containsExactly(changed);
    assertThat(changeLog.subjectsWith(ChangeAction.CREATED, both))
        .containsExactlyInAnyOrder(changed, created);
    assertThat(changeLog.subjectsWith(ChangeAction.CREATED, List.of(created)))
        .containsExactly(created);
    assertThat(changeLog.subjectsWith(ChangeAction.IMPORTED, both)).isEmpty();
  }
}

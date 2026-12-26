package de.vera.next.mandate;

import static de.vera.next.mandate.DraftServiceIT.editDraft;
import static de.vera.next.mandate.DraftServiceIT.idOf;
import static de.vera.next.mandate.DraftServiceIT.save;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Derived states of drafts along the retention of their mandate (025 FR-007, FR-011, research R4):
 * archived mandates and deleted objects allow only discarding.
 */
class DraftRetentionIT extends MandateIntegrationTest {

  /** An archived mandate shows its draft as archived; active again, the draft is open again. */
  @Test
  @DisplayName("archiviert: nur löschen; wieder aktiv: wieder offen")
  void archivedAndActiveAgain() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String draft = idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"A\"}")));

    storeDirectly(mandate, new Document("status", "ARCHIVED"));
    assertThat((String) JsonPath.read(body(get(person, "/api/drafts/" + draft)), "$.state"))
        .isEqualTo("MANDATE_ARCHIVED");
    assertThat((String) JsonPath.read(body(get(person, "/api/drafts")), "$.drafts[0].state"))
        .isEqualTo("MANDATE_ARCHIVED");

    storeDirectly(mandate, new Document("status", "ACTIVE"));
    assertThat((String) JsonPath.read(body(get(person, "/api/drafts/" + draft)), "$.state"))
        .isEqualTo("OPEN");
  }

  /** A draft of a deleted position may only be discarded. */
  @Test
  @DisplayName("gelöschte Position: Objekt gelöscht, nur löschen")
  void deletedObject() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String position = addGeneralPosition(person, mandate, 0, "deadStock", "10.00");
    String draft =
        idOf(
            save(
                person,
                "{\"form\":\"POSITION\",\"mandateId\":\""
                    + mandate
                    + "\",\"objectId\":\""
                    + position
                    + "\",\"baseVersion\":1,\"values\":{\"title\":\"x\"}}"));

    removePosition(person, mandate, position, 1);

    assertThat((String) JsonPath.read(body(get(person, "/api/drafts/" + draft)), "$.state"))
        .isEqualTo("OBJECT_DELETED");
    assertThat(count("mandate_drafts", new Document("_id", draft))).isEqualTo(1);
  }
}

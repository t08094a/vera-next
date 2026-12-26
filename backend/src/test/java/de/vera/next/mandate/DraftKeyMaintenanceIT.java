package de.vera.next.mandate;

import static de.vera.next.mandate.DraftServiceIT.editDraft;
import static de.vera.next.mandate.DraftServiceIT.idOf;
import static de.vera.next.mandate.DraftServiceIT.save;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.support.MongoTestSupport;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The key maintenance re-encrypts drafts with new data keys (025 FR-015, research R2). */
class DraftKeyMaintenanceIT extends MandateIntegrationSupport {

  @Autowired private MandateKeyMaintenance maintenance;

  /**
   * Connects the context with the maintenance role.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void maintenanceDatabase(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerMaintenanceConnection(registry);
  }

  /** Drafts get a new data key and stay readable, also the name of a new mandate. */
  @Test
  @DisplayName("Entwürfe mit neuem Schlüssel, danach weiter lesbar")
  void reencryptsDrafts() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String edit = idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"Erika\"}")));
    String create =
        idOf(save(person, "{\"form\":\"MANDATE_CREATE\",\"values\":{\"lastName\":\"Hof Neu\"}}"));
    byte[] before = dataKey(edit);

    MandateKeyMaintenance.Report report = maintenance.reencryptAll();

    assertThat(report.drafts()).isEqualTo(2);
    assertThat(report.skipped()).isZero();
    assertThat(dataKey(edit)).isNotEqualTo(before);
    person = logInAgain(person);
    assertThat(
            (String) JsonPath.read(body(get(person, "/api/drafts/" + edit)), "$.values.lastName"))
        .isEqualTo("Erika");
    assertThat(body(get(person, "/api/drafts"))).contains("Hof Neu");
    assertThat(create).isNotEqualTo(edit);
  }

  /**
   * The stored data key of a draft.
   *
   * @param id the draft
   * @return the wrapped key bytes
   */
  private byte[] dataKey(String id) {
    Document draft = mongo.getCollection("mandate_drafts").find(new Document("_id", id)).first();
    assertThat(draft).isNotNull();
    return draft.get("dataKey", Binary.class).getData();
  }
}

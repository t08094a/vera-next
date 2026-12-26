package de.vera.next.mandate.internal.draft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationSupport;
import de.vera.next.mandate.MandateKeyMaintenance;
import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * A save that read a draft before the key maintenance never writes the old key back (code review
 * 025, FR-015).
 */
class DraftReplaceRaceIT extends MandateIntegrationSupport {

  @Autowired private DraftStore store;
  @Autowired private DraftProtection protection;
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

  /** The replace with the key read before the run is refused; the stored key stays the new one. */
  @Test
  @DisplayName("Ersetzen mit dem alten Schlüssel nach der Schlüsselpflege abgewiesen")
  void oldKeyNotWrittenBack() throws Exception {
    TrustedPerson person = loggedIn();
    String draftId =
        JsonPath.read(
            body(
                person
                    .browser()
                    .send(
                        put("/api/drafts")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(
                                "{\"form\":\"MANDATE_CREATE\",\"values\":{\"lastName\":\"Alt\"}}"))),
            "$.id");
    DraftDocument before = store.findOwn(person.id().value().toString(), draftId).orElseThrow();

    maintenance.reencryptAll();
    DraftDocument rotated = store.findOwn(person.id().value().toString(), draftId).orElseThrow();
    boolean replaced =
        store.replace(
            new DraftDocument(
                before.id(),
                before.accountId(),
                before.target(),
                before.baseVersion(),
                DraftDocument.StoredState.OPEN,
                before.dataKey(),
                protection.encrypt(Map.of("lastName", "Neu"), before.dataKey(), before.id()),
                new byte[0],
                before.createdAt(),
                Instant.now(),
                null));

    assertThat(replaced).isFalse();
    DraftDocument after = store.findOwn(person.id().value().toString(), draftId).orElseThrow();
    assertThat(after.dataKey()).isEqualTo(rotated.dataKey());
    assertThat(protection.decrypt(after)).containsEntry("lastName", "Alt");
  }
}

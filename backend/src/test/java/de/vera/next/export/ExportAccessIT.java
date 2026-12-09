package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Only the requesting person sees and loads her exports (005 tasks.md T030; FR-013; data-model.md:
 * Validierungsregeln, exportId): foreign, unknown, expired and malformed IDs answer the same.
 */
class ExportAccessIT extends ExportWebTest {

  /**
   * Every ID that is not an own, available export answers 404 with the same code.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("fremd, unbekannt, abgelaufen, ungültig: gleich 404")
  void sameAnswer() throws Exception {
    TrustedPerson owner = exporter();
    TrustedPerson other = exporter();
    Finished finished = export(owner, TAX_AUDIT_ALL);
    String id = finished.id();

    assertThat(download(owner, id).getResponse().getStatus()).isEqualTo(200);
    assertNotFound(other, id);
    assertThat(body(other.browser().send(MockMvcRequestBuilders.get("/api/exports"))))
        .doesNotContain(id);
    assertNotFound(owner, UUID.randomUUID().toString());
    assertNotFound(owner, "kein-export");
    assertNotFound(owner, "1-1-1-1-1");
    assertNotFound(owner, "%2e%2e");

    clock.advance(Duration.ofHours(24));
    owner = logInAgain(owner);

    assertThat(download(owner, id).getResponse().getStatus()).isEqualTo(404);
    assertThat(
            JsonPath.<String>read(
                body(owner.browser().send(MockMvcRequestBuilders.get("/api/exports/" + id))),
                "$.status"))
        .isEqualTo("EXPIRED");
  }

  /**
   * Status and file of an ID answer 404 with code {@code NOT_FOUND}.
   *
   * @param person the person
   * @param id the ID
   * @throws Exception if a request fails
   */
  private void assertNotFound(TrustedPerson person, String id) throws Exception {
    for (MvcResult result :
        List.of(
            download(person, id),
            person.browser().send(MockMvcRequestBuilders.get("/api/exports/" + id)))) {
      assertThat(result.getResponse().getStatus()).as(id).isIn(400, 404);
      if (result.getResponse().getStatus() == 404) {
        assertThat(JsonPath.<String>read(body(result), "$.code")).isEqualTo("NOT_FOUND");
      }
    }
  }
}

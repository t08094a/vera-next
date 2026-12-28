package de.vera.next.trustedperson;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The own profiles for printing and PDF over HTTP (036 US3, US4; FR-001 to FR-005, FR-030, FR-032
 * to FR-034; plan.md T-P2, T-P5, T-P7). Roles are checked in {@code AuthorizationMatrixIT}.
 */
@ExtendWith(OutputCaptureExtension.class)
class OutputProfilesIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String PROFILES = "/api/trusted-person/output-profiles";

  private static final String NO_OWN_PDF =
      "{\"favouriteId\":\"certificate-and-contents\",\"blankPages\":[],\"own\":[]}";

  /**
   * Without stored profiles the given ones are answered, the first is the favourite.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne eigene Profile: vorgegebene, Stand 0, erstes ist Favorit")
  void predefined() throws Exception {
    MvcResult result = get(loggedIn(), PROFILES);

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    JsonNode body = json(result);
    assertThat(body.path("version").asLong()).isZero();
    assertThat(body.path("print").path("favouriteId").asString()).isEqualTo("complete");
    assertThat(body.path("print").path("profiles")).hasSize(3);
    assertThat(body.path("pdf").path("favouriteId").asString())
        .isEqualTo("certificate-and-contents");
    assertThat(body.path("pdf").path("profiles")).hasSize(1);
    assertThat(body.path("print").path("profiles").get(0))
        .isEqualTo(
            JSON.readTree(
                """
                {"id":"complete","name":"Gesamtausdruck","predefined":true,"blankPages":false,
                 "parts":[{"document":"CERTIFICATE","copies":3},{"document":"CONTENTS","copies":2}]}
                """));
  }

  /**
   * Own profiles are stored in their list only, changed, set as favourite and removed; another
   * person keeps her own.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("anlegen, Favorit, löschen; Listen und Personen getrennt")
  void ownProfiles() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson other = loggedIn();

    JsonNode created =
        ok(save(person, 0, list("single", "\"complete\"", own(null, "Für das Büro"))));
    assertThat(created.path("version").asLong()).isEqualTo(1);
    JsonNode profile = created.path("print").path("profiles").get(3);
    String id = profile.path("id").asString();
    assertThat(profile.path("name").asString()).isEqualTo("Für das Büro");
    assertThat(profile.path("predefined").asBoolean()).isFalse();
    assertThat(profile.path("blankPages").asBoolean()).isTrue();
    assertThat(created.path("print").path("profiles").get(0).path("blankPages").asBoolean())
        .as("Leerseiten am vorgegebenen Profil")
        .isTrue();
    assertThat(created.path("pdf").path("profiles")).hasSize(1);

    ok(save(person, 1, list(id, "", own(id, "Umbenannt"))));
    JsonNode renamed = json(get(person, PROFILES));
    assertThat(renamed.path("print").path("favouriteId").asString()).isEqualTo(id);
    assertThat(renamed.path("print").path("profiles").get(3).path("name").asString())
        .isEqualTo("Umbenannt");
    assertThat(json(get(other, PROFILES)).path("version").asLong()).isZero();

    JsonNode removed = ok(save(person, 2, list("complete", "", "")));
    assertThat(removed.path("print").path("profiles")).hasSize(3);
    assertThat(
            mongo
                .getCollection("trusted_person_output_profiles")
                .find(new Document("_id", person.id().value().toString()))
                .first())
        .isNotNull();
  }

  /**
   * A stale version, invalid fields, unknown fields and wrong types store nothing.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("alter Stand 409, Feldfehler 422, unbekannte Felder und Typen 400")
  void refused() throws Exception {
    TrustedPerson person = loggedIn();
    ok(save(person, 0, list("single", "", "")));

    MvcResult stale = save(person, 0, list("complete", "", ""));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(stale)).contains("STALE_VERSION");
    MvcResult invalid = save(person, 1, list("single", "", own(null, "Einzeldruck")));
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(invalid))
        .contains("print.own[0].name")
        .contains("DUPLICATE")
        .doesNotContain("Einzeldruck");
    MvcResult noVersion =
        put(person, "{\"print\":" + list("single", "", "") + ",\"pdf\":" + NO_OWN_PDF + "}");
    assertThat(noVersion.getResponse().getStatus()).isEqualTo(422);
    assertThat(put(person, "{\"version\":1,\"account\":\"x\"}").getResponse().getStatus())
        .isEqualTo(400);
    assertThat(put(person, "{\"version\":\"1\"}").getResponse().getStatus()).isEqualTo(400);
    assertThat(json(get(person, PROFILES)).path("version").asLong()).isEqualTo(1);
  }

  /**
   * At most 60 storages per hour (FR-033).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("höchstens 60 Speichervorgänge je Stunde")
  void usageLimit() throws Exception {
    TrustedPerson person = loggedIn();
    for (int version = 0; version < 60; version++) {
      ok(save(person, version, list("single", "", "")));
    }

    assertThat(save(person, 60, list("single", "", "")).getResponse().getStatus()).isEqualTo(429);
    clock.advance(Duration.ofHours(1));
    ok(save(person, 60, list("single", "", "")));
  }

  /**
   * The name of a profile never appears in the log (FR-034).
   *
   * @param output the captured log
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Name eines Profils nicht im Log")
  void nameNotLogged(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    ok(save(person, 0, list("single", "", own(null, "Markerprofil"))));
    save(person, 1, list("unknown", "", own(null, "Markerprofil")));

    assertThat(output).doesNotContain("Markerprofil");
  }

  /**
   * Stores a list for printing next to the given list for PDF.
   *
   * @param person the person
   * @param version the version read before
   * @param print the list for printing as JSON
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult save(TrustedPerson person, long version, String print) throws Exception {
    return put(
        person, "{\"version\":" + version + ",\"print\":" + print + ",\"pdf\":" + NO_OWN_PDF + "}");
  }

  /**
   * Sends a body.
   *
   * @param person the person
   * @param json the body
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult put(TrustedPerson person, String json) throws Exception {
    return person
        .browser()
        .send(
            MockMvcRequestBuilders.put(PROFILES)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
  }

  /**
   * A list as JSON.
   *
   * @param favourite the favourite
   * @param blankPages IDs of given profiles with blank pages as JSON strings
   * @param own the own profile as JSON, or empty
   * @return the JSON
   */
  private static String list(String favourite, String blankPages, String own) {
    return "{\"favouriteId\":\"%s\",\"blankPages\":[%s],\"own\":[%s]}"
        .formatted(favourite, blankPages, own);
  }

  /**
   * An own profile with two certificates and one contents, with blank pages.
   *
   * @param id the ID, or {@code null}
   * @param name the name
   * @return the JSON
   */
  private static String own(String id, String name) {
    return """
    {"id":%s,"name":"%s","blankPages":true,
     "parts":[{"document":"CERTIFICATE","copies":2},{"document":"CONTENTS","copies":1}]}
    """
        .formatted(id == null ? "null" : "\"" + id + "\"", name);
  }

  /**
   * Checks success and reads the answer.
   *
   * @param result the result
   * @return the answer
   * @throws Exception if the body cannot be read
   */
  private static JsonNode ok(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return json(result);
  }

  /**
   * Reads an answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the body cannot be read
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }
}

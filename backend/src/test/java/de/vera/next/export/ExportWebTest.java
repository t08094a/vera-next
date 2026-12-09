package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.AccountRole;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.support.IdentityTestSupport;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.FileHeader;
import org.bson.Document;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base of the tests of exports in the web application (feature 005): an exporter with the roles
 * trusted person and „Export“, requests, waiting for the background job, opening the archive.
 */
public abstract class ExportWebTest extends MandateIntegrationTest {

  /** JSON of the requests and answers. */
  protected static final JsonMapper JSON = JsonMapper.builder().build();

  /** Body of an export for the tax audit of all mandates. */
  protected static final String TAX_AUDIT_ALL =
      "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"ALL\"}}";

  /** Longest wait for the background job. */
  private static final Duration WAIT = Duration.ofSeconds(60);

  /**
   * A logged in trusted person who also has the role „Export“.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  protected TrustedPerson exporter() throws Exception {
    TrustedPerson person = loggedIn();
    provisioning.grantRole(person.username(), AccountRole.EXPORT);
    return person;
  }

  /**
   * Renews the login with both factors.
   *
   * @param person the person
   * @throws Exception if a request fails
   */
  protected static void renew(TrustedPerson person) throws Exception {
    person.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, person.passkey());
  }

  /**
   * Requests an export.
   *
   * @param person the person
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult request(TrustedPerson person, String body) throws Exception {
    return person.browser().sendJson(MockMvcRequestBuilders.post("/api/exports"), body);
  }

  /**
   * Requests an export after a renewed login and waits until it is finished.
   *
   * @param person the person
   * @param body the body
   * @return ID, password and final state
   * @throws Exception if a request fails
   */
  protected Finished export(TrustedPerson person, String body) throws Exception {
    renew(person);
    MvcResult accepted = request(person, body);
    assertThat(accepted.getResponse().getStatus()).isEqualTo(202);
    JsonNode answer = json(accepted);
    String id = answer.path("export").path("id").asString();
    return new Finished(id, answer.path("password").asString(), awaitFinished(person, id));
  }

  /**
   * Waits until an export is no longer running.
   *
   * @param person the person
   * @param id the export
   * @return the state
   * @throws Exception if a request fails or the job takes too long
   */
  protected static JsonNode awaitFinished(TrustedPerson person, String id) throws Exception {
    Instant end = Instant.now().plus(WAIT);
    while (Instant.now().isBefore(end)) {
      JsonNode state =
          json(person.browser().send(MockMvcRequestBuilders.get("/api/exports/" + id)));
      if (!"RUNNING".equals(state.path("status").asString())) {
        return state;
      }
      Thread.sleep(50);
    }
    throw new AssertionError("export still running");
  }

  /**
   * Downloads an export.
   *
   * @param person the person
   * @param id the export
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult download(TrustedPerson person, String id) throws Exception {
    return person.browser().send(MockMvcRequestBuilders.get("/api/exports/" + id + "/file"));
  }

  /**
   * Opens a downloaded archive with the password.
   *
   * @param archive the bytes of the archive
   * @param password the password
   * @return name to content of each entry
   * @throws IOException if the archive cannot be read
   */
  protected static Map<String, String> open(byte[] archive, String password) throws IOException {
    Path file = Files.createTempFile("export", ".zip");
    try {
      Files.write(file, archive);
      Map<String, String> entries = new LinkedHashMap<>();
      try (ZipFile zip = new ZipFile(file.toFile(), password.toCharArray())) {
        for (FileHeader header : zip.getFileHeaders()) {
          try (InputStream in = zip.getInputStream(header)) {
            entries.put(
                header.getFileName(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
          }
        }
      }
      return entries;
    } finally {
      Files.deleteIfExists(file);
    }
  }

  /**
   * Counts stored security events of a type.
   *
   * @param type the type
   * @return the number
   */
  protected long events(String type) {
    return count("security_events", new Document("type", type));
  }

  /**
   * Reads a JSON answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the body cannot be read
   */
  protected static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }

  /**
   * A finished export.
   *
   * @param id the export
   * @param password the password shown once
   * @param state the state after the job
   */
  protected record Finished(String id, String password, JsonNode state) {}
}

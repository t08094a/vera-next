package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.internal.legacy.LegacyPackageReader;
import de.vera.next.mandate.internal.legacy.LegacyTestFiles;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

/** The mark of mandates taken over before feature 033 (033 FR-013, research R3a). */
class TakenOverBootstrapIT extends MandateIntegrationTest {

  private static final String FILE = "gueltig-2.vera";

  @Autowired private TakenOverBootstrap bootstrap;

  /** A mandate imported before 033 is marked once and then closes without handover. */
  @Test
  @DisplayName("früher übernommenes Mandat wird einmal gekennzeichnet und schließt ohne Datum")
  void marksEarlierImport() throws Exception {
    TrustedPerson person = loggedIn();
    String imported = importMandate(person);
    String entered = createMandate(person);
    removeMark(imported);
    final long version = versionOf(person, imported);

    assertThat(bootstrap.run()).isEqualTo(1);
    assertThat(bootstrap.run()).isZero();

    assertThat(takenOver(person, imported)).containsExactly(true);
    assertThat(takenOver(person, entered)).isEmpty();
    assertThat(versionOf(person, imported)).isEqualTo(version);
    assertThat(close(person, imported).getResponse().getStatus()).isEqualTo(200);
    assertThat(close(person, entered).getResponse().getStatus()).isEqualTo(422);
  }

  /** Later versions of an imported mandate need no mark and get none. */
  @Test
  @DisplayName("Version 2 eines übernommenen Mandats bleibt ohne Kennzeichen")
  void leavesLaterVersions() throws Exception {
    TrustedPerson person = loggedIn();
    String imported = importMandate(person);
    assertThat(close(person, imported).getResponse().getStatus()).isEqualTo(200);
    assertThat(bootstrap.run()).isZero();
    MvcResult opened =
        postJson(
            person,
            "/api/mandates/" + imported + "/versions",
            "{\"version\":" + versionOf(person, imported) + "}");
    assertThat(opened.getResponse().getStatus()).isEqualTo(200);

    assertThat(bootstrap.run()).isZero();
    assertThat(takenOver(person, imported)).isEmpty();
  }

  /**
   * Imports an artificial file of the old system.
   *
   * @param person the trusted person
   * @return the ID of the mandate
   * @throws Exception if the request fails
   */
  private String importMandate(TrustedPerson person) throws Exception {
    mongo
        .getCollection("organisation")
        .replaceOne(
            new Document("_id", "legacy_import"),
            new Document("_id", "legacy_import").append("enabled", true).append("version", 1L),
            new com.mongodb.client.model.ReplaceOptions().upsert(true));
    byte[] file = LegacyTestFiles.read(FILE);
    String decisions =
        "[{\"entryId\":\"" + LegacyPackageReader.sha256(file) + "\",\"action\":\"IMPORT\"}]";
    MvcResult result =
        person
            .browser()
            .send(
                multipart("/api/legacy-import")
                    .file(new MockMultipartFile("file", FILE, null, file))
                    .file(
                        new MockMultipartFile(
                            "decisions",
                            "",
                            MediaType.APPLICATION_JSON_VALUE,
                            decisions.getBytes(StandardCharsets.UTF_8))));
    return JsonPath.read(body(result), "$.results[0].mandateId");
  }

  /**
   * Puts a mandate into the state in which an import before 033 left it.
   *
   * @param id the mandate
   */
  private void removeMark(String id) {
    mongo
        .getCollection("mandates")
        .updateOne(
            new Document("_id", id),
            new Document("$unset", new Document("openVersion.takenOver", "")));
  }

  /**
   * The mark in the answer of the server.
   *
   * @param person the owner
   * @param id the mandate
   * @return {@code true} once, or nothing without the mark
   * @throws Exception if the request fails
   */
  private List<Boolean> takenOver(TrustedPerson person, String id) throws Exception {
    return JsonPath.read(body(get(person, "/api/mandates/" + id)), "$..takenOver");
  }

  /**
   * Closes version 1 without a date of handover.
   *
   * @param person the owner
   * @param id the mandate
   * @return the answer
   * @throws Exception if the request fails
   */
  private MvcResult close(TrustedPerson person, String id) throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/versions/open/close",
        "{\"version\":" + versionOf(person, id) + "}");
  }
}

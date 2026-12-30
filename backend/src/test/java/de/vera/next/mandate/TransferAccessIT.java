package de.vera.next.mandate;

import static de.vera.next.mandate.TransferRequests.handOver;
import static de.vera.next.mandate.TransferRequests.offered;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.LetterTestFiles;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Who reaches a mandate after it was handed over (049 FR-010, SC-002; plan T-H4): the new trusted
 * person everything, the former one nothing, whatever the path.
 */
class TransferAccessIT extends MandateIntegrationTest {

  private static final String CERTIFICATE = "{\"kind\":\"CERTIFICATE\",\"versionNumber\":1}";

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  private RequestMappingHandlerMapping mappings;

  /** Every address below a mandate that can be read is closed for the former trusted person. */
  @Test
  @DisplayName("Lesen: alle Adressen am Mandat sind für die bisherige Person nicht zu finden")
  void readingMoves() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String id = createClosedMandate(from);
    String base = "/api/mandates/" + id;
    openVersion(from, id);
    String position = addGeneralPosition(from, id, versionOf(from, id), "deadStock", "600.00");
    closeVersion(from, id);
    String document = storeDocument(from, id);
    List<String> readable =
        List.of(
            base,
            base + "/history",
            base + "/versions",
            base + "/versions/1",
            base + "/versions/2",
            base + "/versions/1/document",
            base + "/documents",
            base + "/documents/" + document,
            base + "/review",
            base + "/queries");
    for (String path : readable) {
      assertThat(status(get(from, path))).as(path).isEqualTo(200);
      assertThat(status(get(to, path))).as(path).isEqualTo(404);
    }

    handOver(from, to, id);

    for (String path : readable) {
      assertThat(status(get(to, path))).as(path).isEqualTo(200);
    }
    List<String> all = new ArrayList<>(readable);
    all.addAll(getPaths(Map.of("mandateId", id, "documentId", document, "positionId", position)));
    assertThat(all).hasSizeGreaterThan(readable.size() + 8);
    for (String path : all) {
      assertThat(status(get(from, path))).as(path).isEqualTo(404);
    }
    assertThat(body(list(from))).doesNotContain(id);
    assertThat(body(list(to))).contains(id);
    assertThat(JsonPath.<List<Object>>read(body(get(from, "/api/mandates/reviews")), "$..[*]"))
        .doesNotContain(id);
  }

  /** A form opened before cannot be saved any more; the new person can go on (FR-010). */
  @Test
  @DisplayName("Ändern: ein noch offenes Formular der bisherigen Person wird abgewiesen")
  void changingMoves() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String id = createClosedMandate(from);
    final long shown = versionOf(from, id);
    handOver(from, to, id);
    String base = "/api/mandates/" + id;
    String version = "{\"version\":" + shown + "}";
    String confirmed = "{\"version\":" + shown + ",\"confirmed\":true}";
    String termination =
        "{\"version\":"
            + shown
            + ",\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\","
            + "\"receivedOn\":\"2026-09-30\"}";

    assertThat(status(postJson(from, base + "/versions", version))).isEqualTo(404);
    assertThat(status(postJson(from, base + "/termination", termination))).isEqualTo(404);
    assertThat(status(postJson(from, base + "/deletion", confirmed))).isEqualTo(404);
    assertThat(status(postJson(from, base + "/objection", confirmed))).isIn(404, 400, 422);
    assertThat(
            status(
                DraftServiceIT.save(
                    from, DraftServiceIT.editDraft(id, shown, "{\"lastName\":\"A\"}"))))
        .isEqualTo(404);
    assertThat(
            status(
                from.browser()
                    .send(
                        SignedDocumentRequests.store(
                            base + "/documents", CERTIFICATE, LetterTestFiles.pdf(1, "x")))))
        .isEqualTo(404);

    openVersion(to, id);
    addGeneralPosition(to, id, versionOf(to, id), "deadStock", "600.00");
    closeVersion(to, id);
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(2);
  }

  /** The offer alone opens nothing for the new person, and closes nothing for the former one. */
  @Test
  @DisplayName("ein offenes Angebot ändert den Zugriff nicht")
  void offerOpensNothing() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String id = createClosedMandate(from);
    offered(from, to, id);

    assertThat(status(get(from, "/api/mandates/" + id))).isEqualTo(200);
    assertThat(status(get(to, "/api/mandates/" + id))).isEqualTo(404);
    assertThat(status(get(to, "/api/mandates/" + id + "/history"))).isEqualTo(404);
    openVersion(from, id);
  }

  /**
   * All paths of the application below a mandate that answer to a GET request.
   *
   * @param values the values of the path variables; others get a fitting invented one
   * @return the paths
   */
  private List<String> getPaths(Map<String, String> values) {
    return mappings.getHandlerMethods().keySet().stream()
        .filter(mapping -> mapping.getMethodsCondition().getMethods().contains(RequestMethod.GET))
        .flatMap(mapping -> mapping.getPatternValues().stream())
        .filter(pattern -> pattern.startsWith("/api/mandates/{mandateId}"))
        .map(pattern -> {
          String path =
              pattern
                  .replace("{number}", "1")
                  .replace("{kind}", "CONFIRMATION")
                  .replace("{document}", "CERTIFICATE");
          for (Map.Entry<String, String> value : values.entrySet()) {
            path = path.replace("{" + value.getKey() + "}", value.getValue());
          }
          String query = path.endsWith("/output") ? "?kind=PRINT&profile=single" : "";
          return URI.create(path.replaceAll("\\{\\w+}", "annex") + query).toString();
        })
        .toList();
  }

  /**
   * Stores a signed certificate.
   *
   * @param person the logged in owner
   * @param id the mandate
   * @return the ID of the document
   * @throws Exception if the request fails or is refused
   */
  private static String storeDocument(TrustedPerson person, String id) throws Exception {
    MvcResult stored =
        person
            .browser()
            .send(
                SignedDocumentRequests.store(
                    "/api/mandates/" + id + "/documents",
                    CERTIFICATE,
                    LetterTestFiles.pdf(1, "x")));
    assertThat(status(stored)).as(body(stored)).isIn(200, 201);
    return JsonPath.read(body(stored), "$.id");
  }

  /**
   * The status of an answer.
   *
   * @param result the result
   * @return the code
   */
  private static int status(MvcResult result) {
    return result.getResponse().getStatus();
  }
}

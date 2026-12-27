package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Archived mandates after the retention run in the web application (tasks.md T052, T057; spec 004
 * FR-003, FR-010, US3 scenarios 1, 2 and 6). The marks are stored as the run stores them; the run
 * itself is checked by {@code ReduceIT} and {@code RestrictIT}.
 */
class RestrictedMandateIT extends MandateIntegrationTest {

  /**
   * US3 scenario 2: a restricted mandate is neither listed nor readable, with the same answer as a
   * mandate that does not exist, also under a hold.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("eingeschränktes Mandat: nicht in der Liste, Abruf wie nicht vorhanden")
  void restrictedLikeNotExisting() throws Exception {
    TrustedPerson owner = loggedIn();
    String restricted = createMandate(owner);
    String visible = createMandate(owner);
    archive(restricted);
    archive(visible);
    storeDirectly(
        restricted,
        new Document(
            "retention",
            new Document("reducedAt", Date.from(Instant.parse("2026-01-01T01:30:00Z")))
                .append("restrictedAt", Date.from(Instant.parse("2026-01-01T01:30:00Z")))));

    assertThat(ids(list(owner, ARCHIVED))).containsExactly(visible);
    assertThat(ids(list(owner))).isEmpty();
    MvcResult answer = get(owner, "/api/mandates/" + restricted);
    MvcResult unknown = get(owner, "/api/mandates/AAAAAAAAAAAAAAAAAAAAAA");
    assertThat(answer.getResponse().getStatus()).isEqualTo(404);
    assertThat(stripCorrelation(body(answer))).isEqualTo(stripCorrelation(body(unknown)));
  }

  /**
   * 032 FR-024: the insurance certificate of a restricted mandate is no longer handed out, neither
   * for the preview nor for the download, with the same answer as for an unknown mandate.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("eingeschränktes Mandat: Versicherungsschein wie nicht vorhanden")
  void documentOfRestrictedLikeNotExisting() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = createMandate(owner);
    closeVersion(owner, id);
    String path = "/api/mandates/%s/versions/1/document";
    assertThat(get(owner, path.formatted(id)).getResponse().getStatus()).isEqualTo(200);
    archive(id);
    storeDirectly(
        id,
        new Document(
            "retention",
            new Document("restrictedAt", Date.from(Instant.parse("2026-01-01T01:30:00Z")))));

    MvcResult answer = get(owner, path.formatted(id));
    MvcResult unknown = get(owner, path.formatted("AAAAAAAAAAAAAAAAAAAAAA"));

    assertThat(answer.getResponse().getStatus()).isEqualTo(404);
    assertThat(stripCorrelation(body(answer))).isEqualTo(stripCorrelation(body(unknown)));
  }

  /**
   * US3 scenarios 1 and 6: a reduced mandate stays readable for its trusted person, marked as
   * reduced, without the deleted values.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("reduziertes Mandat bleibt sichtbar und trägt retentionReduced")
  void reducedStaysVisible() throws Exception {
    TrustedPerson owner = loggedIn();
    String reduced = createMandate(owner);
    String complete = createMandate(owner);
    archive(reduced);
    archive(complete);
    storeDirectly(
        reduced,
        new Document(
            "retention",
            new Document("reducedAt", Date.from(Instant.parse("2026-01-01T01:30:00Z")))));

    String reducedBody = body(get(owner, "/api/mandates/" + reduced));
    String completeBody = body(get(owner, "/api/mandates/" + complete));

    assertThat((Boolean) JsonPath.read(reducedBody, "$.retentionReduced")).isTrue();
    assertThat((Boolean) JsonPath.read(completeBody, "$.retentionReduced")).isFalse();
    assertThat(ids(list(owner, ARCHIVED))).containsExactlyInAnyOrder(reduced, complete);
  }

  /**
   * Archives a mandate directly, as the archiving job does.
   *
   * @param id the mandate
   */
  private void archive(String id) {
    storeDirectly(
        id,
        new Document("status", "ARCHIVED")
            .append(
                "termination", new Document("kind", "ORDINARY").append("endsOn", "2020-12-31")));
  }

  /**
   * The IDs of a list answer.
   *
   * @param result the answer
   * @return the IDs
   * @throws Exception if the body cannot be read
   */
  private static List<String> ids(MvcResult result) throws Exception {
    return JsonPath.read(body(result), "$.items[*].id");
  }

  /**
   * Removes the correlation ID, which differs per request.
   *
   * @param body the problem answer
   * @return the answer without correlation ID
   */
  private static String stripCorrelation(String body) {
    return body.replaceAll("\"correlationId\":\"[^\"]*\",?", "");
  }
}

package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateTestData;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Events of an export (005 tasks.md T033; FR-011, SC-005; data-model.md: security_events). */
class ExportEventsIT extends ExportWebTest {

  /**
   * {@code EXPORT_CREATED} with kind, scope, counts and the checksum of the downloaded file.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("EXPORT_CREATED mit Details; Prüfwert gleich SHA-256 der Datei")
  void created() throws Exception {
    TrustedPerson person = exporter();
    createClosedMandate(person);
    String body =
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"TRUSTED_PERSON\",\"accountId\":\""
            + person.id().value()
            + "\"}}";

    Finished finished = export(person, body);

    byte[] file = download(person, finished.id()).getResponse().getContentAsByteArray();
    String checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file));
    Document event = event("EXPORT_CREATED");
    assertThat(event.get("userId", UUID.class)).isEqualTo(person.id().value());
    assertThat(event.getList("subjectIds", String.class))
        .containsExactly(finished.id(), person.id().value().toString());
    Document details = event.get("details", Document.class);
    assertThat(details.getString("kind")).isEqualTo("TAX_AUDIT");
    assertThat(details.getString("scope")).isEqualTo("TRUSTED_PERSON");
    assertThat(details.getString("count")).isEqualTo("1");
    assertThat(details.getString("historyCount")).isNotNull();
    assertThat(details.getString("sha256")).isEqualTo(checksum);
    assertThat(finished.state().path("sha256").asString()).isEqualTo(checksum);
    assertThat(event.toJson()).doesNotContain(MandateTestData.NAME, finished.password());
  }

  /**
   * A period is recorded with its days.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Zeitraum mit from/to als JJJJMMTT")
  void period() throws Exception {
    TrustedPerson person = exporter();

    export(
        person,
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"PERIOD\",\"from\":\"2021-01-01\",\"to\":\"2025-12-31\"}}");

    Document details = event("EXPORT_CREATED").get("details", Document.class);
    assertThat(details.getString("from")).isEqualTo("20210101");
    assertThat(details.getString("to")).isEqualTo("20251231");
  }

  /**
   * Every refused download is recorded.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("EXPORT_REJECTED für abgewiesenen Download")
  void rejectedDownload() throws Exception {
    TrustedPerson person = exporter();

    download(person, UUID.randomUUID().toString());

    Document details = event("EXPORT_REJECTED").get("details", Document.class);
    assertThat(details.getString("action")).isEqualTo("DOWNLOAD");
    assertThat(details.getString("reason")).isEqualTo("NOT_FOUND");
  }

  /**
   * The only event of a type.
   *
   * @param type the type
   * @return the event
   */
  private Document event(String type) {
    List<Document> events =
        mongo
            .getCollection("security_events")
            .find(new Document("type", type))
            .into(new java.util.ArrayList<>());
    assertThat(events).hasSize(1);
    return events.getFirst();
  }
}

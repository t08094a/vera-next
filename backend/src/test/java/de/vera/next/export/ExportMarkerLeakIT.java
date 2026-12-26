package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.support.MongoTestSupport;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Contents of mandates and the password appear only inside the encrypted file (005 tasks.md T034;
 * FR-014, SC-003): never in logs, events, error answers, headers, file names or {@code exports}.
 */
@ExtendWith(OutputCaptureExtension.class)
class ExportMarkerLeakIT extends ExportWebTest {

  /** Marker in the name of the policyholder. */
  private static final String MARKER = "Exportmarker Qz";

  /**
   * Creates, lists, downloads and refuses exports and searches everything outside the file.
   *
   * @param output the captured technical log
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Markerwerte und Passwort in keinem Log, Ereignis, Fehler, Header, Dateinamen")
  void nowhere(CapturedOutput output) throws Exception {
    TrustedPerson person = exporter();
    MandateInput valid = MandateTestData.valid();
    createClosedMandate(
        person,
        new MandateInput(
            new MandateInput.PolicyholderInput(null, null, MARKER, valid.policyholder().contact()),
            valid.address(),
            valid.directDebit(),
            valid.bankAccount(),
            valid.validFrom(),
            valid.memberSince(),
            valid.documentsHandedOverOn(),
            valid.publicNote(),
            valid.internalNote(),
            valid.vatDeductible(),
            valid.insuredSums()));
    List<String> outside = new ArrayList<>();
    outside.add(answer(request(person, TAX_AUDIT_ALL)));

    Finished finished = export(person, TAX_AUDIT_ALL);
    MvcResult file = download(person, finished.id());
    assertThat(
            open(file.getResponse().getContentAsByteArray(), finished.password())
                .get("export.json"))
        .as("die Datei enthält den Namen")
        .contains(MARKER);
    outside.add(headers(file));
    outside.add(
        new String(file.getResponse().getContentAsByteArray(), StandardCharsets.ISO_8859_1));
    outside.add(answer(person.browser().send(MockMvcRequestBuilders.get("/api/exports"))));
    outside.add(
        answer(person.browser().send(MockMvcRequestBuilders.get("/api/exports/" + finished.id()))));
    MvcResult running = request(person, TAX_AUDIT_ALL);
    String second = JsonPath.read(running.getResponse().getContentAsString(), "$.password");
    awaitFinished(person, JsonPath.read(running.getResponse().getContentAsString(), "$.export.id"));
    outside.add(answer(request(person, "{\"kind\":\"FULL\",\"scope\":{\"type\":\"ALL\"}}")));
    outside.add(answer(download(person, "kein-export")));
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      var database = admin.getDatabase(MongoTestSupport.DATABASE);
      for (String collection : List.of("security_events", "exports")) {
        for (Document document : database.getCollection(collection).find()) {
          outside.add(document.toJson());
        }
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside))
        .doesNotContain(MARKER)
        .doesNotContain(finished.password())
        .doesNotContain(second);
  }

  /**
   * Body and headers of an answer.
   *
   * @param result the result
   * @return the text
   * @throws Exception if the body cannot be read
   */
  private static String answer(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString() + headers(result);
  }

  /**
   * Text of all headers of an answer.
   *
   * @param result the result
   * @return the headers
   */
  private static String headers(MvcResult result) {
    StringBuilder text = new StringBuilder();
    for (String name : result.getResponse().getHeaderNames()) {
      text.append(name).append(": ").append(result.getResponse().getHeaders(name)).append('\n');
    }
    return text.toString();
  }
}

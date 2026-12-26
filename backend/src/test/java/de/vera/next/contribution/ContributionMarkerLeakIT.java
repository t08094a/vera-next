package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import de.vera.next.support.MongoTestSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The values of the lists of a preview are nowhere but in its answer (027 FR-015, FR-016; plan
 * T-B5, T-B8): in no collection, log, security event, error answer or header.
 */
@ExtendWith(OutputCaptureExtension.class)
class ContributionMarkerLeakIT extends ContributionTestSupport {

  private static final String NAME = "MarkerName7q";

  /** Total, contribution basis and contribution of the marked mandate; used nowhere else. */
  private static final List<String> SUMS = List.of("777001.11", "888001.22", "533.40");

  /**
   * The valid mandate without direct debit and with a marked name.
   *
   * @return the input
   */
  private static MandateInput marked() {
    MandateInput v = withoutDirectDebit();
    return new MandateInput(
        new PolicyholderInput(null, null, NAME, null),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * Namen und Summen stehen nur in der Antwort auf die Vorschau.
   *
   * @param output the captured technical log
   */
  @Test
  @DisplayName(
      "027: Namen und Summen der Listen in keiner Sammlung, keinem Protokoll, keinem Fehler")
  void valuesOnlyInTheAnswer(CapturedOutput output) throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    contract(
        owner,
        marked(),
        new TestVersion("2026-01-01", SUMS.get(1)),
        new TestVersion("2026-10-01", SUMS.get(0)));
    contract(owner, MandateTestData.valid(), new TestVersion("2026-01-01", "100000.00"));

    MvcResult answer = send(debit, "/preview", choice(debit, "2026-11-29"));
    JsonNode preview = json(answer);
    assertThat(preview.path("raised").toString()).contains(NAME).contains(SUMS);
    renew(debit);
    ObjectNode outdated = fileChoice(preview, false);
    ((ObjectNode) outdated.path("expected")).put("listCount", 7);
    MvcResult refused = send(debit, "/file", outdated);
    MvcResult file = send(debit, "/file", fileChoice(preview, false));
    MvcResult repeated = send(debit, "/file", fileChoice(preview, false));

    assertThat(refused.getResponse().getStatus()).isEqualTo(409);
    assertThat(file.getResponse().getStatus()).isEqualTo(200);
    assertThat(repeated.getResponse().getStatus()).isEqualTo(409);
    assertThat(answer.getResponse().getHeader("Cache-Control")).contains("no-store");
    List<String> outside =
        new ArrayList<>(
            List.of(
                output.getAll(),
                body(refused),
                body(repeated),
                file.getResponse().getContentAsString()));
    for (MvcResult result : List.of(answer, refused, file, repeated)) {
      for (String header : result.getResponse().getHeaderNames()) {
        outside.add(header + ": " + result.getResponse().getHeaders(header));
      }
    }
    // The closed versions carry their total as plain amount since 020 (data-model.md:
    // MandateVersion);
    // the lists of the preview must add nothing to any other collection.
    Set<String> searched = new TreeSet<>(mongo.getCollectionNames());
    assertThat(searched.remove("mandate_versions")).isTrue();
    assertThat(searched).contains("contribution_runs", "security_events", "mandates");
    // Read as root: the application has no access to some collections, such as deletion_records,
    // which exist here only if a deletion test ran before in the same process.
    try (MongoClient root = MongoTestSupport.openAdministratorClient()) {
      MongoDatabase database = root.getDatabase(mongo.getDb().getName());
      for (String collection : searched) {
        for (Document document : database.getCollection(collection).find()) {
          outside.add(document.toJson());
        }
      }
    }
    String everything = String.join("\n", outside);
    assertThat(everything).doesNotContain(NAME);
    for (String sum : SUMS) {
      assertThat(everything).as(sum).doesNotContain(sum);
    }
  }
}

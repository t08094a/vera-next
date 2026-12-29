package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.LetterTestFiles;
import de.vera.next.mandate.internal.OrphanPhotoCleanup;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * A mandate set to 0,00 € gets its insurance certificate back when the termination is revoked or
 * was recorded by mistake (spec 045 US3, US4; FR-009, FR-013 to FR-019, SC-003, SC-004; plan T-N5
 * to T-N7). Today is 2026-11-29.
 */
class ZeroVersionRevocationIT extends ZeroVersionTestSupport {

  @Autowired private MandateExport export;
  @Autowired private OrphanPhotoCleanup orphans;

  /** The certificate is as before the version of 0,00 €; master data stay as they are now. */
  @Test
  @DisplayName("Rücknahme: Inhalt, Summen und Foto wie zuvor, geänderte Anschrift bleibt")
  void revocationRestores() throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, NEXT_YEAR);
    String before = mandate(person, id);
    accepted(zero(person, id, "2027-01-15"));
    updateMandate(person, id, versionOf(person, id), moved(mandate(person, id)));

    String after = revoke(person, id);

    for (String part :
        List.of(
            "$.positions",
            "$.positionGroups",
            "$.buildings",
            "$.content.insuredSums",
            "$.content.policyholder",
            "$.totalSumNew",
            "$.totalSumPrevious",
            "$.lastVersion")) {
      Object expected = JsonPath.read(before, part);
      Object actual = JsonPath.read(after, part);
      assertThat(actual).as(part).isEqualTo(expected);
    }
    assertThat(JsonPath.<List<Boolean>>read(after, "$.positions[*].hasPhoto"))
        .containsExactly(true);
    assertThat((String) JsonPath.read(after, "$.content.address.street")).isEqualTo("Neuer Weg");
    Map<String, Object> plain = JsonPath.read(after, "$");
    assertThat(plain).doesNotContainKey("zeroVersion");
    assertThat(loggedFields(id, "TERMINATION_REVOKED"))
        .contains("versionLifted", "totalSumNew", "insuredSums.deadStock", "termination.revokedOn");
  }

  /** The signed certificate of a lifted version stays a proof and can be stored (044 FR-003). */
  @Test
  @DisplayName("aufgehobene Version: unterschriebener Schein lässt sich ablegen, gekennzeichnet")
  void signedCertificateOfLiftedVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);
    revoke(person, id);
    String path = "/api/mandates/" + id + "/documents";

    MvcResult stored =
        person
            .browser()
            .send(
                SignedDocumentRequests.store(
                    path,
                    "{\"kind\":\"CERTIFICATE\",\"versionNumber\":2}",
                    LetterTestFiles.pdf(1, "x")));

    assertThat(stored.getResponse().getStatus()).as(body(stored)).isEqualTo(201);
    assertThat(JsonPath.<List<Boolean>>read(body(get(person, path)), "$.versions[*].lifted"))
        .containsExactly(true, false);
  }

  /** The lifted version stays readable with its document, but counts nowhere (FR-014). */
  @Test
  @DisplayName("aufgehobene Version: mit Tag und Grund in der Übersicht, nicht in der Historie")
  void liftedVersionStaysReadable() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);
    assertThat(accepted(get(person, "/api/mandates/" + id + "/history"))).contains("REMOVED");
    revoke(person, id);

    String versions = versions(person, id);

    assertThat(JsonPath.<List<String>>read(versions, "$.items[*].status"))
        .containsExactly("CLOSED", "LIFTED");
    assertThat((String) JsonPath.read(versions, "$.items[1].liftedReason")).isEqualTo("REVOKED");
    assertThat((String) JsonPath.read(versions, "$.items[1].liftedAt")).startsWith("2026-11-29T");
    Map<String, Object> first = JsonPath.read(versions, "$.items[0]");
    assertThat(first).doesNotContainKeys("liftedAt", "liftedReason");
    assertThat(
            (String)
                JsonPath.read(
                    accepted(get(person, "/api/mandates/" + id + "/versions/2")),
                    "$.version.status"))
        .isEqualTo("LIFTED");
    assertThat(
            get(person, "/api/mandates/" + id + "/versions/2/document").getResponse().getStatus())
        .isEqualTo(200);
    assertThat(accepted(get(person, "/api/mandates/" + id + "/history"))).doesNotContain("REMOVED");
  }

  /** The next version gets a new number and is compared with the version that counts (FR-013). */
  @Test
  @DisplayName("nächste Version ist Nummer 3 und vergleicht mit Version 1")
  void nextVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);
    revoke(person, id);

    String opened = body(openVersion(person, id));
    assertThat((Integer) JsonPath.read(opened, "$.openVersion.number")).isEqualTo(3);
    assertThat((List<?>) JsonPath.read(opened, "$.openVersion.preview.positions")).isEmpty();
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "600.00");
    closeVersion(person, id);

    String versions = versions(person, id);
    assertThat(JsonPath.<List<Integer>>read(versions, "$.items[*].number"))
        .containsExactly(1, 2, 3);
    assertThat((String) JsonPath.read(versions, "$.items[2].kind")).isEqualTo("INCREASE");
    assertThat((String) JsonPath.read(versions, "$.items[2].totalSumPrevious"))
        .isEqualTo("4400.00");
    assertThat((String) JsonPath.read(versions, "$.items[2].totalSumNew")).isEqualTo("5000.00");
  }

  /** Discarding the next version goes back to the version that counts, not to the lifted one. */
  @Test
  @DisplayName("Verwerfen der nächsten Version führt zu Version 1 zurück")
  void discardNextVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);
    revoke(person, id);
    openVersion(person, id);

    String discarded =
        accepted(
            postJson(
                person,
                "/api/mandates/" + id + "/versions/open/discard",
                "{\"version\":" + versionOf(person, id) + "}"));

    assertThat((List<?>) JsonPath.read(discarded, "$.positions")).hasSize(1);
    assertThat((String) JsonPath.read(discarded, "$.totalSumNew")).isEqualTo("4400.00");
  }

  /** The search finds the position while the version counts and never in a lifted one (FR-013). */
  @Test
  @DisplayName("Suche: auf 0,00 € gesetzt ohne Treffer, nach der Rücknahme wieder in Version 1")
  void search() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);
    assertThat(hits(person, id, "")).isEmpty();

    revoke(person, id);

    assertThat(hits(person, id, "")).hasSize(1);
    assertThat(hits(person, id, ",\"versionNumber\":2")).isEmpty();
  }

  /** The version that counts decides whether a review of the sums is due (FR-013). */
  @Test
  @DisplayName("Überprüfung: nach der Rücknahme zählt der Abschluss der vorigen Version")
  void review() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);
    closedAt(id, "2020-02-01T09:00:00Z");
    assertThat(accepted(get(person, "/api/mandates/reviews"))).doesNotContain(id);

    revoke(person, id);

    assertThat(accepted(get(person, "/api/mandates/reviews"))).contains(id);
  }

  /** The export names the state that counts and marks the lifted version (FR-019). */
  @Test
  @DisplayName("Export: geltende Summe, aufgehobene Version mit Tag und Grund")
  void export() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);
    assertThat(exported().values()).containsEntry("insuredSums.total", "0.00");
    revoke(person, id);

    ExportedMandate mandate = exported();

    assertThat(mandate.values()).containsEntry("insuredSums.total", "4400.00");
    assertThat(mandate.versions())
        .extracting(ExportedVersion::liftedReason)
        .containsExactly(null, "REVOKED");
    assertThat(mandate.versions().getLast().liftedAt()).isNotNull();
    assertThat(mandate.history())
        .filteredOn(change -> "versionLifted".equals(change.field()))
        .extracting(ExportedChange::action, ExportedChange::newValue)
        .containsExactly(org.assertj.core.groups.Tuple.tuple("TERMINATION_REVOKED", "2"));
  }

  /** The photos wait for a revocation; photos nobody refers to go as before (FR-009). */
  @Test
  @DisplayName("nächtliches Aufräumen lässt die Fotos eines auf 0,00 € gesetzten Mandats stehen")
  void photosStay() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);
    Document photo = mongo.getCollection("mandate_photos").find().first();
    assertThat(photo).isNotNull();
    mongo.getCollection("mandate_photos").insertOne(photo.append("_id", "orphan"));
    clock.advance(Duration.ofHours(3));

    assertThat(orphans.run()).isEqualTo(1);

    assertThat(count("mandate_photos", new Document("mandateId", id))).isEqualTo(1);
    String after = revoke(logInAgain(person), id);
    assertThat(JsonPath.<List<Boolean>>read(after, "$.positions[*].hasPhoto"))
        .containsExactly(true);
  }

  /** A termination recorded by mistake takes the version of 0,00 € with it (FR-015). */
  @Test
  @DisplayName("Kündigung irrtümlich erfasst: Version 1 gilt wieder, Grund genannt")
  void terminationInError() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);

    String after = recordedInError(person, id, "termination");

    assertThat((String) JsonPath.read(after, "$.totalSumNew")).isEqualTo("4400.00");
    assertThat((List<?>) JsonPath.read(after, "$.positions")).hasSize(1);
    assertThat((String) JsonPath.read(versions(person, id), "$.items[1].liftedReason"))
        .isEqualTo("RECORDED_IN_ERROR");
    assertThat(loggedFields(id, "TERMINATION_RECORDED_IN_ERROR")).contains("versionLifted");

    terminate(person, id, "ORDINARY", NEXT_YEAR);
    String again = accepted(zero(person, id, berlinToday()));
    assertThat((Integer) JsonPath.read(again, "$.zeroVersion.number")).isEqualTo(3);
    assertThat((Integer) JsonPath.read(again, "$.zeroVersion.previousNumber")).isEqualTo(1);
  }

  /** A revocation recorded by mistake brings the same version back (FR-016). */
  @Test
  @DisplayName("Rücknahme irrtümlich erfasst: dieselbe 0-€-Version gilt wieder")
  void revocationInError() throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, NEXT_YEAR);
    accepted(zero(person, id, "2027-01-15"));
    String revoked = revoke(person, id);
    assertThat(JsonPath.<Map<String, Object>>read(revoked, "$.revocationUndo.zeroVersion"))
        .containsExactlyInAnyOrderEntriesOf(
            Map.of("number", 2, "validFrom", "2027-01-15", "appliesAgain", true));

    String after = recordedInError(person, id, "termination/revocation");

    assertThat((String) JsonPath.read(after, "$.totalSumNew")).isEqualTo("0.00");
    assertThat((String) JsonPath.read(after, "$.totalSumPrevious")).isEqualTo("4400.00");
    assertThat((List<?>) JsonPath.read(after, "$.positions")).isEmpty();
    assertThat((Integer) JsonPath.read(after, "$.zeroVersion.number")).isEqualTo(2);
    assertThat((String) JsonPath.read(after, "$.zeroVersion.validFrom")).isEqualTo("2027-01-15");
    assertThat(JsonPath.<List<String>>read(versions(person, id), "$.items[*].status"))
        .containsExactly("CLOSED", "CLOSED");
    assertThat(loggedFields(id, "REVOCATION_RECORDED_IN_ERROR"))
        .contains("versionLifted", "totalSumNew");
    assertThat((String) JsonPath.read(revoke(person, id), "$.totalSumNew")).isEqualTo("4400.00");
  }

  /** With an open or later version only the termination counts again (FR-016). */
  @Test
  @DisplayName("Rücknahme irrtümlich mit offener oder späterer Version: nur die Kündigung gilt")
  void revocationInErrorAfterNewVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String open = zeroed(person);
    revoke(person, open);
    openVersion(person, open);
    addGeneralPosition(person, open, versionOf(person, open), "deadStock", "600.00");
    String later = zeroed(person);
    revoke(person, later);
    openVersion(person, later);
    addGeneralPosition(person, later, versionOf(person, later), "deadStock", "600.00");
    closeVersion(person, later);

    for (String id : List.of(open, later)) {
      assertThat(
              (Boolean)
                  JsonPath.read(mandate(person, id), "$.revocationUndo.zeroVersion.appliesAgain"))
          .isFalse();

      String after = recordedInError(person, id, "termination/revocation");

      assertThat((String) JsonPath.read(after, "$.totalSumNew")).isEqualTo("5000.00");
      assertThat((String) JsonPath.read(after, "$.termination.kind")).isEqualTo("ORDINARY");
      Map<String, Object> plain = JsonPath.read(after, "$");
      assertThat(plain).doesNotContainKey("zeroVersion");
      assertThat((String) JsonPath.read(versions(person, id), "$.items[1].status"))
          .isEqualTo("LIFTED");
      assertThat(loggedFields(id, "REVOCATION_RECORDED_IN_ERROR")).doesNotContain("versionLifted");
    }
    String again = accepted(zero(person, later, berlinToday()));
    assertThat((Integer) JsonPath.read(again, "$.zeroVersion.number")).isEqualTo(4);
    assertThat((Integer) JsonPath.read(again, "$.zeroVersion.previousNumber")).isEqualTo(3);
  }

  /** Without a version of 0,00 € nothing about versions is named or changed. */
  @Test
  @DisplayName("ohne 0-€-Version bleibt die Rücknahme wie bisher")
  void withoutZeroVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, NEXT_YEAR);

    String after = revoke(person, id);

    Map<String, Object> undo = JsonPath.read(after, "$.revocationUndo");
    assertThat(undo).doesNotContainKey("zeroVersion");
    assertThat(loggedFields(id, "TERMINATION_REVOKED")).doesNotContain("versionLifted");
    assertThat(count("mandates", new Document("liftedVersions", new Document("$exists", true))))
        .isZero();
  }

  /**
   * The only mandate as exported completely.
   *
   * @return the mandate
   */
  private ExportedMandate exported() {
    List<ExportedMandate> mandates = new ArrayList<>();
    export.forEach(ExportScope.all(), ExportKind.FULL, mandates::add);
    assertThat(mandates).hasSize(1);
    return mandates.getFirst();
  }

  /**
   * Searches a mandate for its position.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param options further fields, each with a leading comma
   * @return the hits
   * @throws Exception if the request fails
   */
  private List<Object> hits(TrustedPerson person, String id, String options) throws Exception {
    return JsonPath.read(
        PositionSearchIT.search(
            this, person, "Testposition", ",\"mandateId\":\"" + id + "\"" + options),
        "$.hits");
  }

  /**
   * The content of a mandate after a move of the policyholder.
   *
   * @param mandate the body of the mandate
   * @return the input
   */
  private static MandateInput moved(String mandate) {
    MandateInput v = MandateTestData.valid();
    assertThat((String) JsonPath.read(mandate, "$.totalSumNew")).isEqualTo("0.00");
    return new MandateInput(
        v.policyholder(),
        new AddressInput("Neuer Weg", "1", "80331", "München"),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        MandateTestData.sums("0", "0", "0", "0", "0", "0", "0", "0", "0"));
  }
}

package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.AccountRole;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.VersionedTestMandates;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.protection.DataProtector;
import de.vera.next.support.IdentityTestSupport;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Helpers of the integration tests of the contribution collection (009, 027). */
abstract class ContributionTestSupport extends MandateIntegrationTest {

  protected static final JsonMapper JSON = JsonMapper.builder().build();

  protected static final String SETTINGS = "/api/admin/contribution/settings";

  protected static final String OVERVIEW = "/api/contribution";

  protected static final String CREDITOR_ID = "DE98ZZZ09999999999";

  protected static final String CLUB_IBAN = "DE02120300000000202051";

  /** Number and amount of a debit in the file. */
  private static final Pattern DEBIT =
      Pattern.compile(
          "<EndToEndId>B[0-9]+-([0-9]+)</EndToEndId>.*?<InstdAmt Ccy=\"EUR\">([0-9.]+)</InstdAmt>",
          Pattern.DOTALL);

  @Autowired protected DataProtector protector;

  /**
   * A holder of the role „Lastschrift“ who may create files with the valid settings.
   *
   * @return the holder
   * @throws Exception if a request fails
   */
  protected TrustedPerson readyHolder() throws Exception {
    configure(administrator());
    TrustedPerson debit = holder();
    confirm(debit);
    return debit;
  }

  /**
   * Creates a mandate with chosen closed versions.
   *
   * @param owner the trusted person
   * @param input the content; its start should be the one of the first version
   * @param versions the versions in the order of their closing
   * @return the public ID
   * @throws Exception if a request fails
   */
  protected String contract(TrustedPerson owner, MandateInput input, TestVersion... versions)
      throws Exception {
    String id = createClosedMandate(owner, input);
    VersionedTestMandates.replaceVersions(mongo, protector, id, versions);
    return id;
  }

  /**
   * Reads the mandate number.
   *
   * @param id the public ID
   * @return the number
   */
  protected int number(String id) {
    Document stored = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(stored).isNotNull();
    return stored.getInteger("mandateNumber");
  }

  /**
   * A choice with the newest version and the earliest due date of today.
   *
   * @param person the holder
   * @param referenceDate the reference day
   * @return the body
   * @throws Exception if a request fails
   */
  protected static ObjectNode choice(TrustedPerson person, String referenceDate) throws Exception {
    return JSON.createObjectNode()
        .put("referenceDate", referenceDate)
        .put("formatVersion", "pain.008.001.08")
        .put("dueDate", overview(person).path("earliestDueDate").asString());
  }

  /**
   * Reads the overview.
   *
   * @param person the holder
   * @return the overview
   * @throws Exception if the request fails
   */
  protected static JsonNode overview(TrustedPerson person) throws Exception {
    return json(person.browser().send(MockMvcRequestBuilders.get(OVERVIEW)));
  }

  /**
   * Sends a choice.
   *
   * @param person the holder
   * @param step {@code /preview} or {@code /file}
   * @param body the choice
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult send(TrustedPerson person, String step, ObjectNode body)
      throws Exception {
    return person.browser().sendJson(post(OVERVIEW + step), JSON.writeValueAsString(body));
  }

  /**
   * Loads a preview.
   *
   * @param person the holder
   * @param referenceDate the reference day
   * @return the preview
   * @throws Exception if the request fails or is refused
   */
  protected static JsonNode preview(TrustedPerson person, String referenceDate) throws Exception {
    MvcResult result = send(person, "/preview", choice(person, referenceDate));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return json(result);
  }

  /**
   * The choice of a file that follows a preview.
   *
   * @param preview the preview shown before
   * @param confirmRepeat whether the warning is confirmed
   * @return the body
   */
  protected static ObjectNode fileChoice(JsonNode preview, boolean confirmRepeat) {
    ObjectNode body =
        JSON.createObjectNode()
            .put("referenceDate", preview.path("referenceDate").asString())
            .put("formatVersion", preview.path("formatVersion").asString())
            .put("dueDate", preview.path("dueDate").asString())
            .put("confirmRepeat", confirmRepeat);
    body.putObject("expected")
        .put("debitCount", preview.path("debitCount").asInt())
        .put("debitSum", preview.path("debitSum").asString())
        .put("listCount", preview.path("listCount").asInt())
        .put("listSum", preview.path("listSum").asString());
    return body;
  }

  /**
   * Creates the file of a preview after a renewed login.
   *
   * @param person the holder
   * @param preview the preview
   * @return the XML
   * @throws Exception if the request fails or is refused
   */
  protected static String file(TrustedPerson person, JsonNode preview) throws Exception {
    renew(person);
    MvcResult result = send(person, "/file", fileChoice(preview, false));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
  }

  /**
   * Reads the amounts of a file.
   *
   * @param xml the file
   * @return mandate number to amount
   */
  protected static Map<Integer, String> amounts(String xml) {
    Map<Integer, String> amounts = new TreeMap<>();
    Matcher matcher = DEBIT.matcher(xml);
    while (matcher.find()) {
      amounts.put(Integer.parseInt(matcher.group(1)), matcher.group(2));
    }
    return amounts;
  }

  /**
   * Reads the code of a conflict.
   *
   * @param result the result
   * @return the code
   * @throws Exception if the body is no JSON
   */
  protected static String conflict(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(409);
    return json(result).path("code").asString();
  }

  /**
   * Reads the error of one field.
   *
   * @param result the result
   * @return for example {@code referenceDate OUT_OF_RANGE}
   * @throws Exception if the body is no JSON
   */
  protected static String fieldError(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
    JsonNode errors = json(result).path("errors");
    assertThat(errors).hasSize(1);
    return errors.get(0).path("field").asString() + " " + errors.get(0).path("code").asString();
  }

  /**
   * Stores cutoffs directly, for states from before 027 or from an earlier change.
   *
   * @param cutoffs the stored forms, or {@code null} to remove the field as before 027
   */
  protected void setCutoffs(@Nullable List<Document> cutoffs) {
    Document change =
        cutoffs == null
            ? new Document("$unset", new Document("reductionCutoffs", ""))
            : new Document("$set", new Document("reductionCutoffs", cutoffs));
    mongo.getCollection("contribution_settings").updateOne(new Document(), change);
  }

  /**
   * A logged in administrator.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  protected TrustedPerson administrator() throws Exception {
    TrustedPerson person = loggedIn();
    provisioning.grantRole(person.username(), AccountRole.ADMINISTRATOR);
    return person;
  }

  /**
   * A logged in holder of the role „Lastschrift“.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  protected TrustedPerson holder() throws Exception {
    TrustedPerson person = loggedIn();
    provisioning.grantRole(person.username(), AccountRole.DIRECT_DEBIT);
    return person;
  }

  /**
   * Stores valid settings as administrator.
   *
   * @param admin the administrator
   * @throws Exception if a request fails
   */
  protected void configure(TrustedPerson admin) throws Exception {
    renew(admin);
    assertThat(change(admin, settingsBody(0, CREDITOR_ID)).getResponse().getStatus())
        .isEqualTo(200);
  }

  /**
   * Confirms the creditor notice as holder.
   *
   * @param person the holder
   * @throws Exception if a request fails
   */
  protected static void confirm(TrustedPerson person) throws Exception {
    long version =
        json(person.browser().send(MockMvcRequestBuilders.get(OVERVIEW)))
            .path("creditorNotice")
            .path("creditorVersion")
            .asLong();
    assertThat(
            person
                .browser()
                .sendJson(
                    post(OVERVIEW + "/creditor-review"), "{\"creditorVersion\":" + version + "}")
                .getResponse()
                .getStatus())
        .isEqualTo(204);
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
   * Changes the settings.
   *
   * @param admin the administrator
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult change(TrustedPerson admin, ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(SETTINGS), JSON.writeValueAsString(body));
  }

  /**
   * Adds a cutoff for reductions to a body of the settings.
   *
   * @param body the body
   * @param month the month
   * @param day the day, or {@code null} for the last day of the month
   * @param from first day of the period
   * @param until last day of the period, or {@code null}
   */
  protected static void addCutoff(
      ObjectNode body, int month, @Nullable Integer day, String from, @Nullable String until) {
    body.withArray("reductionCutoffs")
        .addObject()
        .put("month", month)
        .put("day", day)
        .put("validFrom", from)
        .put("validUntil", until);
  }

  /**
   * A valid body of the settings: creditor, fiscal year from 1 January, 0.6 ‰ from 2026, shipped
   * validity of the versions and shipped cutoff.
   *
   * @param version the version read before
   * @param creditorId the creditor identifier
   * @return the body
   */
  protected static ObjectNode settingsBody(long version, String creditorId) {
    ObjectNode body = JSON.createObjectNode().put("version", version);
    body.putObject("creditor")
        .put("id", creditorId)
        .put("name", "Brandversicherung Musterdorf")
        .put("iban", CLUB_IBAN);
    body.put("fiscalYearStart", "01-01");
    body.put("remittance", "Beitrag {Wirtschaftsjahr} Mandat {Mandatsnummer}");
    body.putArray("premiumRates")
        .addObject()
        .put("perMille", "0.6")
        .put("validFrom", "2026-01-01")
        .put("note", "Beschluss der Vorstandschaft");
    var formats = body.putArray("formatVersions");
    formats
        .addObject()
        .put("code", "pain.008.001.02")
        .put("validFrom", "2014-02-01")
        .put("validUntil", "2026-11-14");
    formats.addObject().put("code", "pain.008.001.08").put("validFrom", "2023-11-17");
    addCutoff(body, 2, null, "2000-01-01", null);
    return body;
  }

  /**
   * An ordinary termination.
   *
   * @param endsOn the last day of the mandate
   * @return the stored termination
   */
  protected static Document termination(String endsOn) {
    return new Document("kind", "ORDINARY")
        .append("endsOn", endsOn)
        .append("receivedOn", "2026-03-01");
  }

  /**
   * The valid mandate without direct debit.
   *
   * @return the input
   */
  protected static MandateInput withoutDirectDebit() {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        false,
        null,
        v.validFrom(),
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * The valid mandate starting on 2027-01-01.
   *
   * @return the input
   */
  protected static MandateInput startingIn2027() {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        "2027-01-01",
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * Counts the security events of a type.
   *
   * @param type the type
   * @return the number
   */
  protected long events(String type) {
    return count("security_events", new Document("type", type));
  }

  /**
   * Reads an answer as JSON.
   *
   * @param result the result
   * @return the tree
   * @throws Exception if the body is no JSON
   */
  protected static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(body(result));
  }

  /**
   * Counts the refusals with a reason.
   *
   * @param reason the reason
   * @return the number
   */
  protected long rejected(String reason) {
    return count(
        "security_events",
        new Document("type", "CONTRIBUTION_REJECTED").append("details.reason", reason));
  }
}

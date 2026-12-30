package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.document.QrCodes;
import org.bson.Document;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** Helpers of the tests for checking presented certificates (047). */
abstract class CheckTestSupport extends OfficeIntegrationTest {

  static final String CHECKS = "/api/office/checks";

  static final String LEGACY_CHECKS = "/api/office/legacy-checks";

  /** Formed with Python for 417.000 €, 37 positions and the invented secret of the tests. */
  static final String LEGACY_CODE = "829FE84539F586069D62";

  /**
   * The check code printed on a version.
   *
   * @param owner the trusted person
   * @param id the mandate
   * @param version the version
   * @return the part of the QR code behind {@code #}
   * @throws Exception if the document cannot be read
   */
  String printedCode(TrustedPerson owner, String id, int version) throws Exception {
    byte[] pdf =
        get(owner, "/api/mandates/" + id + "/versions/" + version + "/document")
            .getResponse()
            .getContentAsByteArray();
    String link = QrCodes.read(pdf, 1);
    return link.substring(link.indexOf('#') + 1);
  }

  /**
   * Checks a code.
   *
   * @param member the logged in person
   * @param code the code
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult check(TrustedPerson member, String code) throws Exception {
    return postJson(member, CHECKS, "{\"code\":\"" + code + "\"}");
  }

  /**
   * Checks a code of the old system.
   *
   * @param member the logged in person
   * @param totalSum the total
   * @param positions the number of positions
   * @param code the code
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult checkLegacy(TrustedPerson member, long totalSum, long positions, String code)
      throws Exception {
    return postJson(
        member,
        LEGACY_CHECKS,
        "{\"totalSum\":%d,\"positionCount\":%d,\"code\":\"%s\"}"
            .formatted(totalSum, positions, code));
  }

  /**
   * Checks that a code is refused without a reason.
   *
   * @param result the result
   * @throws Exception if the body cannot be read
   */
  static void assertNotGenuine(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(body(result)).isEqualTo("{\"result\":\"NOT_GENUINE\",\"certificate\":null}");
  }

  /**
   * Checks a genuine code.
   *
   * @param member the logged in person
   * @param code the code
   * @return the main data
   * @throws Exception if it is not genuine
   */
  JsonNode genuine(TrustedPerson member, String code) throws Exception {
    JsonNode answer = json(check(member, code));
    assertThat(answer.path("result").asString()).isEqualTo("GENUINE");
    return answer.path("certificate");
  }

  /**
   * The last recorded check.
   *
   * @return the security event
   */
  Document lastCheck() {
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "OFFICE_CERTIFICATE_CHECKED"))
            .sort(new Document("occurredAt", -1).append("_id", -1))
            .first();
    assertThat(event).isNotNull();
    return event;
  }
}

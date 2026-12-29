package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.ChangeLogExport;
import de.vera.next.audit.FieldChange;
import de.vera.next.protection.WrappedDataKey;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import javax.imageio.ImageIO;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Helpers of the tests that set a terminated mandate to 0,00 € (spec 045). Today is 2026-11-29; an
 * ordinary termination received in September ends on 2026-12-31, one of today a year later.
 */
abstract class ZeroVersionTestSupport extends MandateIntegrationTest {

  @Autowired private ChangeLogExport changeLog;

  /** Receipt of a termination that ends this year. */
  static final String THIS_YEAR = "2026-09-15";

  /** Receipt of a termination that ends next year. */
  static final String NEXT_YEAR = "2026-11-20";

  /**
   * A mandate with a group, a position with photo of 1.000,00 € and single values of 3.400,00 €,
   * version 1 closed.
   *
   * @param person the trusted person
   * @return the public ID
   * @throws Exception if a request fails
   */
  String insured(TrustedPerson person) throws Exception {
    String id = createMandate(person);
    String positionId = addGeneralPosition(person, id, 0, "deadStock", "1000.00");
    ByteArrayOutputStream image = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "jpeg", image);
    MvcResult photo =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.put(
                        "/api/mandates/" + id + "/positions/" + positionId + "/photo")
                    .param("version", "1")
                    .contentType(MediaType.IMAGE_JPEG)
                    .content(image.toByteArray()));
    assertThat(photo.getResponse().getStatus()).as(body(photo)).isEqualTo(200);
    closeVersion(person, id);
    return id;
  }

  /**
   * An insured mandate with a termination.
   *
   * @param person the trusted person
   * @param receivedOn the receipt
   * @return the public ID
   * @throws Exception if a request fails
   */
  String terminated(TrustedPerson person, String receivedOn) throws Exception {
    String id = insured(person);
    terminate(person, id, "ORDINARY", receivedOn);
    return id;
  }

  /**
   * An insured, terminated mandate set to 0,00 € from today.
   *
   * @param person the trusted person
   * @return the public ID
   * @throws Exception if a request fails
   */
  String zeroed(TrustedPerson person) throws Exception {
    String id = terminated(person, NEXT_YEAR);
    accepted(zero(person, id, berlinToday()));
    return id;
  }

  /**
   * Records a termination.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param kind the kind
   * @param receivedOn the receipt
   * @throws Exception if the request fails or is refused
   */
  void terminate(TrustedPerson person, String id, String kind, String receivedOn) throws Exception {
    accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/termination",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"confirmed\":true,\"kind\":\""
                + kind
                + "\",\"receivedOn\":\""
                + receivedOn
                + "\",\"archivesImmediately\":false}"));
  }

  /**
   * Sends {@code setMandateToZero} for the current version of the mandate.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param validFrom the first day without cover
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult zero(TrustedPerson person, String id, String validFrom) throws Exception {
    return zero(person, id, versionOf(person, id), "\"" + validFrom + "\"");
  }

  /**
   * Sends {@code setMandateToZero}.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param version the version it is based on
   * @param validFrom the first day without cover as JSON
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult zero(TrustedPerson person, String id, long version, String validFrom) throws Exception {
    return postJson(
        person,
        path(id),
        "{\"version\":" + version + ",\"confirmed\":true,\"validFrom\":" + validFrom + "}");
  }

  /**
   * The path of setting a mandate to 0,00 €.
   *
   * @param id the mandate
   * @return the path
   */
  static String path(String id) {
    return "/api/mandates/" + id + "/zero-version";
  }

  /**
   * Revokes the termination today.
   *
   * @param person the trusted person
   * @param id the mandate
   * @return the body of the mandate
   * @throws Exception if the request fails or is refused
   */
  String revoke(TrustedPerson person, String id) throws Exception {
    return accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/termination/revocation",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"receivedOn\":\""
                + berlinToday()
                + "\"}"));
  }

  /**
   * Corrects a termination or a revocation recorded by mistake.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param what {@code termination} or {@code termination/revocation}
   * @return the body of the mandate
   * @throws Exception if the request fails or is refused
   */
  String recordedInError(TrustedPerson person, String id, String what) throws Exception {
    return accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/" + what + "/error",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"confirmed\":true"
                + (what.endsWith("revocation") ? ",\"archivesImmediately\":false" : "")
                + "}"));
  }

  /**
   * Expects a successful answer.
   *
   * @param result the result
   * @return its body
   * @throws Exception if the body cannot be read
   */
  static String accepted(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return body(result);
  }

  /**
   * Expects a conflict.
   *
   * @param result the result
   * @return its code
   * @throws Exception if the body cannot be read
   */
  static String conflict(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(409);
    return JsonPath.read(body(result), "$.code");
  }

  /**
   * Expects a rejected input with one error.
   *
   * @param result the result
   * @return field and code
   * @throws Exception if the body cannot be read
   */
  static String fieldError(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
    return JsonPath.read(body(result), "$.errors[0].field")
        + " "
        + JsonPath.read(body(result), "$.errors[0].code");
  }

  /**
   * Reads the page of a mandate.
   *
   * @param person the trusted person
   * @param id the mandate
   * @return the body
   * @throws Exception if the request fails
   */
  String mandate(TrustedPerson person, String id) throws Exception {
    return accepted(get(person, "/api/mandates/" + id));
  }

  /**
   * Reads the list of versions.
   *
   * @param person the trusted person
   * @param id the mandate
   * @return the body
   * @throws Exception if the request fails
   */
  String versions(TrustedPerson person, String id) throws Exception {
    return accepted(get(person, "/api/mandates/" + id + "/versions"));
  }

  /**
   * Names of the changed fields of the last change log entry of an action.
   *
   * @param id the mandate
   * @param action the action
   * @return the field paths
   */
  List<String> loggedFields(String id, String action) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    WrappedDataKey key = WrappedDataKey.of(mandate.get("dataKey", Binary.class).getData());
    return changeLog.entries(id, key, clock.instant().plusSeconds(1)).stream()
        .filter(entry -> action.equals(entry.action().name()))
        .reduce((earlier, later) -> later)
        .orElseThrow()
        .changes()
        .stream()
        .map(FieldChange::field)
        .toList();
  }
}

package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MvcResult;

/** Check of a code of the old system by the office (047 US4; FR-013 to FR-017). */
class LegacyCheckIT extends CheckTestSupport {

  /** The code covers total and number of positions. */
  @Test
  @DisplayName("Alter Prüfcode: passt nur zu Gesamtsumme und Anzahl, beides protokolliert")
  void check() throws Exception {
    TrustedPerson clerk = clerk();

    MvcResult genuine = checkLegacy(clerk, 417000, 37, LEGACY_CODE.toLowerCase(Locale.ROOT));
    assertThat(genuine.getResponse().getStatus()).isEqualTo(200);
    assertThat(body(genuine)).isEqualTo("{\"result\":\"GENUINE\"}");
    assertThat(lastCheck().get("details", Document.class))
        .isEqualTo(new Document("kind", "LEGACY").append("result", "GENUINE"));
    assertThat(lastCheck().get("subjectIds")).isNull();

    assertThat(body(checkLegacy(clerk, 418000, 37, LEGACY_CODE)))
        .isEqualTo("{\"result\":\"NOT_GENUINE\"}");
    assertThat(body(checkLegacy(clerk, 417000, 36, LEGACY_CODE)))
        .isEqualTo("{\"result\":\"NOT_GENUINE\"}");
    assertThat(events("OFFICE_CERTIFICATE_CHECKED")).isEqualTo(3);
  }

  /**
   * Values outside of the ranges are answered at their field and cost no attempt.
   *
   * @param totalSum the total
   * @param positions the number of positions
   * @param code the code
   * @param expected the field and its error
   * @throws Exception if a request fails
   */
  @ParameterizedTest(name = "{0} {1} {2}: {3}")
  @DisplayName("Ungültige Eingaben: Feldfehler, nichts protokolliert")
  @CsvSource({
    "-1, 37, 829FE84539F586069D62, totalSum OUT_OF_RANGE",
    "1000000000, 37, 829FE84539F586069D62, totalSum OUT_OF_RANGE",
    "417000, 0, 829FE84539F586069D62, positionCount OUT_OF_RANGE",
    "417000, 10001, 829FE84539F586069D62, positionCount OUT_OF_RANGE",
    "417000, 37, 829FE84539F586069D6, code INVALID_FORMAT",
    "417000, 37, 829FE84539F586069D6X, code INVALID_FORMAT",
  })
  void invalid(long totalSum, long positions, String code, String expected) throws Exception {
    MvcResult result = checkLegacy(manager(), totalSum, positions, code);

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
    assertThat(JSON.readTree(body(result)).path("errors")).hasSize(1);
    assertThat(
            JSON.readTree(body(result)).path("errors").get(0).path("field").asString()
                + " "
                + JSON.readTree(body(result)).path("errors").get(0).path("code").asString())
        .isEqualTo(expected);
    assertThat(events("OFFICE_CERTIFICATE_CHECKED")).isZero();
  }

  /** Missing values are named at each field. */
  @Test
  @DisplayName("Leerer Rumpf: drei Feldfehler; Kommazahl: abgelehnt")
  void missing() throws Exception {
    TrustedPerson manager = manager();

    MvcResult empty = postJson(manager, LEGACY_CHECKS, "{}");
    assertThat(empty.getResponse().getStatus()).isEqualTo(422);
    assertThat(JSON.readTree(body(empty)).path("errors")).hasSize(3);
    MvcResult decimal =
        postJson(
            manager,
            LEGACY_CHECKS,
            "{\"totalSum\":417000.5,\"positionCount\":37,\"code\":\"" + LEGACY_CODE + "\"}");
    assertThat(decimal.getResponse().getStatus()).isEqualTo(400);
  }
}

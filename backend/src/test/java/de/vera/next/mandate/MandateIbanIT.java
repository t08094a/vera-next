package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MvcResult;

/** IBAN rules per SEPA country at the API (007 US1, FR-001 to FR-003, FR-011, T-B3, T-B9). */
class MandateIbanIT extends MandateIntegrationTest {

  /**
   * Every violation is answered with field and code, without the value; nothing is stored.
   *
   * @param iban the IBAN of the case
   * @param code the expected code
   * @throws Exception if a request fails
   */
  @ParameterizedTest
  @CsvSource({
    "DE89-3704-0044-0532-0130-00, INVALID_CHARACTERS",
    "BR1800360305000010009795493C1, COUNTRY_NOT_ALLOWED",
    "DE8937040044053201300, INVALID_LENGTH",
    "DE89AB0400440532013000, INVALID_STRUCTURE",
    "DE89370400440532013001, INVALID_CHECKSUM",
  })
  @DisplayName("jede Regelverletzung: 422 mit Feld und Code, ohne Wert, nichts gespeichert")
  void refusesWithCode(String iban, String code) throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result = postJson(person, "/api/mandates", MandateTestData.createBodyWithIban(iban));

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    String body = body(result);
    List<String> fields = JsonPath.read(body, "$.errors[*].field");
    List<String> codes = JsonPath.read(body, "$.errors[*].code");
    assertThat(fields).containsExactly("bankAccount.iban");
    assertThat(codes).containsExactly(code).doesNotContain("FORMAT");
    assertThat(body).doesNotContain(iban).doesNotContain("3704");
    assertThat(count("mandates", new Document())).isZero();
  }

  /** A valid IBAN of another SEPA country is stored as typed. */
  @Test
  @DisplayName("gültige ausländische IBAN aus dem SEPA-Raum wird gespeichert")
  void storesForeignSepaIban() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result =
        postJson(
            person, "/api/mandates", MandateTestData.createBodyWithIban("AT611904300234573201"));

    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    String id = JsonPath.read(body(result), "$.id");
    String read = body(get(person, "/api/mandates/" + id));
    assertThat((String) JsonPath.read(read, "$.content.bankAccount.iban"))
        .isEqualTo("AT611904300234573201");
  }

  /**
   * The answer names the bank of a German IBAN from the directory in use, and nothing for a foreign
   * IBAN or an unknown bank code; the bank is never stored (007 US2, FR-008).
   *
   * @param iban the IBAN
   * @param name the expected name, empty for none
   * @param bic the expected BIC, empty for none
   * @throws Exception if a request fails
   */
  @ParameterizedTest
  @CsvSource({
    "DE89370400440532013000, Commerzbank Köln, COBADEFFXXX",
    "DE97990000000123456789, '', ''",
    "AT611904300234573201, '', ''",
  })
  @DisplayName("Antwort nennt Bank, Ort und BIC deutscher IBAN, sonst null; nie gespeichert")
  void answersWithBank(String iban, String name, String bic) throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result = postJson(person, "/api/mandates", MandateTestData.createBodyWithIban(iban));

    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    String created = body(result);
    String id = JsonPath.read(created, "$.id");
    String read = body(get(person, "/api/mandates/" + id));
    if (name.isEmpty()) {
      assertThat(JsonPath.<Object>read(created, "$.bank")).isNull();
      assertThat(JsonPath.<Object>read(read, "$.bank")).isNull();
    } else {
      assertThat((String) JsonPath.read(read, "$.bank.name")).isEqualTo(name);
      assertThat((String) JsonPath.read(read, "$.bank.place")).isEqualTo("Köln");
      assertThat((String) JsonPath.read(read, "$.bank.bic")).isEqualTo(bic);
      assertThat((String) JsonPath.read(created, "$.bank.name")).isEqualTo(name);
    }
    String stored = String.valueOf(mongo.getCollection("mandates").find().first());
    assertThat(stored).doesNotContain("Commerzbank").doesNotContain("COBADEFF");
  }
}

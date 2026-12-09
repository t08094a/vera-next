package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * IBAN rules per SEPA country at the API (007 US1, FR-001 to FR-003, FR-011, T-B3, T-B9).
 */
class MandateIbanIT extends MandateIntegrationTest {

  /**
   * The valid mandate with another IBAN.
   *
   * @param iban the IBAN
   * @return the input
   */
  private static MandateInput withIban(String iban) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        v.directDebit(),
        new BankAccountInput("Erika Mustermann", iban),
        v.validFrom(),
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * Sends {@code createMandate}.
   *
   * @param person the logged in person
   * @param input the content
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult create(TrustedPerson person, MandateInput input) throws Exception {
    return person
        .browser()
        .send(
            post("/api/mandates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    MandateTestData.json(MandateTestData.createBody(UUID.randomUUID(), input))));
  }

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

    MvcResult result = create(person, withIban(iban));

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

    MvcResult result = create(person, withIban("AT611904300234573201"));

    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    String id = JsonPath.read(body(result), "$.id");
    String read = body(get(person, "/api/mandates/" + id));
    assertThat((String) JsonPath.read(read, "$.content.bankAccount.iban"))
        .isEqualTo("AT611904300234573201");
  }
}

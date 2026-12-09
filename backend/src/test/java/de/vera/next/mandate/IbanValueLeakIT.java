package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Refused IBANs of every code and looked-up bank codes appear neither in answers, headers,
 * security events nor the technical log (007 T043, FR-011, T-B9).
 */
@ExtendWith(OutputCaptureExtension.class)
class IbanValueLeakIT extends MandateIntegrationTest {

  /** One refused IBAN per code; each holds the marker digits 3704004405 or the country BR. */
  private static final List<String> REFUSED =
      List.of(
          "DE89-3704-0044-0532-0130-00",
          "BR1800360305000010009795493C1",
          "DE8937040044053201300",
          "DE89AB0400440532013000",
          "DE89370400440532013001");

  /**
   * Sends {@code createMandate} with an IBAN.
   *
   * @param person the logged in person
   * @param iban the IBAN
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult create(TrustedPerson person, String iban) throws Exception {
    MandateInput v = MandateTestData.valid();
    MandateInput input =
        new MandateInput(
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
    return person
        .browser()
        .send(
            post("/api/mandates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    MandateTestData.json(MandateTestData.createBody(UUID.randomUUID(), input))));
  }

  /**
   * Sends every refused IBAN and one valid German IBAN, then searches all outputs.
   *
   * @param output the captured technical log
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("abgewiesene IBAN und Bankleitzahl in keiner Antwort, keinem Ereignis, keinem Log")
  void ibanNowhere(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    List<String> outside = new ArrayList<>();
    for (String iban : REFUSED) {
      MvcResult refused = create(person, iban);
      assertThat(refused.getResponse().getStatus()).isEqualTo(422);
      outside.add(body(refused));
      outside.add(refused.getResponse().getHeaderNames().toString());
      for (String name : refused.getResponse().getHeaderNames()) {
        outside.add(String.valueOf(refused.getResponse().getHeaderValues(name)));
      }
    }
    MvcResult valid = create(person, "DE89370400440532013000");
    assertThat(valid.getResponse().getStatus()).isEqualTo(201);
    for (Document event : mongo.getCollection("security_events").find()) {
      outside.add(event.toJson());
    }
    outside.add(output.getAll());

    for (String text : outside) {
      assertThat(text).doesNotContain("3704").doesNotContain("BR18").doesNotContain("0532");
    }
  }
}

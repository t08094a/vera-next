package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Refused IBANs of every code and looked-up bank codes appear neither in answers, headers, security
 * events nor the technical log (007 T043, FR-011, T-B9).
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
      MvcResult refused =
          postJson(person, "/api/mandates", MandateTestData.createBodyWithIban(iban));
      assertThat(refused.getResponse().getStatus()).isEqualTo(422);
      outside.add(body(refused));
      outside.add(refused.getResponse().getHeaderNames().toString());
      for (String name : refused.getResponse().getHeaderNames()) {
        outside.add(String.valueOf(refused.getResponse().getHeaderValues(name)));
      }
    }
    MvcResult valid =
        postJson(
            person, "/api/mandates", MandateTestData.createBodyWithIban("DE89370400440532013000"));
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

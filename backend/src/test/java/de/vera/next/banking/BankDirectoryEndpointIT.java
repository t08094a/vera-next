package de.vera.next.banking;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.banking.internal.ActiveBankDirectory;
import de.vera.next.mandate.MandateIntegrationTest;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** The whole directory for the lookup in the browser (007 T023, FR-006, FR-012). */
class BankDirectoryEndpointIT extends MandateIntegrationTest {

  @Autowired private ActiveBankDirectory directory;

  /**
   * Antwort nach Vertrag, ETag = Prüfsumme, nie zwischengespeichert ohne Prüfung.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Antwort nach Vertrag, ETag = Prüfsumme, nie zwischengespeichert ohne Prüfung")
  void answersDirectory() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result = person.browser().send(MockMvcRequestBuilders.get("/api/bank-directory"));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getHeader("ETag"))
        .isEqualTo("\"" + directory.current().checksum() + "\"");
    assertThat(result.getResponse().getHeader("Cache-Control"))
        .contains("no-cache")
        .contains("private");
    String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    assertThat((String) JsonPath.read(body, "$.validFrom")).isEqualTo("2026-12-07");
    assertThat((String) JsonPath.read(body, "$.validUntil")).isEqualTo("2027-03-07");
    Map<String, Object> commerzbank = JsonPath.read(body, "$.banks.37040044");
    assertThat(commerzbank)
        .containsOnlyKeys("name", "place", "bic")
        .containsEntry("name", "Commerzbank Köln")
        .containsEntry("place", "Köln")
        .containsEntry("bic", "COBADEFFXXX");
    assertThat(JsonPath.<Object>read(body, "$.banks.76026000.bic")).isNull();
  }

  /**
   * Komprimiert bei Accept-Encoding gzip; 304 bei passendem If-None-Match.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("komprimiert bei Accept-Encoding gzip; 304 bei passendem If-None-Match")
  void compressesAndRevalidates() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult zipped =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.get("/api/bank-directory")
                    .header("Accept-Encoding", "gzip, br"));
    assertThat(zipped.getResponse().getHeader("Content-Encoding")).isEqualTo("gzip");
    byte[] plain =
        new GZIPInputStream(new ByteArrayInputStream(zipped.getResponse().getContentAsByteArray()))
            .readAllBytes();
    assertThat(new String(plain, StandardCharsets.UTF_8)).contains("\"37040044\"");

    String etag = zipped.getResponse().getHeader("ETag");
    MvcResult unchanged =
        person
            .browser()
            .send(MockMvcRequestBuilders.get("/api/bank-directory").header("If-None-Match", etag));
    assertThat(unchanged.getResponse().getStatus()).isEqualTo(304);
    assertThat(unchanged.getResponse().getContentAsByteArray()).isEmpty();
  }
}

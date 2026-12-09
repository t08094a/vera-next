package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.LoginBrowser;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** CSRF protection of the request of an export (005 tasks.md T034; plan T-E11). */
class ExportCsrfIT extends ExportWebTest {

  /**
   * Without or with a wrong token the request is refused and nothing is created.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne bzw. mit falschem CSRF-Token 403, nichts erzeugt")
  void refusesWithoutToken() throws Exception {
    TrustedPerson person = exporter();
    renew(person);
    MockHttpServletRequestBuilder request =
        MockMvcRequestBuilders.post("/api/exports")
            .contentType(MediaType.APPLICATION_JSON)
            .content(TAX_AUDIT_ALL);

    assertThat(person.browser().perform(request).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            person
                .browser()
                .perform(request.header(LoginBrowser.CSRF_HEADER, "falsches-token"))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(count("exports", new Document())).isZero();
  }
}

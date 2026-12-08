package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.LoginBrowser;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * CSRF protection of the changing operations of the retention administration for an administrator
 * after a renewed login (tasks.md T043; plan T-L12). The matrix test sends them as a trusted
 * person, where the role alone already refuses them.
 */
class RetentionCsrfIT extends RetentionWebTest {

  /**
   * Without or with a wrong token every operation is refused and nothing changes.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Sperren, Aufheben, Rücknahme und Freigabe ohne CSRF-Token → 403")
  void refusesWithoutToken() throws Exception {
    admin.reauthenticate();
    set(admin.browser(), instanceHold());
    lift(admin.browser(), "INSTANCE");
    long guardBefore = guard();
    List<String> failures = new ArrayList<>();

    for (MockHttpServletRequestBuilder request :
        List.of(
            post(HOLDS)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(mandateHold(12345))),
            post(HOLDS + "/M-12345/lift"),
            delete(HOLDS + "/INSTANCE/lift"),
            post("/api/admin/retention/approvals/" + UUID.randomUUID()),
            post("/api/admin/retention/restore/confirmation"))) {
      int without = admin.browser().perform(request).getResponse().getStatus();
      int wrong =
          admin
              .browser()
              .perform(request.header(LoginBrowser.CSRF_HEADER, "falsches-token"))
              .getResponse()
              .getStatus();
      if (without != 403 || wrong != 403) {
        failures.add(request.buildRequest(null).getRequestURI() + ": " + without + " / " + wrong);
      }
    }

    assertThat(failures).isEmpty();
    assertThat(count("deletion_holds", new Document())).isEqualTo(1);
    assertThat(find("deletion_holds", "INSTANCE")).containsKey("liftEffectiveAt");
    assertThat(guard()).isEqualTo(guardBefore);
  }
}

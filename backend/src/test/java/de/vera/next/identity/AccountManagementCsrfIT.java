package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.LoginBrowser;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * CSRF protection of the changing operations of 003 for the roles that may call them: an
 * administrator after a renewed login and an anonymous browser of a reset (plan.md T-K14,
 * security-review.md). The matrix test sends them as a trusted person, where the role alone already
 * refuses them.
 */
class AccountManagementCsrfIT extends ResetIntegrationTest {

  /** Without or with a wrong token every operation is refused and nothing changes. */
  @Test
  @DisplayName("Sperren, Entsperren, Rücksetzcodes und Zurücksetzen ohne CSRF-Token → 403")
  void refusesWithoutToken() throws Exception {
    Person person = person();
    admin.reauthenticate();
    String accounts = "/api/admin/accounts/" + person.id();
    List<String> failures = new ArrayList<>();

    for (MockHttpServletRequestBuilder request :
        List.of(
            json(post(accounts + "/lock"), "{\"note\":\"Verdacht\"}"),
            post(accounts + "/unlock"),
            post(accounts + "/reset-code"),
            post(accounts + "/reset-code/revocation"))) {
      check(admin.browser(), request, failures);
    }
    LoginBrowser anonymous = new LoginBrowser(mvc);
    anonymous.state();
    check(
        anonymous,
        json(post("/api/reset/code"), "{\"username\":\"x\",\"code\":\"AAAA-AAAA-AAAA\"}"),
        failures);
    check(anonymous, json(post("/api/reset/password"), "{\"newPassword\":\"x\"}"), failures);
    check(anonymous, delete("/api/reset"), failures);

    assertThat(failures).isEmpty();
    Document account = account(person.username());
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    assertThat(account.containsKey("lock")).isFalse();
    assertThat(resetCodes(person.uuid())).isEmpty();
    assertThat(
            count(
                "security_events",
                new Document(
                    "type",
                    new Document(
                        "$in",
                        List.of(
                            "ACCOUNT_LOCKED",
                            "ACCOUNT_UNLOCKED",
                            "RESET_CODE_CREATED",
                            "RESET_CODE_REJECTED")))))
        .isZero();
  }

  /**
   * Sends a request without and with a wrong CSRF token and records answers other than 403.
   *
   * @param browser the browser with its session
   * @param request the request
   * @param failures the collected failures
   * @throws Exception if a request fails
   */
  private static void check(
      LoginBrowser browser, MockHttpServletRequestBuilder request, List<String> failures)
      throws Exception {
    int without = browser.perform(request).getResponse().getStatus();
    int wrong =
        browser
            .perform(request.header(LoginBrowser.CSRF_HEADER, "falsches-token"))
            .getResponse()
            .getStatus();
    if (without != 403 || wrong != 403) {
      failures.add(request.buildRequest(null).getRequestURI() + ": " + without + " / " + wrong);
    }
  }

  /**
   * Adds a JSON body.
   *
   * @param request the request
   * @param body the body
   * @return the request
   */
  private static MockHttpServletRequestBuilder json(
      MockHttpServletRequestBuilder request, String body) {
    return request.contentType(MediaType.APPLICATION_JSON).content(body);
  }
}

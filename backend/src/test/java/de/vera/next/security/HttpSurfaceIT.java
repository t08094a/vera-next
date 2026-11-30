package de.vera.next.security;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Exposed surface of the application for a logged in trusted person (tasks.md T121; ASVS 3.4.2,
 * 13.4.1, 13.4.4, 13.4.5).
 *
 * <p>No cross-origin sharing, no TRACE, no monitoring, documentation or repository paths.
 */
class HttpSurfaceIT extends MandateIntegrationTest {

  /** Paths that must not exist in the application. */
  private static final List<String> HIDDEN =
      List.of(
          "/actuator",
          "/actuator/env",
          "/actuator/health",
          "/v3/api-docs",
          "/swagger-ui.html",
          "/.git/config",
          "/.env",
          "/assets/");

  /** Even with two factors none of these paths answers with content. */
  @Test
  @DisplayName("keine Überwachungs-, Doku- oder Repository-Pfade")
  void hidesInternalPaths() throws Exception {
    TrustedPerson person = loggedIn();
    for (String path : HIDDEN) {
      MvcResult result = get(person, path);
      // 403 from deny-by-default for paths outside the allowlist, 404 for unknown page paths.
      assertThat(result.getResponse().getStatus()).as(path).isIn(403, 404);
      assertThat(body(result)).as(path).doesNotContain("\"_links\"").doesNotContain("[core]");
    }
  }

  /** TRACE is rejected and echoes nothing, not even the session cookie. */
  @Test
  @DisplayName("TRACE wird abgewiesen")
  void rejectsTrace() throws Exception {
    TrustedPerson person = loggedIn();
    MvcResult result =
        person.browser().send(MockMvcRequestBuilders.request(HttpMethod.TRACE, "/api/mandates"));
    assertThat(result.getResponse().getStatus()).isBetween(400, 499);
    assertThat(body(result)).doesNotContain("VERA_SESSION").doesNotContain("TRACE /api");
  }

  /** A foreign origin gets no CORS permission, neither in a preflight nor in a request. */
  @Test
  @DisplayName("kein CORS für fremde Ursprünge")
  void noCrossOriginSharing() throws Exception {
    TrustedPerson person = loggedIn();
    MvcResult request =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.get("/api/mandates")
                    .header("Origin", "https://angreifer.example"));
    MvcResult preflight =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.options("/api/mandates")
                    .header("Origin", "https://angreifer.example")
                    .header("Access-Control-Request-Method", "POST"));
    for (MvcResult result : List.of(request, preflight)) {
      assertThat(result.getResponse().getHeader("Access-Control-Allow-Origin")).isNull();
      assertThat(result.getResponse().getHeader("Access-Control-Allow-Credentials")).isNull();
    }
  }
}

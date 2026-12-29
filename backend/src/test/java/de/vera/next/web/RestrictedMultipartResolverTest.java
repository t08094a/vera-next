package de.vera.next.web;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.web.internal.RestrictedMultipartResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** Multipart is parsed only where a file is expected (044 tasks.md T008; 024 FR-012, T-U5). */
class RestrictedMultipartResolverTest {

  private static final String DOCUMENTS = "/api/mandates/" + "a".repeat(22) + "/documents";

  /**
   * Whether a multipart request is parsed.
   *
   * @param method the method
   * @param path the path
   * @return true if so
   */
  private static boolean parsed(String method, String path) {
    MockHttpServletRequest request = new MockHttpServletRequest(method, path);
    request.setContentType("multipart/form-data; boundary=x");
    return new RestrictedMultipartResolver().isMultipart(request);
  }

  /** Import and storing a signed document only. */
  @Test
  @DisplayName("Multipart nur bei der Übernahme und beim Ablegen eines Dokuments")
  void onlyUploads() {
    assertThat(parsed("POST", "/api/legacy-import")).isTrue();
    assertThat(parsed("POST", "/api/legacy-import/preview")).isTrue();
    assertThat(parsed("POST", DOCUMENTS)).isTrue();
    assertThat(parsed("PUT", DOCUMENTS)).isFalse();
    assertThat(parsed("POST", DOCUMENTS + "/x")).isFalse();
    assertThat(parsed("POST", "/api/mandates")).isFalse();
    MockHttpServletRequest json = new MockHttpServletRequest("POST", DOCUMENTS);
    json.setContentType("application/json");
    assertThat(new RestrictedMultipartResolver().isMultipart(json)).isFalse();
  }
}

package de.vera.next.mandate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/** Requests that store a signed document (044 contracts/api.md), shared by the tests. */
public final class SignedDocumentRequests {

  /** Utility class. */
  private SignedDocumentRequests() {}

  /**
   * A complete request; the file is declared as PDF whatever it contains.
   *
   * @param path the path of the documents
   * @param details the JSON of the details
   * @param file the bytes
   * @return the request
   */
  public static MockMultipartHttpServletRequestBuilder store(
      String path, String details, byte[] file) {
    return multipart(path).file(file(file)).file(details(details));
  }

  /**
   * A request without the file.
   *
   * @param path the path of the documents
   * @param details the JSON of the details
   * @return the request
   */
  static MockMultipartHttpServletRequestBuilder withoutFile(String path, String details) {
    return multipart(path).file(details(details));
  }

  /**
   * A request without the details.
   *
   * @param path the path of the documents
   * @param file the bytes
   * @return the request
   */
  static MockMultipartHttpServletRequestBuilder withoutDetails(String path, byte[] file) {
    return multipart(path).file(file(file));
  }

  /**
   * The part with the file.
   *
   * @param content the bytes
   * @return the part
   */
  private static MockMultipartFile file(byte[] content) {
    return new MockMultipartFile(
        "file", "geheimer-name.pdf", MediaType.APPLICATION_PDF_VALUE, content);
  }

  /**
   * The part with the details.
   *
   * @param json the JSON
   * @return the part
   */
  private static MockMultipartFile details(String json) {
    return new MockMultipartFile(
        "details", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(StandardCharsets.UTF_8));
  }
}

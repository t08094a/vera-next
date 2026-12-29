package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.SignedDocumentRequests;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Random;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Performance test of 044 SC-004 (044 tasks.md T026): a scan of 20 pages and almost 10 MB is ready
 * on the server within 3 seconds.
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}. The times are measured in the
 * application with a real MongoDB, without network and browser.
 */
class SignedDocumentPerformanceTest extends MandateIntegrationTest {

  /** Edge of the image of a page; its random pixels cannot be compressed. */
  private static final int EDGE = 400;

  /** Calls per measurement; the slowest one counts. */
  private static final int CALLS = 10;

  /** SC-004: a document of 10 MB is ready within 3 s. */
  @Test
  @DisplayName("Unterschriebenes Dokument mit 10 MB: Öffnen höchstens 3 s")
  void documentWithinLimit() throws Exception {
    byte[] scan = scan();
    assertThat(scan.length).isBetween(9_000_000, LetterReference.MAX_BYTES);
    TrustedPerson person = loggedIn();
    String path = storeDocument(person, scan);

    Duration open =
        slowest(() ->
            assertThat(get(person, path).getResponse().getContentAsByteArray()).isEqualTo(scan));

    System.out.printf(
        "044 SC-004: %d Byte, Öffnen %d ms, der langsamste von %d Aufrufen%n",
        scan.length, open.toMillis(), CALLS);
    assertThat(open).isLessThanOrEqualTo(Duration.ofSeconds(3));
  }

  /**
   * Stores a document at a new mandate.
   *
   * @param person the trusted person
   * @param scan the file
   * @return the path of the document
   * @throws Exception if a request fails
   */
  private String storeDocument(TrustedPerson person, byte[] scan) throws Exception {
    String path = "/api/mandates/" + createMandate(person) + "/documents";
    MvcResult stored =
        person
            .browser()
            .send(
                SignedDocumentRequests.store(
                    path, "{\"kind\":\"RECEIPT\",\"confirmed\":false}", scan));
    assertThat(stored.getResponse().getStatus()).isEqualTo(201);
    return path + "/" + JsonPath.<String>read(body(stored), "$.id");
  }

  /**
   * Measures an action.
   *
   * @param action the action
   * @return the longest duration
   * @throws Exception if the action fails
   */
  private static Duration slowest(Action action) throws Exception {
    Duration slowest = Duration.ZERO;
    for (int i = 0; i < CALLS; i++) {
      long start = System.nanoTime();
      action.run();
      Duration duration = Duration.ofNanos(System.nanoTime() - start);
      slowest = duration.compareTo(slowest) > 0 ? duration : slowest;
    }
    return slowest;
  }

  /**
   * A scan with one image per page.
   *
   * @return the bytes
   * @throws IOException if writing fails
   */
  private static byte[] scan() throws IOException {
    Random random = new Random(44);
    try (PDDocument document = new PDDocument()) {
      for (int i = 0; i < PdfLetterCheck.MAX_PAGES; i++) {
        BufferedImage image = new BufferedImage(EDGE, EDGE, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < EDGE; x++) {
          for (int y = 0; y < EDGE; y++) {
            image.setRGB(x, y, random.nextInt(1 << 24));
          }
        }
        PDPage page = new PDPage();
        document.addPage(page);
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
          content.drawImage(LosslessFactory.createFromImage(document, image), 0, 0);
        }
      }
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      document.save(out);
      return out.toByteArray();
    }
  }

  /** An action to measure. */
  @FunctionalInterface
  private interface Action {

    /**
     * Runs the action.
     *
     * @throws Exception if it fails
     */
    void run() throws Exception;
  }
}

package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Performance test of 030 SC-005 and of the check of a PDF (030 tasks.md T040): a scan of 20 pages
 * and almost 10 MB.
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}. The times are measured in the
 * application with a real MongoDB, without network and browser.
 */
class LetterPerformanceTest extends MandateIntegrationTest {

  /** Edge of the image of a page; its random pixels cannot be compressed. */
  private static final int EDGE = 400;

  /** Calls per measurement; the slowest one counts. */
  private static final int CALLS = 10;

  /** SC-005: opening takes at most 3 s, the check of 20 pages less than 2 s. */
  @Test
  @DisplayName("Schreiben mit 10 MB: Prüfung unter 2 s, Öffnen höchstens 3 s")
  void letterWithinLimits() throws Exception {
    byte[] scan = scan();
    assertThat(scan.length).isBetween(9_000_000, LetterReference.MAX_BYTES);
    TrustedPerson person = loggedIn();
    String path = storeLetter(person, scan);

    Duration check = slowest(() -> PdfLetterCheck.require(scan));
    Duration open =
        slowest(() -> {
          MvcResult result = get(person, path);
          assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(scan);
        });

    System.out.printf(
        "030 SC-005: %d Byte, Prüfung %d ms, Öffnen %d ms, jeweils der langsamste von %d Aufrufen%n",
        scan.length, check.toMillis(), open.toMillis(), CALLS);
    assertThat(check).isLessThan(Duration.ofSeconds(2));
    assertThat(open).isLessThanOrEqualTo(Duration.ofSeconds(3));
  }

  /**
   * Terminates a new mandate and stores the letter.
   *
   * @param person the trusted person
   * @param scan the file
   * @return the path of the letter
   * @throws Exception if a request fails
   */
  private String storeLetter(TrustedPerson person, byte[] scan) throws Exception {
    String mandate = "/api/mandates/" + createMandate(person);
    MvcResult terminated =
        postJson(
            person,
            mandate + "/termination",
            "{\"version\":0,\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-11-02\"}");
    assertThat(terminated.getResponse().getStatus()).isEqualTo(200);
    Integer version = JsonPath.read(body(terminated), "$.version");
    String path = mandate + "/terminations/1/letters/termination";
    MvcResult stored =
        person
            .browser()
            .send(
                put(path)
                    .param("version", version.toString())
                    .contentType(MediaType.APPLICATION_PDF)
                    .content(scan));
    assertThat(stored.getResponse().getStatus()).isEqualTo(200);
    return path;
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
    Random random = new Random(30);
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

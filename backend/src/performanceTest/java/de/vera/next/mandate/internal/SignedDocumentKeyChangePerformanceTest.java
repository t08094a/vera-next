package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationSupport;
import de.vera.next.mandate.MandateKeyMaintenance;
import de.vera.next.mandate.SignedDocumentRequests;
import de.vera.next.support.MongoTestSupport;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Performance test of the key maintenance of a full mandate (044 tasks.md T033; FR-004, FR-031). It
 * must stay far below the 60 seconds after which MongoDB ends a transaction.
 *
 * <p>Run with {@code ./gradlew -p backend performanceTest}.
 */
class SignedDocumentKeyChangePerformanceTest extends MandateIntegrationSupport {

  @Autowired private MandateKeyMaintenance maintenance;

  /**
   * Connects the context with the maintenance role.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void maintenanceDatabase(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerMaintenanceConnection(registry);
  }

  /** A mandate at the total limit gets its new key in one transaction (044 FR-004, FR-031). */
  @Test
  @DisplayName("Schlüsselwechsel eines Mandats mit 200 MB: höchstens 30 s")
  void keyChangeAtLimit() throws Exception {
    byte[] scan = SignedDocumentPerformanceTest.scan();
    TrustedPerson person = loggedIn();
    String documents = "/api/mandates/" + createMandate(person) + "/documents";
    String path = "";
    for (long total = scan.length; total <= SignedDocuments.MAX_TOTAL_BYTES; total += scan.length) {
      path = documents + "/" + store(person, documents, scan);
    }

    long start = System.nanoTime();
    MandateKeyMaintenance.Report report = maintenance.reencryptAll();
    Duration change = Duration.ofNanos(System.nanoTime() - start);

    System.out.printf("044 T033: Schlüsselwechsel an der Grenze %d ms%n", change.toMillis());
    assertThat(report.mandates()).isEqualTo(1);
    assertThat(change).isLessThanOrEqualTo(Duration.ofSeconds(30));
    assertThat(get(person, path).getResponse().getContentAsByteArray()).isEqualTo(scan);
  }

  /**
   * Stores a document.
   *
   * @param person the trusted person
   * @param path the path of the documents of the mandate
   * @param scan the file
   * @return the ID of the document
   * @throws Exception if the request fails
   */
  private static String store(TrustedPerson person, String path, byte[] scan) throws Exception {
    MvcResult stored =
        person.browser().send(SignedDocumentRequests.store(path, "{\"kind\":\"RECEIPT\"}", scan));
    assertThat(stored.getResponse().getStatus()).isEqualTo(201);
    return JsonPath.read(body(stored), "$.id");
  }
}

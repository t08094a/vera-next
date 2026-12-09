package de.vera.next.banking.internal.download;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.banking.internal.download.LocalServer.Answer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Limits of the download (007 T036, FR-013, T-B11, T-B12). */
class BoundedDownloadTest {

  private static final Duration TIMEOUT = Duration.ofSeconds(5);

  private final LocalServer server = new LocalServer();
  private final BoundedDownload download = new BoundedDownload(server.origin());

  /** Stops the local server. */
  @AfterEach
  void stop() {
    server.close();
  }

  /**
   * Asserts the reason of a refusal.
   *
   * @param call the call
   * @param reason the expected reason
   */
  private static void assertRefused(Runnable call, RejectionReason reason) {
    assertThatThrownBy(call::run)
        .isInstanceOfSatisfying(
            DownloadRejectedException.class, e -> assertThat(e.reason()).isEqualTo(reason));
  }

  /** Lädt mit User-Agent VERA, ohne Cookies und ohne Kennung der Instanz. */
  @Test
  @DisplayName("lädt mit User-Agent VERA, ohne Cookies und ohne Kennung der Instanz")
  void fetchesPlainly() {
    server.serve("/page", "hallo".getBytes(StandardCharsets.UTF_8));

    byte[] body = download.fetch(server.at("/page"), 100, TIMEOUT);

    assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo("hallo");
    Map<String, ?> headers = server.requests().getFirst();
    assertThat(server.requests().getFirst().get("User-agent")).containsExactly("VERA");
    assertThat(headers.keySet())
        .noneMatch(name -> name.equalsIgnoreCase("Cookie") || name.equalsIgnoreCase("Referer"));
  }

  /** Fremder Ursprung wird ohne Anfrage abgelehnt. */
  @Test
  @DisplayName("fremder Ursprung wird ohne Anfrage abgelehnt")
  void refusesForeignOrigin() {
    assertRefused(
        () -> download.fetch(URI.create("https://www.bundesbank.de/x"), 100, TIMEOUT),
        RejectionReason.PAGE_CHANGED);
    assertThat(server.requests()).isEmpty();
  }

  /** Weiterleitung wird nicht verfolgt. */
  @Test
  @DisplayName("Weiterleitung wird nicht verfolgt")
  void refusesRedirect() {
    server.serve("/page", new Answer(302, "", Map.of("Location", "https://evil.example/"), 0));

    assertRefused(
        () -> download.fetch(server.at("/page"), 100, TIMEOUT), RejectionReason.UNREACHABLE);
    assertThat(server.requests()).hasSize(1);
  }

  /** Über der Grenze wird abgebrochen. */
  @Test
  @DisplayName("über der Grenze wird abgebrochen")
  void refusesTooLarge() {
    server.serve("/big", new byte[1_000]);

    assertRefused(() -> download.fetch(server.at("/big"), 999, TIMEOUT), RejectionReason.TOO_LARGE);
    assertThat(download.fetch(server.at("/big"), 1_000, TIMEOUT)).hasSize(1_000);
  }

  /** Zeitüberschreitung und Fehlerstatus gelten als nicht erreichbar. */
  @Test
  @DisplayName("Zeitüberschreitung und Fehlerstatus gelten als nicht erreichbar")
  void refusesSlowAndFailing() {
    server.serve("/slow", new Answer(200, "x", Map.of(), 2_000));

    assertRefused(
        () -> download.fetch(server.at("/slow"), 100, Duration.ofMillis(300)),
        RejectionReason.UNREACHABLE);
    assertRefused(
        () -> download.fetch(server.at("/missing"), 100, TIMEOUT), RejectionReason.UNREACHABLE);
  }
}

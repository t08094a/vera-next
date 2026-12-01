package de.vera.next.identity;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import de.vera.next.identity.internal.PasswordCheckUnavailableException;
import de.vera.next.identity.internal.PwnedPasswordRangeCheck;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Check against the range interface of Have I Been Pwned, with a local stub instead of the network
 * (tasks.md T037, FR-006, research R4).
 */
class PwnedPasswordCheckerTest {

  /** SHA-1 of "password": 5BAA6 1E4C9B93F3F0682250B6CF8331B7EE68FD8. */
  private static final String PREFIX = "5BAA6";

  private static final String SUFFIX = "1E4C9B93F3F0682250B6CF8331B7EE68FD8";

  private static final Duration TIMEOUT = Duration.ofMillis(500);

  private final List<String> paths = new CopyOnWriteArrayList<>();

  private HttpServer server;

  /** Stops the stub. */
  @AfterEach
  void stop() {
    if (server != null) {
      server.stop(0);
    }
  }

  /** Only the first five hash characters leave the system. */
  @Test
  @DisplayName("nur 5 Zeichen des Hashs werden gesendet")
  void sendsOnlyPrefix() throws IOException {
    start(200, SUFFIX + ":42\r\n0000000000000000000000000000000000A:0\r\n", 0);

    boolean compromised = check().isCompromised("password");

    assertThat(compromised).isTrue();
    assertThat(paths).containsExactly("/range/" + PREFIX);
  }

  /** A base address with path, for example of a proxy, keeps its path (code review 2026-12-01). */
  @Test
  @DisplayName("Basisadresse mit Pfad behält den Pfad")
  void keepsBasePath() throws IOException {
    start(200, SUFFIX + ":42\r\n", 0);
    String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/hibp";

    new PwnedPasswordRangeCheck(URI.create(base), TIMEOUT).isCompromised("password");
    new PwnedPasswordRangeCheck(URI.create(base + "/"), TIMEOUT).isCompromised("password");

    assertThat(paths).containsExactly("/hibp/range/" + PREFIX, "/hibp/range/" + PREFIX);
  }

  /** A password not in the answer is not compromised; padding entries with count 0 are ignored. */
  @Test
  @DisplayName("nicht enthaltenes Passwort, Füllzeilen mit 0 ignoriert")
  void notListed() throws IOException {
    start(200, SUFFIX + ":0\r\nFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF:3\r\n", 0);

    assertThat(check().isCompromised("password")).isFalse();
  }

  /** Redirects are not followed and count as failure. */
  @Test
  @DisplayName("keine Weiterleitung, Vergabe abgewiesen")
  void doesNotFollowRedirects() throws IOException {
    start(302, "", 0);

    assertThatThrownBy(() -> check().isCompromised("password"))
        .isInstanceOf(PasswordCheckUnavailableException.class);
  }

  /** An error answer means the check is not possible. */
  @Test
  @DisplayName("Fehlerantwort → Vergabe abgewiesen")
  void rejectsOnErrorStatus() throws IOException {
    start(503, "", 0);

    assertThatThrownBy(() -> check().isCompromised("password"))
        .isInstanceOf(PasswordCheckUnavailableException.class);
  }

  /** A timeout means the check is not possible. */
  @Test
  @DisplayName("Zeitüberschreitung → Vergabe abgewiesen")
  void rejectsOnTimeout() throws IOException {
    start(200, SUFFIX + ":1\r\n", 2_000);

    assertThatThrownBy(() -> check().isCompromised("password"))
        .isInstanceOf(PasswordCheckUnavailableException.class);
  }

  /** A network error means the check is not possible. */
  @Test
  @DisplayName("Netzfehler → Vergabe abgewiesen")
  void rejectsOnNetworkError() throws IOException {
    int closedPort;
    try (ServerSocket socket = new ServerSocket(0)) {
      closedPort = socket.getLocalPort();
    }
    PwnedPasswordRangeCheck check =
        new PwnedPasswordRangeCheck(URI.create("http://127.0.0.1:" + closedPort), TIMEOUT);

    assertThatThrownBy(() -> check.isCompromised("password"))
        .isInstanceOf(PasswordCheckUnavailableException.class);
  }

  /**
   * Starts the stub with a fixed answer.
   *
   * @param status HTTP status
   * @param body answer body
   * @param delayMillis delay before answering
   * @throws IOException if the server cannot start
   */
  private void start(int status, String body, long delayMillis) throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        exchange -> {
          paths.add(exchange.getRequestURI().getPath());
          try {
            Thread.sleep(delayMillis);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
          byte[] bytes = body.getBytes(UTF_8);
          if (status == 302) {
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:1/elsewhere");
          }
          exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
          if (bytes.length > 0) {
            exchange.getResponseBody().write(bytes);
          }
          exchange.close();
        });
    server.start();
  }

  /**
   * Creates the check against the stub.
   *
   * @return the check
   */
  private PwnedPasswordRangeCheck check() {
    return new PwnedPasswordRangeCheck(
        URI.create("http://127.0.0.1:" + server.getAddress().getPort()), TIMEOUT);
  }
}

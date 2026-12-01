package de.vera.next.identity.internal;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Range query at Have I Been Pwned (FR-006, research R4).
 *
 * <p>Only the first five characters of the SHA-1 hash leave the system (k-anonymity); SHA-1 is
 * prescribed by the service and serves only for the lookup. The client follows no redirects and
 * fails safely: a network error, a timeout or an unexpected answer means "not possible", so the
 * password is rejected. Spring Security's own checker reports such failures as "not compromised",
 * which is why this adapter exists.
 */
public final class PwnedPasswordRangeCheck implements CompromisedPasswordCheck {

  /** Length of the hash prefix sent to the service. */
  private static final int PREFIX_LENGTH = 5;

  /** Status of a successful answer. */
  private static final int OK = 200;

  private final URI baseUrl;
  private final Duration timeout;
  private final HttpClient client;

  /**
   * Creates the check.
   *
   * @param baseUrl base address, {@code https://api.pwnedpasswords.com} in production
   * @param timeout limit for connecting and answering
   */
  public PwnedPasswordRangeCheck(URI baseUrl, Duration timeout) {
    // With a trailing slash a relative "range/..." keeps a path of the base address.
    String base = baseUrl.toString();
    this.baseUrl = base.endsWith("/") ? baseUrl : URI.create(base + "/");
    this.timeout = timeout;
    this.client =
        HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(timeout)
            .build();
  }

  /**
   * Queries the range of the password's hash prefix.
   *
   * @param password the password exactly as entered
   * @return true if listed with a count above zero
   */
  @Override
  public boolean isCompromised(String password) {
    String hash = sha1(password);
    String prefix = hash.substring(0, PREFIX_LENGTH);
    String suffix = hash.substring(PREFIX_LENGTH);
    HttpRequest request =
        HttpRequest.newBuilder(baseUrl.resolve("range/" + prefix))
            .timeout(timeout)
            .header("Add-Padding", "true")
            .header("User-Agent", "vera-next-password-check")
            .GET()
            .build();
    HttpResponse<String> response;
    try {
      response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new PasswordCheckUnavailableException(
          "Password check failed: " + e.getClass().getSimpleName(), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new PasswordCheckUnavailableException("Password check interrupted", e);
    }
    if (response.statusCode() != OK) {
      throw new PasswordCheckUnavailableException(
          "Password check answered " + response.statusCode(), null);
    }
    return response
        .body()
        .lines()
        .map(line -> line.split(":", 2))
        .anyMatch(parts ->
            parts.length == 2 && parts[0].strip().equalsIgnoreCase(suffix) && count(parts[1]) > 0);
  }

  /**
   * Reads the count of a line; padding lines have 0.
   *
   * @param text the count as text
   * @return the count, 0 if unreadable
   */
  private static long count(String text) {
    try {
      return Long.parseLong(text.strip());
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  /**
   * Computes the upper case hexadecimal SHA-1 of the UTF-8 bytes.
   *
   * @param password the password
   * @return the hash
   */
  private static String sha1(String password) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-1");
      return HexFormat.of()
          .formatHex(digest.digest(password.getBytes(StandardCharsets.UTF_8)))
          .toUpperCase(Locale.ROOT);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-1 is required by the Java platform", e);
    }
  }
}

package de.vera.next.banking.internal.web;

import de.vera.next.banking.Bank;
import de.vera.next.banking.internal.ActiveBankDirectory;
import de.vera.next.banking.internal.DirectoryVersion;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPOutputStream;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/**
 * The whole bank sort code directory in use, so the form finds the bank of an IBAN in the browser
 * and the IBAN never leaves it for a lookup (007 FR-006, FR-012). Only for trusted persons; the
 * filter chain of {@code identity} demands the role for all of {@code /api/**}.
 *
 * <p>The answer is rendered once per version and sent compressed when the browser accepts it; the
 * ETag is the SHA-256 of the version, so a browser loads it again only after a change.
 */
@RestController
@ConditionalOnWebApplication
class BankDirectoryController {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String GZIP = "gzip";

  /** Expected compression ratio, for the initial buffer size. */
  private static final int EXPECTED_RATIO = 4;

  private final ActiveBankDirectory directory;
  private final AtomicReference<@Nullable Rendered> rendered = new AtomicReference<>();

  /**
   * Creates the controller.
   *
   * @param directory the version in use
   */
  BankDirectoryController(ActiveBankDirectory directory) {
    this.directory = directory;
  }

  /**
   * Returns the directory in use.
   *
   * @param ifNoneMatch the ETag the browser has, if any
   * @param acceptEncoding the encodings the browser accepts, if any
   * @return 200 with the directory or 304 if unchanged; always revalidated
   */
  @GetMapping("/api/bank-directory")
  ResponseEntity<byte[]> directory(
      @RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false)
          @Nullable String ifNoneMatch,
      @RequestHeader(name = HttpHeaders.ACCEPT_ENCODING, required = false)
          @Nullable String acceptEncoding) {
    Rendered current = render(directory.current());
    CacheControl revalidate = CacheControl.noCache().cachePrivate();
    if (current.etag().equals(ifNoneMatch)) {
      return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
          .eTag(current.etag())
          .cacheControl(revalidate)
          .varyBy(HttpHeaders.ACCEPT_ENCODING)
          .build();
    }
    ResponseEntity.BodyBuilder answer =
        ResponseEntity.ok()
            .eTag(current.etag())
            .cacheControl(revalidate)
            .varyBy(HttpHeaders.ACCEPT_ENCODING)
            .contentType(MediaType.APPLICATION_JSON);
    if (acceptEncoding != null && acceptEncoding.contains(GZIP)) {
      return answer.header(HttpHeaders.CONTENT_ENCODING, GZIP).body(current.gzip());
    }
    return answer.body(current.json());
  }

  /**
   * Renders a version once and keeps it until the version in use changes.
   *
   * @param version the version in use
   * @return the rendered answer
   */
  private Rendered render(DirectoryVersion version) {
    Rendered known = rendered.get();
    if (known != null && known.checksum().equals(version.checksum())) {
      return known;
    }
    Map<String, Object> banks = new LinkedHashMap<>();
    for (Bank bank : version.banks().values()) {
      Map<String, @Nullable Object> entry = new LinkedHashMap<>();
      entry.put("name", bank.name());
      entry.put("place", bank.place());
      entry.put("bic", bank.bic());
      banks.put(bank.bankCode(), entry);
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("validFrom", version.validFrom().toString());
    body.put("validUntil", version.validUntil().toString());
    body.put("banks", banks);
    byte[] json = JSON.writeValueAsBytes(body);
    Rendered fresh = new Rendered(version.checksum(), json, gzip(json));
    rendered.set(fresh);
    return fresh;
  }

  /**
   * Compresses bytes with gzip.
   *
   * @param bytes the bytes
   * @return the compressed bytes
   */
  private static byte[] gzip(byte[] bytes) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length / EXPECTED_RATIO);
    try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
      zip.write(bytes);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return out.toByteArray();
  }

  /** A rendered version; the arrays are never changed after construction. */
  private static final class Rendered {

    private final String checksum;
    private final byte[] json;
    private final byte[] gzip;

    /**
     * Keeps a rendered version.
     *
     * @param checksum the SHA-256 of the version
     * @param json the answer
     * @param gzip the answer compressed
     */
    Rendered(String checksum, byte[] json, byte[] gzip) {
      this.checksum = checksum;
      this.json = json;
      this.gzip = gzip;
    }

    /**
     * Returns the SHA-256 of the version.
     *
     * @return the checksum
     */
    String checksum() {
      return checksum;
    }

    /**
     * Returns the answer.
     *
     * @return the JSON bytes
     */
    byte[] json() {
      return json;
    }

    /**
     * Returns the compressed answer.
     *
     * @return the gzip bytes
     */
    byte[] gzip() {
      return gzip;
    }

    /**
     * Returns the ETag.
     *
     * @return the checksum in quotes
     */
    String etag() {
      return "\"" + checksum + "\"";
    }
  }
}

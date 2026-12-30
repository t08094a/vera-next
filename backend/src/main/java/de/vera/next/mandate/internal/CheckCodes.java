package de.vera.next.mandate.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The check code of an insurance certificate (047 research R1, R3, R4): mandate number, version and
 * a signature over the main data of the version. The signature is an HMAC-SHA-256 shortened to 128
 * bits; nobody without the key of the operator can form one.
 *
 * <p>Security assumption: the keys come from the secret service of the operator and are never
 * logged. They are separate from the database, so whoever changes the database cannot make a forged
 * certificate pass.
 */
@Component
class CheckCodes {

  /** Minimum length of a key: 256 bits. */
  private static final int MIN_KEY_BYTES = 32;

  /** Bytes of the signature that are printed: 128 bits. */
  private static final int SIGNATURE_BYTES = 16;

  private static final String ALGORITHM = "HmacSHA256";

  /** Purpose and format of the signed text, so that no other signature can stand in for it. */
  private static final String PURPOSE = "VERA-CERTIFICATE-1";

  /** Path of the check page with the sign after which nothing is sent to the server (FR-002). */
  private static final String PAGE = "/pruefung#";

  /** The code; its characters are typed alike on German and English keyboards (FR-004). */
  private static final Pattern FORMAT =
      Pattern.compile("([1-9][0-9]{0,8})\\.([1-9][0-9]{0,4})\\.([0-9A-Fa-f]{32})");

  private static final int VERSION_GROUP = 2;

  private static final int SIGNATURE_GROUP = 3;

  private static final Pattern KEY_SEPARATOR = Pattern.compile(",");

  private final SecretKeySpec key;
  private final List<SecretKeySpec> accepted;
  private final String pageAddress;

  /**
   * Reads the keys.
   *
   * @param key the key that signs, Base64 ({@code VERA_CHECK_CODE_KEY})
   * @param previousKeys former keys that only check, comma-separated ({@code
   *     VERA_CHECK_CODE_PREVIOUS_KEYS})
   * @param origin address of this instance
   * @throws IllegalStateException if a key is missing, not Base64 or shorter than 256 bits; the
   *     message never contains it
   */
  CheckCodes(
      @Value("${vera.check-code.key:}") String key,
      @Value("${vera.check-code.previous-keys:}") String previousKeys,
      @Value("${vera.check-code.origin}") String origin) {
    this.key = key(key, "VERA_CHECK_CODE_KEY");
    List<SecretKeySpec> all = new ArrayList<>(List.of(this.key));
    for (String previous : KEY_SEPARATOR.split(previousKeys, -1)) {
      if (!previous.isBlank()) {
        all.add(key(previous, "VERA_CHECK_CODE_PREVIOUS_KEYS"));
      }
    }
    this.accepted = List.copyOf(all);
    this.pageAddress =
        (origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin) + PAGE;
  }

  /**
   * The text of the QR code: a link to the check page with the check code (FR-002).
   *
   * @param values the main data of the version
   * @return the link
   */
  String link(SignedValues values) {
    return pageAddress
        + values.mandateNumber()
        + "."
        + values.versionNumber()
        + "."
        + HexFormat.of().withUpperCase().formatHex(sign(key, values));
  }

  /**
   * Reads an entered code.
   *
   * @param text the code
   * @return its parts
   * @throws ValidationFailedException field {@code code} with {@code INVALID_FORMAT}
   */
  CheckCode parse(String text) {
    Matcher matcher = FORMAT.matcher(text);
    if (!matcher.matches()) {
      throw new ValidationFailedException(List.of(new FieldError("code", "INVALID_FORMAT")));
    }
    return new CheckCode(
        Integer.parseInt(matcher.group(1)),
        Integer.parseInt(matcher.group(VERSION_GROUP)),
        matcher.group(SIGNATURE_GROUP));
  }

  /**
   * Compares the signature of a code with the stored version, in constant time.
   *
   * @param code the entered code
   * @param values the main data of the version as stored
   * @return whether VERA formed the code for exactly these values
   */
  boolean matches(CheckCode code, SignedValues values) {
    byte[] signature = HexFormat.of().parseHex(code.signature());
    return accepted.stream()
        .anyMatch(candidate -> MessageDigest.isEqual(signature, sign(candidate, values)));
  }

  /**
   * Signs the main data. All parts are numbers and days, so the separator cannot occur in them.
   *
   * @param key the key
   * @param values the main data
   * @return the first 128 bits of the HMAC
   */
  private static byte[] sign(SecretKeySpec key, SignedValues values) {
    String text =
        String.join(
            "|",
            PURPOSE,
            Integer.toString(values.mandateNumber()),
            Integer.toString(values.versionNumber()),
            values.totalSum().setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
            Integer.toString(values.positionCount()),
            values.validFrom().toString(),
            // The database keeps milliseconds only.
            Long.toString(values.closedAt().toEpochMilli()));
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(key);
      return Arrays.copyOf(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)), SIGNATURE_BYTES);
    } catch (GeneralSecurityException missing) {
      throw new IllegalStateException("HMAC-SHA-256 not available", missing);
    }
  }

  /**
   * Decodes a key.
   *
   * @param encoded the key in Base64
   * @param variable the environment variable, for the message
   * @return the key
   */
  private static SecretKeySpec key(String encoded, String variable) {
    byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(encoded.strip());
    } catch (IllegalArgumentException malformed) {
      // Without the cause: its message could quote a character of the key.
      bytes = new byte[0];
    }
    if (bytes.length < MIN_KEY_BYTES) {
      throw new IllegalStateException(
          variable + " must hold at least 256 bits in Base64 (047 FR-020)");
    }
    return new SecretKeySpec(bytes, ALGORITHM);
  }

  /**
   * The signed main data of a version (FR-003).
   *
   * @param mandateNumber the mandate number
   * @param versionNumber the number of the version
   * @param totalSum the total of the version
   * @param positionCount the number of its positions
   * @param validFrom from when it applies
   * @param closedAt when it was closed
   */
  record SignedValues(
      int mandateNumber,
      int versionNumber,
      BigDecimal totalSum,
      int positionCount,
      LocalDate validFrom,
      Instant closedAt) {

    /**
     * The main data of a stored version.
     *
     * @param mandateNumber the mandate number
     * @param version the version
     * @param content its content
     * @return the values
     */
    static SignedValues of(int mandateNumber, MandateVersion version, MandateContent content) {
      return new SignedValues(
          mandateNumber,
          version.number(),
          version.totalSumNew(),
          content.positions().size(),
          version.validFrom(),
          version.closedAt());
    }
  }

  /**
   * An entered code.
   *
   * @param mandateNumber the claimed mandate number
   * @param versionNumber the claimed version
   * @param signature 32 hexadecimal digits
   */
  record CheckCode(int mandateNumber, int versionNumber, String signature) {

    /**
     * Describes the code without its signature.
     *
     * @return mandate and version number
     */
    @Override
    public String toString() {
      return "CheckCode[mandateNumber=" + mandateNumber + ", version=" + versionNumber + "]";
    }
  }
}

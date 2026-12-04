package de.vera.next.identity.internal.invitation;

import de.vera.next.identity.internal.IdentityProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Generates, normalizes and hashes invitation and setup codes (002 FR-002, FR-003, research R5).
 *
 * <p>A code has 12 characters from an alphabet of 31 without easily confused characters (about 59
 * bits) and is shown in three blocks of four. Only {@code HMAC-SHA-256(key, normalized code)} is
 * stored; the key ({@code VERA_INVITATION_KEY}) is kept apart from the database, so a copy of the
 * database alone does not allow guessing codes offline.
 *
 * <p>Security assumptions: the key has at least 256 bits (checked by {@link IdentityProperties});
 * input is limited to 32 characters before any processing (data-model.md: Validierungsregeln {@code
 * code}).
 */
@Component
public class InvitationCodes {

  /** Characters of a code: upper-case letters and digits 2–9 without I, L and O. */
  public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

  /** Characters of a code without separators. */
  public static final int LENGTH = 12;

  /** Characters per displayed block. */
  private static final int BLOCK = 4;

  /** Longest raw input accepted for normalization. */
  private static final int MAX_INPUT = 32;

  /** Separators that may appear between the blocks. */
  private static final Pattern SEPARATORS = Pattern.compile("[\\s-]");

  /** A normalized code. */
  private static final Pattern NORMALIZED = Pattern.compile("[" + ALPHABET + "]{" + LENGTH + "}");

  private static final String HMAC = "HmacSHA256";

  private final SecureRandom random = new SecureRandom();
  private final byte[] key;

  /**
   * Creates the component with the configured key.
   *
   * @param properties the settings of the login
   */
  @Autowired
  public InvitationCodes(IdentityProperties properties) {
    this(properties.invitationKeyBytes());
  }

  /**
   * Creates the component with the given key, for tests.
   *
   * @param key the HMAC key, at least 256 bits
   */
  public InvitationCodes(byte[] key) {
    this.key = key.clone();
  }

  /**
   * Generates a new random code.
   *
   * @return the code in blocks, for example {@code K7QM-4XHT-9WRP}
   */
  public String generate() {
    StringBuilder code = new StringBuilder(LENGTH + 2);
    for (int i = 0; i < LENGTH; i++) {
      if (i > 0 && i % BLOCK == 0) {
        code.append('-');
      }
      code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
    }
    return code.toString();
  }

  /**
   * Normalizes an entered code: upper case, without spaces and hyphens.
   *
   * @param raw the entered text
   * @return the 12 characters, or empty if the input cannot be a code
   */
  public Optional<String> normalize(String raw) {
    if (raw.length() > MAX_INPUT) {
      return Optional.empty();
    }
    String normalized = SEPARATORS.matcher(raw).replaceAll("").toUpperCase(Locale.ROOT);
    return NORMALIZED.matcher(normalized).matches() ? Optional.of(normalized) : Optional.empty();
  }

  /**
   * Hashes a normalized code with the key.
   *
   * @param normalized the code from {@link #normalize(String)} or {@link #generate()} without
   *     hyphens
   * @return 32 bytes
   * @throws IllegalStateException if HMAC-SHA-256 is not available
   */
  public byte[] hash(String normalized) {
    try {
      Mac mac = Mac.getInstance(HMAC);
      mac.init(new SecretKeySpec(key, HMAC));
      return mac.doFinal(normalized.getBytes(StandardCharsets.US_ASCII));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HMAC-SHA-256 not available", e);
    }
  }

  /**
   * Removes the separators of a generated code.
   *
   * @param code the code in blocks
   * @return the normalized code
   */
  public static String withoutSeparators(String code) {
    return SEPARATORS.matcher(code).replaceAll("");
  }
}

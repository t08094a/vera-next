package de.vera.next.office.internal;

import de.vera.next.shared.StateConflictException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Check codes of the old system (047 FR-013, research R9): PBKDF2 with HMAC-SHA-512, the fixed
 * secret as salt, the total in whole euros as password and the number of positions as rounds.
 *
 * <p>Security assumption: the secret comes from the secret service of the operator. The method is
 * weak and covers neither mandate number, name nor date; VERA only checks such codes and never
 * forms one (risk R-37).
 */
@Component
@ConditionalOnWebApplication
class LegacyCheckCodes {

  private static final String ALGORITHM = "PBKDF2WithHmacSHA512";

  /** Length of a code: 10 bytes. */
  private static final int CODE_BITS = 80;

  private final byte[] secret;

  /**
   * Reads the secret.
   *
   * @param secret the fixed secret of the old system ({@code VERA_LEGACY_CHECK_SECRET}); empty: old
   *     codes cannot be checked
   */
  LegacyCheckCodes(@Value("${vera.legacy-check.secret:}") String secret) {
    this.secret = secret.getBytes(StandardCharsets.UTF_8);
  }

  /**
   * Checks before anything is counted that the secret is there.
   *
   * @throws StateConflictException {@code LEGACY_CHECK_UNAVAILABLE} without secret
   */
  void requireAvailable() {
    if (secret.length == 0) {
      throw new StateConflictException("LEGACY_CHECK_UNAVAILABLE");
    }
  }

  /**
   * Compares a code in constant time.
   *
   * @param totalSum the total in whole euros
   * @param positionCount the number of positions, at least 1
   * @param code 20 hexadecimal digits
   * @return whether the old system formed the code for these values
   */
  boolean matches(int totalSum, int positionCount, String code) {
    requireAvailable();
    PBEKeySpec spec =
        new PBEKeySpec(Integer.toString(totalSum).toCharArray(), secret, positionCount, CODE_BITS);
    try {
      byte[] expected = SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
      return MessageDigest.isEqual(expected, HexFormat.of().parseHex(code));
    } catch (GeneralSecurityException missing) {
      throw new IllegalStateException("PBKDF2 with HMAC-SHA-512 not available", missing);
    }
  }
}

package de.vera.next.localdev;

import com.google.crypto.tink.InsecureSecretKeyAccess;
import com.google.crypto.tink.KeysetHandle;
import com.google.crypto.tink.TinkJsonProtoKeysetFormat;
import com.google.crypto.tink.aead.PredefinedAeadParameters;
import com.google.crypto.tink.config.TinkConfig2026;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the local {@code .env} file with fresh random secrets for development (research R17).
 *
 * <p>The file holds the database passwords for Docker Compose, a Tink keyset for the
 * application-side encryption, the key for invitation codes (feature 002, research R5), the key for
 * the check codes of the certificates (feature 047, research R1) and the start password of the
 * local test accounts. It must never be committed ({@code .gitignore}) and is only meant for
 * invented test data (FR-030).
 *
 * <p>Security assumptions: the developer machine is trusted; the file is created with owner-only
 * permissions where the file system supports POSIX permissions. An existing file is kept unless
 * {@code --overwrite} is given, because replacing the keyset makes existing local data unreadable;
 * variables added by later features are appended to it.
 */
public final class LocalSecretsGenerator {

  /** Random bytes per generated password; 24 bytes give 192 bits, above the 128 of FR-057. */
  private static final int PASSWORD_BYTES = 24;

  /** Random bytes of the keys for invitation codes and check codes: 256 bits (research R5). */
  private static final int HMAC_KEY_BYTES = 32;

  /** Origin of the local application; passkeys are bound to it. */
  private static final String LOCAL_ORIGIN = "http://localhost:8080";

  private static final SecureRandom RANDOM = new SecureRandom();

  /** Not instantiable; use {@link #main(String[])}. */
  private LocalSecretsGenerator() {}

  /**
   * Generates the secrets and writes them to the given file.
   *
   * @param args first the target path, then {@code --overwrite} or {@code --keep}
   * @throws IOException if the file cannot be written
   * @throws GeneralSecurityException if the keyset cannot be generated
   */
  public static void main(String[] args) throws IOException, GeneralSecurityException {
    if (args.length != 2) {
      throw new IllegalArgumentException("Usage: LocalSecretsGenerator <file> --overwrite|--keep");
    }
    Path target = Path.of(args[0]);
    boolean overwrite = "--overwrite".equals(args[1]);
    if (Files.exists(target) && !overwrite) {
      int appended = appendMissing(target, generate());
      System.out.println(
          target
              + " exists and is kept"
              + (appended > 0 ? ", " + appended + " new variable(s) appended" : "")
              + ". Use -Poverwrite to replace it (local data is lost).");
      return;
    }
    write(target, generate());
    System.out.println("Wrote " + target);
  }

  /**
   * Creates all values of the file in a fixed order.
   *
   * @return variable names mapped to their values
   * @throws GeneralSecurityException if the keyset cannot be generated
   */
  static Map<String, String> generate() throws GeneralSecurityException {
    Map<String, String> values = new LinkedHashMap<>();
    values.put("MONGO_ROOT_PASSWORD", randomPassword());
    values.put("MONGO_APP_PASSWORD", randomPassword());
    values.put("MONGO_MAINTENANCE_PASSWORD", randomPassword());
    values.put("MONGO_RETENTION_PASSWORD", randomPassword());
    values.put("VERA_ENCRYPTION_KEYSET", newKeyset());
    values.put("VERA_INVITATION_KEY", randomKey(HMAC_KEY_BYTES));
    values.put("VERA_CHECK_CODE_KEY", randomKey(HMAC_KEY_BYTES));
    values.put("VERA_SEED_START_PASSWORD", randomPassword());
    values.put("VERA_PUBLIC_ORIGIN", LOCAL_ORIGIN);
    return values;
  }

  /**
   * Appends the variables the file does not contain yet, keeping all existing values.
   *
   * @param target the existing file
   * @param values freshly generated values
   * @return the number of appended variables
   * @throws IOException if the file cannot be read or written
   */
  static int appendMissing(Path target, Map<String, String> values) throws IOException {
    List<String> lines = Files.readAllLines(target, StandardCharsets.UTF_8);
    StringBuilder addition = new StringBuilder();
    int appended = 0;
    for (Map.Entry<String, String> entry : values.entrySet()) {
      String prefix = entry.getKey() + "=";
      if (lines.stream().noneMatch(line -> line.startsWith(prefix))) {
        addition.append(prefix).append(entry.getValue()).append('\n');
        appended++;
      }
    }
    if (appended > 0) {
      String existing = Files.readString(target, StandardCharsets.UTF_8);
      if (!existing.isEmpty() && !existing.endsWith("\n")) {
        // A hand-edited file without final line break: the first new line must not join its last.
        addition.insert(0, '\n');
      }
      Files.writeString(
          target, addition.toString(), StandardCharsets.UTF_8, StandardOpenOption.APPEND);
    }
    return appended;
  }

  /**
   * Returns a random key in standard Base64.
   *
   * @param bytes the number of random bytes
   * @return the key
   */
  private static String randomKey(int bytes) {
    byte[] key = new byte[bytes];
    RANDOM.nextBytes(key);
    return Base64.getEncoder().encodeToString(key);
  }

  /**
   * Returns a URL-safe random password without padding.
   *
   * @return the password
   */
  private static String randomPassword() {
    byte[] bytes = new byte[PASSWORD_BYTES];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /**
   * Generates a new AES-256-GCM keyset in Tink's JSON format on a single line (research R7).
   *
   * @return the keyset as JSON
   * @throws GeneralSecurityException if Tink cannot create the keyset
   */
  private static String newKeyset() throws GeneralSecurityException {
    KeysetHandle handle =
        KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM, TinkConfig2026.get());
    String json =
        TinkJsonProtoKeysetFormat.serializeKeyset(
            handle, TinkConfig2026.get(), InsecureSecretKeyAccess.get());
    return json.replace("\n", "").replace("\r", "");
  }

  /**
   * Writes the values as {@code KEY=VALUE} lines with owner-only permissions.
   *
   * @param target the file to write
   * @param values the values in output order
   * @throws IOException if the file cannot be written
   */
  private static void write(Path target, Map<String, String> values) throws IOException {
    StringBuilder content =
        new StringBuilder("# Local development secrets. Never commit. Generated by Gradle.\n");
    values.forEach((key, value) -> content.append(key).append('=').append(value).append('\n'));
    Files.deleteIfExists(target);
    Files.createFile(target);
    if (Files.getFileStore(target).supportsFileAttributeView("posix")) {
      Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rw-------"));
    }
    Files.writeString(
        target, content.toString(), StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);
  }
}

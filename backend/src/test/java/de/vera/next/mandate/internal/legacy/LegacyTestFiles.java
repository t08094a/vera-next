package de.vera.next.mandate.internal.legacy;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** The artificial files of the old system in {@code src/test/resources/legacy} (024 R10). */
public final class LegacyTestFiles {

  /** Test key of the artificial files; never the key of the old system. */
  public static final String TEST_KEY = "Testschluessel01";

  /** Utility class. */
  private LegacyTestFiles() {}

  /**
   * Reads an artificial file.
   *
   * @param name the file name, for example {@code gueltig-1.vera}
   * @return the bytes
   */
  public static byte[] read(String name) {
    try (InputStream in =
        Objects.requireNonNull(
            LegacyTestFiles.class.getResourceAsStream("/legacy/" + name), name)) {
      return in.readAllBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * The decryptor with the test key.
   *
   * @return the decryptor
   */
  static LegacyFileDecryptor decryptor() {
    return new LegacyFileDecryptor(TEST_KEY.getBytes(StandardCharsets.UTF_8));
  }
}

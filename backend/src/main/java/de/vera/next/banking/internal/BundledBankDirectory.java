package de.vera.next.banking.internal;

import de.vera.next.banking.internal.BankDirectoryParser.ParsedDirectory;
import de.vera.next.banking.internal.DirectoryVersion.Origin;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Properties;

/**
 * The version of the bank sort code directory shipped with VERA (007 FR-016, research R4): the text
 * file of the Bundesbank unchanged ({@code .txt}) and its validity ({@code .properties} with {@code
 * validFrom} and {@code validUntil}). It is used before the first download and when downloading is
 * switched off. A missing or broken shipped version stops the start (fail securely).
 */
final class BundledBankDirectory {

  /** Utility class. */
  private BundledBankDirectory() {}

  /**
   * Reads the shipped version.
   *
   * @param location classpath location without extension, for example {@code banking/blz}
   * @return the version
   * @throws IllegalStateException if it is missing or breaks a rule
   */
  static DirectoryVersion load(String location) {
    Properties validity = new Properties();
    byte[] content;
    try (InputStream properties = resource(location + ".properties");
        InputStream text = resource(location + ".txt")) {
      validity.load(properties);
      content = text.readAllBytes();
    } catch (IOException e) {
      throw new IllegalStateException("Shipped bank directory unreadable", e);
    }
    LocalDate validFrom;
    LocalDate validUntil;
    try {
      validFrom = LocalDate.parse(validity.getProperty("validFrom", ""));
      validUntil = LocalDate.parse(validity.getProperty("validUntil", ""));
    } catch (DateTimeParseException e) {
      throw new IllegalStateException("Shipped bank directory without validity", e);
    }
    if (validUntil.isBefore(validFrom)) {
      throw new IllegalStateException("Shipped bank directory with inverted validity");
    }
    ParsedDirectory parsed;
    try {
      parsed = BankDirectoryParser.parse(content);
    } catch (InvalidDirectoryException e) {
      throw new IllegalStateException("Shipped bank directory is invalid: " + e.getMessage(), e);
    }
    return new DirectoryVersion(
        validFrom, validUntil, parsed.checksum(), Origin.BUNDLED, parsed.banks());
  }

  /**
   * Opens a classpath resource.
   *
   * @param name the resource name without leading slash
   * @return the stream
   * @throws IllegalStateException if it does not exist
   */
  private static InputStream resource(String name) {
    InputStream stream = BundledBankDirectory.class.getResourceAsStream("/" + name);
    if (stream == null) {
      throw new IllegalStateException("Shipped bank directory missing: " + name);
    }
    return stream;
  }
}

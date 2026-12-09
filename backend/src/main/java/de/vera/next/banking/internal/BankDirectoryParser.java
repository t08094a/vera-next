package de.vera.next.banking.internal;

import de.vera.next.banking.Bank;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Reads the bank sort code file of the Deutsche Bundesbank in its text format (007 research R4,
 * data-model: Bankeintrag).
 *
 * <p>The file is untrusted input (Constitution II): every record must have the fixed length, and
 * only records with feature 1 (bankleitzahlführender Zahlungsdienstleister) are kept. Bank code,
 * name, place and BIC are checked against allowlists; one violation rejects the whole file, so a
 * broken file is never partly used. Error messages name the line number, never a value.
 *
 * <p>Record layout (Merkblatt Bankleitzahlendatei, positions from 1): bank code 1–8, feature 9,
 * name 10–67, postal code 68–72, place 73–107, short name 108–134, PAN 135–139, BIC 140–150, check
 * digit method 151–152, record number 153–158, change mark 159, deletion mark 160, successor
 * 161–168; the extended file adds the IBAN rule 169–174.
 */
public final class BankDirectoryParser {

  /** Length of a record of the standard file. */
  private static final int RECORD_LENGTH = 168;

  /** Length of a record of the extended file with IBAN rule. */
  private static final int EXTENDED_RECORD_LENGTH = 174;

  /** End of the bank code (positions 1–8), exclusive, counted from 0. */
  private static final int BANK_CODE_END = 8;

  /** Index of the feature (position 9). */
  private static final int FEATURE = 8;

  /** Start of the place (position 73), counted from 0. */
  private static final int PLACE_START = 72;

  /** End of the place (position 107), exclusive. */
  private static final int PLACE_END = 107;

  /** Start of the short name (position 108), counted from 0. */
  private static final int NAME_START = 107;

  /** End of the short name (position 134), exclusive. */
  private static final int NAME_END = 134;

  /** Start of the BIC (position 140), counted from 0. */
  private static final int BIC_START = 139;

  /** End of the BIC (position 150), exclusive. */
  private static final int BIC_END = 150;

  /** Bank code: 8 digits. */
  private static final Pattern BANK_CODE = Pattern.compile("[0-9]{8}");

  /** BIC (ISO 9362): bank, country, location, optional branch. */
  private static final Pattern BIC = Pattern.compile("[A-Z]{6}[A-Z0-9]{2}([A-Z0-9]{3})?");

  /**
   * Allowed characters of names and places: Latin letters, digits, space and the punctuation that
   * occurs in bank names. Excludes control characters and markup or formula characters such as
   * {@code <}, {@code >}, {@code ;}, {@code =}, {@code "} and backslash.
   */
  private static final Pattern TEXT = Pattern.compile("[\\p{IsLatin}0-9 .,:!?\\-/&()'+*#%_@°§]+");

  /** Longest short name. */
  private static final int NAME_LENGTH = 27;

  /** Longest place. */
  private static final int PLACE_LENGTH = 35;

  /** Feature of the record that carries the bank code. */
  private static final char MAIN_RECORD = '1';

  /** Feature of a branch record. */
  private static final char BRANCH_RECORD = '2';

  /** Utility class. */
  private BankDirectoryParser() {}

  /**
   * Parses a complete file.
   *
   * @param content the bytes of the file, ISO-8859-1
   * @return the banks by bank code and the SHA-256 of the bytes
   * @throws InvalidDirectoryException if any record breaks a rule
   */
  public static ParsedDirectory parse(byte[] content) {
    Map<String, Bank> banks = new TreeMap<>();
    try (BufferedReader reader =
        new BufferedReader(
            new InputStreamReader(
                new ByteArrayInputStream(content), StandardCharsets.ISO_8859_1))) {
      String line;
      int number = 0;
      while ((line = reader.readLine()) != null) {
        number++;
        Bank bank = record(line, number);
        if (bank != null && banks.put(bank.bankCode(), bank) != null) {
          throw new InvalidDirectoryException("bank code listed twice in line " + number);
        }
      }
    } catch (IOException e) {
      throw new InvalidDirectoryException("file unreadable", e);
    }
    if (banks.isEmpty()) {
      throw new InvalidDirectoryException("no bank listed");
    }
    return new ParsedDirectory(banks, sha256(content));
  }

  /**
   * Checks one record.
   *
   * @param line the record without line break
   * @param number the line number, for messages
   * @return the bank of a main record, or null for a branch record
   * @throws InvalidDirectoryException if the record breaks a rule
   */
  private static @Nullable Bank record(String line, int number) {
    if (line.length() != RECORD_LENGTH && line.length() != EXTENDED_RECORD_LENGTH) {
      throw new InvalidDirectoryException("wrong record length in line " + number);
    }
    String bankCode = line.substring(0, BANK_CODE_END);
    if (!BANK_CODE.matcher(bankCode).matches()) {
      throw new InvalidDirectoryException("invalid bank code in line " + number);
    }
    char feature = line.charAt(FEATURE);
    if (feature == BRANCH_RECORD) {
      return null;
    }
    if (feature != MAIN_RECORD) {
      throw new InvalidDirectoryException("invalid feature in line " + number);
    }
    String bic = line.substring(BIC_START, BIC_END).strip();
    try {
      return bank(
          bankCode,
          line.substring(NAME_START, NAME_END).strip(),
          line.substring(PLACE_START, PLACE_END).strip(),
          bic.isEmpty() ? null : bic);
    } catch (InvalidDirectoryException e) {
      throw new InvalidDirectoryException(e.getMessage() + " in line " + number, e);
    }
  }

  /**
   * Checks the fields of a bank against the allowlists; also used for versions read back from the
   * database (research R4).
   *
   * @param bankCode the bank code
   * @param name the short name
   * @param place the place
   * @param bic the BIC or null
   * @return the bank
   * @throws InvalidDirectoryException if a field breaks a rule
   */
  static Bank bank(String bankCode, String name, String place, @Nullable String bic) {
    if (!BANK_CODE.matcher(bankCode).matches()) {
      throw new InvalidDirectoryException("invalid bank code");
    }
    if (name.isEmpty() || name.length() > NAME_LENGTH || !TEXT.matcher(name).matches()) {
      throw new InvalidDirectoryException("invalid name");
    }
    if (place.isEmpty() || place.length() > PLACE_LENGTH || !TEXT.matcher(place).matches()) {
      throw new InvalidDirectoryException("invalid place");
    }
    if (bic != null && !BIC.matcher(bic).matches()) {
      throw new InvalidDirectoryException("invalid BIC");
    }
    return new Bank(bankCode, name, place, bic);
  }

  /**
   * Computes the SHA-256 of the file.
   *
   * @param content the bytes
   * @return 64 lower-case hexadecimal digits
   */
  static String sha256(byte[] content) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 not available", e);
    }
  }

  /**
   * A parsed file.
   *
   * @param banks the banks by bank code, sorted
   * @param checksum SHA-256 of the bytes of the file
   */
  public record ParsedDirectory(Map<String, Bank> banks, String checksum) {

    /**
     * Creates the result with an unmodifiable copy of the banks.
     *
     * @param banks the banks
     * @param checksum the checksum
     */
    public ParsedDirectory {
      banks = java.util.Collections.unmodifiableMap(new TreeMap<>(banks));
    }
  }
}

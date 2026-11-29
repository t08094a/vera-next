package de.vera.next.identity.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Recovery codes: 10 codes of 128 random bits in Base32, stored as SHA-256 with a random salt
 * (FR-007, research R5, ASVS 6.5.2).
 *
 * <p>128 bits make guessing impossible, so a fast hash with salt is sufficient. Comparison is in
 * constant time; a used code is removed atomically by the caller, so it works only once.
 */
@Component
public class RecoveryCodes {

  /** Number of codes per set. */
  public static final int COUNT = 10;

  /** Random bytes per code: 16 bytes are 128 bits. */
  private static final int CODE_BYTES = 16;

  /** Salt bytes. */
  private static final int SALT_BYTES = 16;

  /** RFC 4648 Base32 alphabet. */
  private static final char[] ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();

  /** Bits per Base32 character. */
  private static final int BITS_PER_CHARACTER = 5;

  /** Mask of five bits. */
  private static final int FIVE_BITS = 0x1F;

  /** Bits per byte. */
  private static final int BITS_PER_BYTE = 8;

  /** Mask of one byte. */
  private static final int BYTE_MASK = 0xFF;

  /** A code as sent by the client: 26 Base32 characters. */
  private static final Pattern FORMAT = Pattern.compile("[A-Z2-7]{26}");

  private final SecureRandom random = new SecureRandom();

  /**
   * Creates a new set of codes.
   *
   * @return the codes in clear text and their storage form
   */
  public Issued issue() {
    byte[] salt = new byte[SALT_BYTES];
    random.nextBytes(salt);
    List<String> codes = new ArrayList<>();
    List<byte[]> hashes = new ArrayList<>();
    for (int i = 0; i < COUNT; i++) {
      byte[] bytes = new byte[CODE_BYTES];
      random.nextBytes(bytes);
      String code = base32(bytes);
      codes.add(code);
      hashes.add(hash(salt, code));
    }
    return new Issued(List.copyOf(codes), new Stored(salt, hashes));
  }

  /**
   * Finds the stored hash matching an entered code.
   *
   * @param stored the stored codes
   * @param code the entered code
   * @return the matching hash, or null if the code is not valid
   */
  public byte @Nullable [] match(Stored stored, String code) {
    String normalized = code.toUpperCase(Locale.ROOT);
    if (!FORMAT.matcher(normalized).matches()) {
      return null;
    }
    byte[] candidate = hash(stored.salt(), normalized);
    byte[] found = null;
    for (byte[] hash : stored.hashes()) {
      if (MessageDigest.isEqual(hash, candidate)) {
        found = hash;
      }
    }
    return found;
  }

  /**
   * Hashes a code with the salt.
   *
   * @param salt the salt
   * @param code the code
   * @return SHA-256 of salt and code
   */
  private static byte[] hash(byte[] salt, String code) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      digest.update(salt);
      return digest.digest(code.getBytes(StandardCharsets.US_ASCII));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by the Java platform", e);
    }
  }

  /**
   * Encodes bytes as Base32 without padding.
   *
   * @param bytes the bytes
   * @return the text
   */
  private static String base32(byte[] bytes) {
    StringBuilder text = new StringBuilder();
    int buffer = 0;
    int bits = 0;
    for (byte value : bytes) {
      buffer = (buffer << BITS_PER_BYTE) | (value & BYTE_MASK);
      bits += BITS_PER_BYTE;
      while (bits >= BITS_PER_CHARACTER) {
        text.append(ALPHABET[(buffer >> (bits - BITS_PER_CHARACTER)) & FIVE_BITS]);
        bits -= BITS_PER_CHARACTER;
      }
    }
    if (bits > 0) {
      text.append(ALPHABET[(buffer << (BITS_PER_CHARACTER - bits)) & FIVE_BITS]);
    }
    return text.toString();
  }

  /**
   * A new set of codes.
   *
   * @param codes the codes in clear text, shown exactly once
   * @param stored the storage form
   */
  public record Issued(List<String> codes, Stored stored) {

    /**
     * Returns a text without the codes.
     *
     * @return a description for logs
     */
    @Override
    public String toString() {
      return "Issued[codes=" + codes.size() + "]";
    }
  }

  /**
   * Storage form of the codes (data-model.md: accounts.recoveryCodes).
   *
   * @param salt the salt
   * @param hashes the hashes of the unused codes
   */
  @SuppressWarnings(
      "ArrayRecordComponent") // internal storage form, never exposed outside the module
  public record Stored(byte[] salt, List<byte[]> hashes) {}
}

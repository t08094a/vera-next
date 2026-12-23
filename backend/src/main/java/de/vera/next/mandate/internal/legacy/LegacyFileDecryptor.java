package de.vera.next.mandate.internal.legacy;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/**
 * Decrypts a file of the old system VERA (024 FR-004, research R1) in memory.
 *
 * <p>The old system encrypts its SQLite databases page by page (4096 bytes): each page is XORed
 * with an OFB key stream of AES-128 whose first block is the page number (1-based, 32-bit little
 * endian) followed by 12 zero bytes; bytes 16 to 23 of the first page stay unencrypted. AES in ECB
 * mode is only the block function of that stream and part of the format of the old system, which is
 * only read here. The result must begin with the header of a SQLite database.
 */
public final class LegacyFileDecryptor {

  /** Size of a page of the old system. */
  public static final int PAGE_SIZE = 4096;

  /** Length of the key of the old system in bytes. */
  public static final int KEY_LENGTH = 16;

  private static final int BLOCK = 16;
  private static final byte[] SQLITE_HEADER = "SQLite format 3\0".getBytes(StandardCharsets.UTF_8);
  private static final int PLAIN_FROM = 16;
  private static final int PLAIN_TO = 24;

  private final SecretKeySpec key;

  /**
   * Creates the decryptor.
   *
   * @param key the key of the old system, exactly 16 bytes; the array is copied
   * @throws IllegalArgumentException if the key does not have 16 bytes; the message names no key
   */
  public LegacyFileDecryptor(byte[] key) {
    if (key.length != KEY_LENGTH) {
      throw new IllegalArgumentException("The key of the old system must have 16 bytes");
    }
    this.key = new SecretKeySpec(key, "AES");
  }

  /**
   * Decrypts a file.
   *
   * @param encrypted the encrypted file; not changed
   * @return the database in plain text, only in memory
   * @throws LegacyFileUnreadableException if the length is not a multiple of a page or the result
   *     is no SQLite database (another key, another kind of file)
   */
  public byte[] decrypt(byte[] encrypted) {
    if (encrypted.length == 0 || encrypted.length % PAGE_SIZE != 0) {
      throw new LegacyFileUnreadableException();
    }
    byte[] plain = new byte[encrypted.length];
    try {
      Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, key);
      byte[] block = new byte[BLOCK];
      byte[] next = new byte[BLOCK];
      for (int page = 0; page < encrypted.length / PAGE_SIZE; page++) {
        Arrays.fill(block, (byte) 0);
        ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN).putInt(page + 1);
        int start = page * PAGE_SIZE;
        for (int offset = 0; offset < PAGE_SIZE; offset += BLOCK) {
          cipher.update(block, 0, BLOCK, next, 0);
          System.arraycopy(next, 0, block, 0, BLOCK);
          for (int i = 0; i < BLOCK; i++) {
            plain[start + offset + i] = (byte) (encrypted[start + offset + i] ^ block[i]);
          }
        }
      }
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("AES is not available", e);
    }
    System.arraycopy(encrypted, PLAIN_FROM, plain, PLAIN_FROM, PLAIN_TO - PLAIN_FROM);
    if (!Arrays.equals(plain, 0, SQLITE_HEADER.length, SQLITE_HEADER, 0, SQLITE_HEADER.length)) {
      Arrays.fill(plain, (byte) 0);
      throw new LegacyFileUnreadableException();
    }
    return plain;
  }

  /**
   * Names the class only, never the key (research R1).
   *
   * @return a text without key
   */
  @Override
  public String toString() {
    return "LegacyFileDecryptor";
  }
}

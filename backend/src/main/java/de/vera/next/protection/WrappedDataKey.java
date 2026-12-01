package de.vera.next.protection;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * A data key encrypted with the organisation key (R20), as stored in {@code mandates.dataKey}.
 *
 * <p>Immutable: the bytes are copied on the way in and out. {@link #toString()} never shows them.
 */
public final class WrappedDataKey {

  /** The encrypted Tink keyset of the data key. */
  private final byte[] bytes;

  /**
   * Wraps the stored bytes.
   *
   * @param bytes the encrypted keyset
   */
  private WrappedDataKey(byte[] bytes) {
    if (bytes.length == 0) {
      throw new IllegalArgumentException("A wrapped data key cannot be empty");
    }
    this.bytes = bytes.clone();
  }

  /**
   * Restores a wrapped data key from storage.
   *
   * @param bytes the stored bytes
   * @return the wrapped data key
   */
  public static WrappedDataKey of(byte[] bytes) {
    return new WrappedDataKey(bytes);
  }

  /**
   * Returns a copy of the bytes for storage.
   *
   * @return the encrypted keyset
   */
  public byte[] bytes() {
    return bytes.clone();
  }

  /**
   * Compares the stored bytes.
   *
   * @param other the other object
   * @return true if both hold the same bytes
   */
  @Override
  public boolean equals(@Nullable Object other) {
    return other instanceof WrappedDataKey key && Arrays.equals(bytes, key.bytes);
  }

  /**
   * Hashes the stored bytes.
   *
   * @return the hash code
   */
  @Override
  public int hashCode() {
    return Arrays.hashCode(bytes);
  }

  /**
   * Returns a fixed text without key material.
   *
   * @return {@code WrappedDataKey[redacted]}
   */
  @Override
  public String toString() {
    return "WrappedDataKey[redacted]";
  }
}

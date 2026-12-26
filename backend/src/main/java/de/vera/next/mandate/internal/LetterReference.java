package de.vera.next.mandate.internal;

import java.time.Instant;
import java.util.Date;
import java.util.regex.Pattern;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * Reference of a mandate to a stored letter (030 data-model.md: LetterReference). The file itself
 * is in {@code mandate_letters}; its original name is never stored (030 FR-015).
 *
 * @param id ID of the file, 128 random bits in Base64url
 * @param mediaType the format found when checking the file
 * @param bytes size of the stored file, 1 byte to 10 MB
 * @param storedAt when it was stored
 * @param addedToArchived whether it was added to the archived mandate, so it can be removed for 24
 *     hours (030 FR-014)
 */
public record LetterReference(
    String id, MediaType mediaType, int bytes, Instant storedAt, boolean addedToArchived) {

  /** Largest letter (030 FR-010). */
  static final int MAX_BYTES = 10 * 1024 * 1024;

  /** Format of the ID. */
  private static final Pattern ID_FORMAT = Pattern.compile("[A-Za-z0-9_-]{22}");

  /** Formats of stored letters; every image is stored as JPEG (030 FR-012). */
  public enum MediaType {
    /** A PDF, stored unchanged. */
    PDF("application/pdf", "pdf"),
    /** An image, rewritten without metadata. */
    JPEG("image/jpeg", "jpg");

    private final String value;
    private final String extension;

    /**
     * Names the format.
     *
     * @param value the media type
     * @param extension the file name extension
     */
    MediaType(String value, String extension) {
      this.value = value;
      this.extension = extension;
    }

    /**
     * The media type.
     *
     * @return the value for {@code Content-Type}
     */
    public String value() {
      return value;
    }

    /**
     * The file name extension.
     *
     * @return the extension without dot
     */
    public String extension() {
      return extension;
    }

    /**
     * Reads a stored media type.
     *
     * @param value the stored value
     * @return the format
     */
    static MediaType of(String value) {
      for (MediaType type : values()) {
        if (type.value.equals(value)) {
          return type;
        }
      }
      throw new IllegalArgumentException("Unknown format of a letter");
    }
  }

  /**
   * Checks ID and size.
   *
   * @param id the ID
   * @param mediaType the format
   * @param bytes the size
   * @param storedAt the time
   * @param addedToArchived whether added to the archived mandate
   */
  public LetterReference {
    if (!ID_FORMAT.matcher(id).matches()) {
      throw new IllegalArgumentException("Malformed ID of a letter");
    }
    if (bytes < 1 || bytes > MAX_BYTES) {
      throw new IllegalArgumentException("Size of a letter out of range");
    }
  }

  /**
   * The same letter, marked as added to the archived mandate.
   *
   * @return the marked reference
   */
  LetterReference asAddedToArchived() {
    return new LetterReference(id, mediaType, bytes, storedAt, true);
  }

  /**
   * The value in the change log: never the content, only what the letter proves and its ID (030
   * FR-023).
   *
   * @param receivedOn the receipt of the termination or revocation
   * @return receipt and ID
   */
  String logValue(java.time.LocalDate receivedOn) {
    return receivedOn + " " + id;
  }

  /**
   * Converts to a MongoDB document.
   *
   * @return the document
   */
  Document toBson() {
    Document document =
        new Document("id", id)
            .append("mediaType", mediaType.value())
            .append("bytes", bytes)
            .append("storedAt", Date.from(storedAt));
    if (addedToArchived) {
      document.append("addedToArchived", true);
    }
    return document;
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document, or null
   * @return the reference, or null
   */
  static @Nullable LetterReference fromBson(@Nullable Document document) {
    if (document == null) {
      return null;
    }
    return new LetterReference(
        document.getString("id"),
        MediaType.of(document.getString("mediaType")),
        document.get("bytes", Number.class).intValue(),
        document.getDate("storedAt").toInstant(),
        document.getBoolean("addedToArchived", false));
  }
}

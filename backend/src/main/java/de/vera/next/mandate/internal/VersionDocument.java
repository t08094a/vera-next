package de.vera.next.mandate.internal;

import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.Objects;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;

/**
 * The stored PDF of a closed version (021 FR-002, FR-015; data-model.md: MandateVersionDocument).
 * Inserted with the version and never changed by the application.
 *
 * @param id the ID of the version
 * @param mandateId the mandate (MandateVersionDocument.mandateId)
 * @param number the version number (MandateVersionDocument.number)
 * @param content the encrypted PDF (MandateVersionDocument.content)
 * @param sha256 the checksum of the PDF as hex (MandateVersionDocument.sha256)
 * @param size the size of the PDF in bytes (MandateVersionDocument.size)
 * @param createdAt the closing of the version (MandateVersionDocument.createdAt)
 */
// The ciphertext is copied in and out; equals and hashCode are overridden below.
@SuppressWarnings("ArrayRecordComponent")
public record VersionDocument(
    String id,
    String mandateId,
    int number,
    byte[] content,
    String sha256,
    int size,
    Instant createdAt) {

  /** Largest PDF of a version: 5 MB (021 FR-002). */
  static final int MAX_SIZE = 5 * 1024 * 1024;

  /**
   * Copies the ciphertext.
   *
   * @param id ID
   * @param mandateId mandate
   * @param number number
   * @param content ciphertext
   * @param sha256 checksum
   * @param size size
   * @param createdAt creation
   */
  public VersionDocument {
    content = content.clone();
  }

  @Override
  public byte[] content() {
    return content.clone();
  }

  /**
   * Converts to a MongoDB document.
   *
   * @return the document
   */
  Document toBson() {
    return new Document("_id", id)
        .append("mandateId", mandateId)
        .append("number", number)
        .append("content", new Binary(content))
        .append("sha256", sha256)
        .append("size", size)
        .append("createdAt", Date.from(createdAt));
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document
   * @return the stored PDF
   */
  static VersionDocument fromBson(Document document) {
    return new VersionDocument(
        document.getString("_id"),
        document.getString("mandateId"),
        document.get("number", Number.class).intValue(),
        document.get("content", Binary.class).getData(),
        document.getString("sha256"),
        document.get("size", Number.class).intValue(),
        document.getDate("createdAt").toInstant());
  }

  @Override
  public String toString() {
    return "VersionDocument[mandateId=" + mandateId + ", number=" + number + "]";
  }

  @Override
  public boolean equals(@Nullable Object other) {
    return other instanceof VersionDocument that
        && id.equals(that.id)
        && Arrays.equals(content, that.content);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, Arrays.hashCode(content));
  }
}

package de.vera.next.mandate.internal;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A signed document of a mandate without its content (044 data-model.md: SignedDocument). The
 * original file name is never stored (044 FR-008).
 *
 * @param id ID of the document, 128 random bits in Base64url
 * @param kind the kind
 * @param versionNumber the closed version it belongs to, or null
 * @param label the label of a document of kind {@link SignedDocumentKind#OTHER}, otherwise null
 * @param mediaType the format found when checking the file
 * @param bytes size of the stored file, 1 byte to 10 MB
 * @param storedAt when it was stored
 * @param addedToArchived whether it was added to the archived mandate, so it can be removed for 24
 *     hours (044 FR-021)
 */
public record SignedDocument(
    String id,
    SignedDocumentKind kind,
    @Nullable Integer versionNumber,
    @Nullable String label,
    LetterReference.MediaType mediaType,
    int bytes,
    Instant storedAt,
    boolean addedToArchived) {

  /**
   * Checks the size.
   *
   * @param id the ID
   * @param kind the kind
   * @param versionNumber the version, or null
   * @param label the label, or null
   * @param mediaType the format
   * @param bytes the size
   * @param storedAt the time
   * @param addedToArchived whether added to the archived mandate
   */
  public SignedDocument {
    if (bytes < 1 || bytes > LetterReference.MAX_BYTES) {
      throw new IllegalArgumentException("Size of a signed document out of range");
    }
  }

  /**
   * The value in the change log: never the label or the content (044 FR-034).
   *
   * @return kind, version if any, and ID
   */
  String logValue() {
    return kind + (versionNumber == null ? "" : " V" + versionNumber) + " " + id;
  }

  /**
   * The suggested file name, never with the label (044 FR-011).
   *
   * @param mandateNumber the number of the mandate
   * @return for example {@code Versicherungsschein-10042-V2.pdf}
   */
  String fileName(int mandateNumber) {
    return kind.fileName()
        + "-"
        + mandateNumber
        + (versionNumber == null ? "" : "-V" + versionNumber)
        + "."
        + mediaType.extension();
  }

  /**
   * Hides the label.
   *
   * @return kind, version and ID
   */
  @Override
  public String toString() {
    return "SignedDocument[" + logValue() + "]";
  }
}

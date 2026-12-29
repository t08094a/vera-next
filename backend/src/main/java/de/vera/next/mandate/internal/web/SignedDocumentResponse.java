package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.SignedDocument;
import de.vera.next.mandate.internal.SignedDocumentKind;
import de.vera.next.mandate.internal.SignedDocuments;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A signed document without original file name (contracts/openapi.yaml: SignedDocument; 044
 * FR-008).
 *
 * @param id the ID
 * @param kind the kind
 * @param versionNumber the closed version it belongs to, or null
 * @param label the label, or null
 * @param mediaType the format found when it was checked
 * @param bytes the size
 * @param storedAt when it was stored
 * @param removable whether it can be removed now
 * @param removableUntil end of the removal at an archived mandate, or null
 */
public record SignedDocumentResponse(
    String id,
    SignedDocumentKind kind,
    @Nullable Integer versionNumber,
    @Nullable String label,
    String mediaType,
    int bytes,
    Instant storedAt,
    boolean removable,
    @Nullable Instant removableUntil) {

  /**
   * Builds the answer.
   *
   * @param entry the document with what is possible
   * @return the answer
   */
  static SignedDocumentResponse of(SignedDocuments.Entry entry) {
    SignedDocument document = entry.document();
    return new SignedDocumentResponse(
        document.id(),
        document.kind(),
        document.versionNumber(),
        document.label(),
        document.mediaType().value(),
        document.bytes(),
        document.storedAt(),
        entry.removable(),
        entry.removableUntil());
  }

  /**
   * Hides the label.
   *
   * @return kind and ID
   */
  @Override
  public String toString() {
    return "SignedDocumentResponse[" + kind + " " + id + "]";
  }

  /**
   * The signed documents of a mandate (contracts/openapi.yaml: SignedDocumentList).
   *
   * @param addable whether documents can be added
   * @param versions the closed versions, the newest first
   * @param documents the documents, the newest first
   */
  public record Listing(
      boolean addable,
      List<SignedDocuments.ClosedVersion> versions,
      List<SignedDocumentResponse> documents) {

    /**
     * Builds the answer.
     *
     * @param listing the documents and what is possible
     * @return the answer
     */
    static Listing of(SignedDocuments.Listing listing) {
      return new Listing(
          listing.addable(),
          listing.versions(),
          listing.documents().stream().map(SignedDocumentResponse::of).toList());
    }
  }
}

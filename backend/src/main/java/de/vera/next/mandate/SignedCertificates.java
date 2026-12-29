package de.vera.next.mandate;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Reading of the signed insurance certificates of closed versions, for other modules (044 FR-050).
 *
 * <p>Checks neither person nor role and writes no log entry: the caller must do both before. Hands
 * out only certificates, never other signed documents, and nothing of unknown, deleted, reduced or
 * restricted mandates.
 */
public interface SignedCertificates {

  /**
   * The signed certificates of a version, without their content.
   *
   * @param mandateId the public ID of the mandate
   * @param versionNumber the number of the closed version
   * @return the certificates, the newest first
   */
  List<SignedCertificate> ofVersion(String mandateId, int versionNumber);

  /**
   * Reads a signed certificate.
   *
   * @param mandateId the public ID of the mandate
   * @param documentId the ID of the document
   * @return format and bytes, empty if there is no such certificate
   */
  Optional<SignedCertificateFile> read(String mandateId, String documentId);

  /**
   * A signed certificate without its content.
   *
   * @param id the ID of the document
   * @param mediaType {@code application/pdf} or {@code image/jpeg}
   * @param bytes the size
   * @param storedAt when it was stored
   */
  record SignedCertificate(String id, String mediaType, int bytes, Instant storedAt) {}

  /**
   * The content of a signed certificate.
   *
   * @param mediaType {@code application/pdf} or {@code image/jpeg}
   * @param content the bytes, not a copy
   */
  @SuppressWarnings("ArrayRecordComponent") // compared by content, see equals
  record SignedCertificateFile(String mediaType, byte[] content) {

    /**
     * Compares format and bytes, not the reference of the array.
     *
     * @param other the other object
     * @return true if both have the same format and bytes
     */
    @Override
    public boolean equals(Object other) {
      return other instanceof SignedCertificateFile(String type, byte[] bytes)
          && mediaType.equals(type)
          && Arrays.equals(content, bytes);
    }

    /**
     * Matches {@link #equals(Object)}.
     *
     * @return the hash of format and bytes
     */
    @Override
    public int hashCode() {
      return 31 * mediaType.hashCode() + Arrays.hashCode(content);
    }

    /**
     * Hides the content.
     *
     * @return format and size
     */
    @Override
    public String toString() {
      return "SignedCertificateFile[" + mediaType + ", " + content.length + " bytes]";
    }
  }
}

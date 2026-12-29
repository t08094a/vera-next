package de.vera.next.mandate.internal;

import de.vera.next.mandate.SignedCertificates;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Reads signed certificates for other modules (044 FR-050; contracts/api.md: Modul mandate). */
@Component
class SignedCertificateReader implements SignedCertificates {

  private final MandateRepository mandates;
  private final SignedDocumentStore store;

  /**
   * Creates the reader.
   *
   * @param mandates the stored mandates
   * @param store the signed documents
   */
  SignedCertificateReader(MandateRepository mandates, SignedDocumentStore store) {
    this.mandates = mandates;
    this.store = store;
  }

  @Override
  public List<SignedCertificate> ofVersion(String mandateId, int versionNumber) {
    return readable(mandateId).stream()
        .flatMap(mandate -> store.all(mandate).stream())
        .filter(SignedCertificateReader::isCertificate)
        .filter(document -> Objects.equals(document.versionNumber(), versionNumber))
        .map(document ->
            new SignedCertificate(
                document.id(), document.mediaType().value(), document.bytes(), document.storedAt()))
        .toList();
  }

  @Override
  public Optional<SignedCertificateFile> read(String mandateId, String documentId) {
    return readable(mandateId)
        .flatMap(mandate ->
            store
                .find(mandate, documentId)
                .filter(SignedCertificateReader::isCertificate)
                .flatMap(document ->
                    store
                        .read(mandate, documentId)
                        .map(content ->
                            new SignedCertificateFile(document.mediaType().value(), content))));
  }

  /**
   * A mandate whose certificates may be handed out.
   *
   * @param mandateId the public ID
   * @return the mandate, empty if unknown, deleted or marked by the retention run
   */
  private Optional<MandateDocument> readable(String mandateId) {
    return mandates.findWithContent(mandateId).filter(mandate -> mandate.retention() == null);
  }

  /**
   * Whether a document is a certificate.
   *
   * @param document the document
   * @return true if so
   */
  private static boolean isCertificate(SignedDocument document) {
    return document.kind() == SignedDocumentKind.CERTIFICATE;
  }
}

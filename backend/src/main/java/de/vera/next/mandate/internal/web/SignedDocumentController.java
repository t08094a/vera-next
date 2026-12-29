package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.SignedDocumentKind;
import de.vera.next.mandate.internal.SignedDocuments;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints of the signed documents (contracts/openapi.yaml: listSignedDocuments,
 * storeSignedDocument, getSignedDocument, deleteSignedDocument; 044).
 *
 * <p>Only translates between HTTP and {@link SignedDocuments}, which checks caller, ownership,
 * status, limits and the file itself. The details come as a part and not in the address, so no
 * label appears in a log (044 FR-032).
 */
@RestController
@RequestMapping(path = "/api/mandates/{mandateId}/documents")
class SignedDocumentController {

  private final SignedDocuments documents;

  /**
   * Creates the controller.
   *
   * @param documents the signed documents
   */
  SignedDocumentController(SignedDocuments documents) {
    this.documents = documents;
  }

  /**
   * What belongs to the uploaded file.
   *
   * @param kind the kind
   * @param versionNumber the closed version, or null
   * @param label the label, or null
   * @param confirmed the confirmation needed at an archived mandate
   */
  record DetailsInput(
      @NotNull SignedDocumentKind kind,
      @Nullable Integer versionNumber,
      @Nullable String label,
      @Nullable Boolean confirmed) {

    /**
     * Converts the checked input.
     *
     * @return the details
     */
    SignedDocuments.Details details() {
      return new SignedDocuments.Details(
          kind, versionNumber, label, Boolean.TRUE.equals(confirmed));
    }

    /**
     * Hides the label.
     *
     * @return the kind only
     */
    @Override
    public String toString() {
      return "DetailsInput[" + kind + "]";
    }
  }

  /**
   * Operation {@code listSignedDocuments}.
   *
   * @param mandateId the mandate
   * @return the documents, never cached
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  SignedDocumentResponse.Listing list(@PathVariable String mandateId) {
    return SignedDocumentResponse.Listing.of(documents.list(mandateId));
  }

  /**
   * Operation {@code storeSignedDocument}. Declared type and name of the file are ignored; the
   * content decides about the format.
   *
   * @param mandateId the mandate
   * @param file the file, held in memory
   * @param details what belongs to it
   * @return the stored document
   */
  @PostMapping(
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  SignedDocumentResponse store(
      @PathVariable String mandateId,
      @RequestPart("file") MultipartFile file,
      @RequestPart("details") @Valid DetailsInput details) {
    return SignedDocumentResponse.of(documents.store(mandateId, details.details(), bytes(file)));
  }

  /**
   * Operation {@code getSignedDocument}: always as attachment, so the browser never shows an
   * uploaded file inside VERA (044 FR-011).
   *
   * @param mandateId the mandate
   * @param documentId the document
   * @return the file, never cached
   */
  @GetMapping("/{documentId}")
  ResponseEntity<byte[]> read(@PathVariable String mandateId, @PathVariable String documentId) {
    SignedDocuments.Delivery delivery = documents.read(mandateId, documentId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(delivery.file().mediaType().value()))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(delivery.fileName()).build().toString())
        .cacheControl(CacheControl.noStore())
        .body(delivery.file().content());
  }

  /**
   * Operation {@code deleteSignedDocument}.
   *
   * @param mandateId the mandate
   * @param documentId the document
   */
  @DeleteMapping("/{documentId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void delete(@PathVariable String mandateId, @PathVariable String documentId) {
    documents.remove(mandateId, documentId);
  }

  /**
   * The bytes of the uploaded part.
   *
   * @param file the part
   * @return the bytes
   */
  private static byte[] bytes(MultipartFile file) {
    try {
      return file.getBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}

package de.vera.next.mandate.internal;

import de.vera.next.annex.AnnexKind;
import de.vera.next.mandate.internal.document.OutputComposer;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.OutputProfile;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Puts certificate, contents and annexes of a closed version together (036 FR-010 to FR-013,
 * FR-031; 041 US2, US3). Reads the mandate exactly once, whatever the output contains: the right to
 * it is checked first, the read counted and recorded (041 research R10; plan T-A1, T-A9).
 */
@Service
public class VersionOutputs {

  /** Beginning of the file name of a profile and of the stored documents (036 FR-013). */
  static final String CERTIFICATE_FILE = "Versicherungsschein";

  private final MandateService mandates;
  private final MandateVersionStore versions;
  private final MandateVersionDocumentStore storedDocuments;
  private final VersionDocuments documents;
  private final OutputAnnexes annexes;
  private final OutputComposer composer;

  /**
   * Creates the service.
   *
   * @param mandates the mandates
   * @param versions the closed versions
   * @param storedDocuments the PDFs stored at closing
   * @param documents reads a stored PDF and checks it
   * @param annexes creates the annexes
   * @param composer puts the pages together
   */
  VersionOutputs(
      MandateService mandates,
      MandateVersionStore versions,
      MandateVersionDocumentStore storedDocuments,
      VersionDocuments documents,
      OutputAnnexes annexes,
      OutputComposer composer) {
    this.mandates = mandates;
    this.versions = versions;
    this.storedDocuments = storedDocuments;
    this.documents = documents;
    this.annexes = annexes;
    this.composer = composer;
  }

  /**
   * Creates the output of a profile.
   *
   * @param id the mandate
   * @param number the version number
   * @param profile the profile of the trusted person
   * @return file name and PDF
   * @throws ResourceNotAccessibleException for a foreign or unknown mandate or version
   * @throws StateConflictException {@code DOCUMENT_DAMAGED}, {@code NO_DIRECT_DEBIT}, {@code
   *     ANNEX_TEXT_MISSING} or {@code CREDITOR_MISSING}
   */
  public Output byProfile(String id, int number, OutputProfile profile) {
    return create(id, number, profile, CERTIFICATE_FILE);
  }

  /**
   * Creates a single document, once and without blank pages (041 FR-023, FR-025).
   *
   * @param id the mandate
   * @param number the version number
   * @param document the document
   * @return file name and PDF
   * @throws ResourceNotAccessibleException for a foreign or unknown mandate or version
   * @throws StateConflictException as for {@link #byProfile}
   */
  public Output single(String id, int number, OutputDocument document) {
    return create(
        id,
        number,
        new OutputProfile(List.of(new OutputPart(document, 1)), false),
        OutputAnnexes.kind(document).map(AnnexKind::fileName).orElse(CERTIFICATE_FILE));
  }

  /**
   * Creates an output.
   *
   * @param id the mandate
   * @param number the version number
   * @param profile what to put together
   * @param file the beginning of the file name
   * @return file name and PDF
   */
  private Output create(String id, int number, OutputProfile profile, String file) {
    MandateView view = mandates.readOwn(id);
    MandateDocument mandate = view.document();
    MandateVersion version =
        versions.find(mandate.id(), number).orElseThrow(ResourceNotAccessibleException::new);
    Set<OutputDocument> wanted = EnumSet.noneOf(OutputDocument.class);
    profile.parts().forEach(part -> wanted.add(part.document()));
    Map<OutputDocument, byte[]> created = annexes.create(wanted, view, version);
    boolean needsStored =
        wanted.contains(OutputDocument.CERTIFICATE) || wanted.contains(OutputDocument.CONTENTS);
    byte @Nullable [] stored = needsStored ? stored(mandate, number) : null;
    return new Output(fileName(file, mandate, number), composer.compose(stored, created, profile));
  }

  /**
   * The file name of an output: document, mandate number and version, no personal data.
   *
   * @param file the beginning of the file name
   * @param mandate the mandate
   * @param number the version number
   * @return ASCII characters only
   */
  static String fileName(String file, MandateDocument mandate, int number) {
    return file + "-" + mandate.mandateNumber() + "-V" + number + ".pdf";
  }

  /**
   * Reads the PDF stored at closing (021 FR-015).
   *
   * @param mandate the mandate
   * @param number the version number
   * @return the PDF
   * @throws ResourceNotAccessibleException if the version has none
   * @throws StateConflictException {@code DOCUMENT_DAMAGED} if the checksum does not match
   */
  private byte[] stored(MandateDocument mandate, int number) {
    VersionDocument stored =
        storedDocuments.find(mandate.id(), number).orElseThrow(ResourceNotAccessibleException::new);
    return documents
        .read(mandate, stored)
        .orElseThrow(() -> {
          mandates.recordDocumentIntegrityFailure(mandate.id());
          return new StateConflictException("DOCUMENT_DAMAGED");
        });
  }

  /** An output to deliver. */
  public static final class Output {

    private final String fileName;
    private final byte[] pdf;

    /**
     * Creates an output.
     *
     * @param fileName the file name, ASCII only
     * @param pdf the document
     */
    Output(String fileName, byte[] pdf) {
      this.fileName = fileName;
      this.pdf = pdf;
    }

    /**
     * The file name.
     *
     * @return ASCII characters only
     */
    public String fileName() {
      return fileName;
    }

    /**
     * The document.
     *
     * @return the PDF, not copied
     */
    public byte[] pdf() {
      return pdf;
    }
  }
}

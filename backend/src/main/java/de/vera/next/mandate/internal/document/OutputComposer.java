package de.vera.next.mandate.internal.document;

import de.vera.next.trustedperson.OutputProfile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.openpdf.text.Document;
import org.openpdf.text.PageSize;
import org.openpdf.text.pdf.PdfCopy;
import org.openpdf.text.pdf.PdfReader;
import org.springframework.stereotype.Component;

/**
 * Puts the pages of a stored insurance certificate together by a profile (036 FR-010 to FR-013,
 * docs/adr/0033). Pages are copied, never created anew, so they look like the signed document;
 * copies of a page share their content, so the output stays small.
 */
@Component
public class OutputComposer {

  /**
   * Composes an output.
   *
   * @param stored the PDF stored at closing, created by {@link InsuranceDocument}; not changed
   * @param profile the profile
   * @return the composed PDF; the stored bytes if the profile changes nothing (FR-012)
   */
  public byte[] compose(byte[] stored, OutputProfile profile) {
    try (PdfReader reader = new PdfReader(stored)) {
      int pageCount = reader.getNumberOfPages();
      List<Integer> pages =
          OutputSequence.of(profile, InsuranceDocument.CERTIFICATE_PAGES, pageCount);
      return OutputSequence.unchanged(pages, pageCount) ? stored : copy(reader, pages);
    } catch (IOException unreadable) {
      throw new UncheckedIOException("stored certificate not readable", unreadable);
    }
  }

  /**
   * Copies pages into a new document.
   *
   * @param reader the stored document
   * @param pages the pages
   * @return the new document
   * @throws IOException if a page cannot be read
   */
  private static byte[] copy(PdfReader reader, List<Integer> pages) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    Document document = new Document(PageSize.A4);
    // Closing the document closes the copy too; the block closes it if a page cannot be read.
    try (PdfCopy copy = new PdfCopy(document, out)) {
      String title = reader.getInfo().get("Title");
      if (title != null) {
        document.addTitle(title);
      }
      document.open();
      for (int page : pages) {
        if (page == OutputSequence.BLANK) {
          copy.addPage(PageSize.A4, 0);
        } else {
          copy.addPage(copy.getImportedPage(reader, page));
        }
      }
      document.close();
    }
    return out.toByteArray();
  }
}

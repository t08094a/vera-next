package de.vera.next.mandate.internal.document;

import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputProfile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.openpdf.text.Document;
import org.openpdf.text.PageSize;
import org.openpdf.text.pdf.PdfCopy;
import org.openpdf.text.pdf.PdfReader;
import org.springframework.stereotype.Component;

/**
 * Puts the pages of the stored insurance certificate and of the annexes together by a profile (036
 * FR-010 to FR-013, 041 FR-023; docs/adr/0033, 0036). Pages are copied, never created anew, so they
 * look like the signed document; copies of a page share their content, so the output stays small.
 */
@Component
public class OutputComposer {

  /** Stands for a blank page. */
  private static final Page BLANK = new Page(null, 0);

  /**
   * Composes an output.
   *
   * @param stored the PDF stored at closing, created by {@link InsuranceDocument}; not changed;
   *     {@code null} if the profile contains neither certificate nor contents
   * @param annexes the annexes of the profile that apply; a missing one is left out
   * @param profile the profile
   * @return the composed PDF; the bytes of a source if the output is exactly this source (036
   *     FR-012)
   */
  public byte[] compose(
      byte @Nullable [] stored, Map<OutputDocument, byte[]> annexes, OutputProfile profile) {
    try (Sources sources = new Sources()) {
      Map<OutputDocument, List<Page>> documents = new EnumMap<>(OutputDocument.class);
      if (stored != null) {
        List<Page> pages = sources.open(stored);
        int split = InsuranceDocument.CERTIFICATE_PAGES;
        documents.put(OutputDocument.CERTIFICATE, pages.subList(0, split));
        documents.put(OutputDocument.CONTENTS, pages.subList(split, pages.size()));
      }
      for (Map.Entry<OutputDocument, byte[]> annex : annexes.entrySet()) {
        documents.put(annex.getKey(), sources.open(annex.getValue()));
      }
      List<Page> pages = OutputSequence.of(profile, documents, BLANK);
      byte[] unchanged = sources.unchanged(pages);
      return unchanged == null ? copy(pages) : unchanged;
    } catch (IOException unreadable) {
      throw new UncheckedIOException("document not readable", unreadable);
    }
  }

  /**
   * Copies pages into a new document.
   *
   * @param pages the pages, at least one
   * @return the new document
   * @throws IOException if a page cannot be read
   */
  private static byte[] copy(List<Page> pages) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    Document document = new Document(PageSize.A4);
    // Closing the document closes the copy too; the block closes it if a page cannot be read.
    try (PdfCopy copy = new PdfCopy(document, out)) {
      PdfReader first = pages.getFirst().source();
      String title = first == null ? null : first.getInfo().get("Title");
      if (title != null) {
        document.addTitle(title);
      }
      document.open();
      for (Page page : pages) {
        PdfReader source = page.source();
        if (source == null) {
          copy.addPage(PageSize.A4, 0);
        } else {
          copy.addPage(copy.getImportedPage(source, page.number()));
        }
      }
      document.close();
    }
    return out.toByteArray();
  }

  /**
   * A page to output.
   *
   * @param source the document, {@code null} for a blank page
   * @param number the number in the document, from 1
   */
  private record Page(@Nullable PdfReader source, int number) {}

  /** The opened documents of an output; closing closes all of them. */
  private static final class Sources implements AutoCloseable {

    private final List<PdfReader> readers = new ArrayList<>();
    private final List<byte[]> contents = new ArrayList<>();

    /**
     * Opens a document.
     *
     * @param pdf the document
     * @return its pages in order
     * @throws IOException if it cannot be read
     */
    List<Page> open(byte[] pdf) throws IOException {
      PdfReader reader = new PdfReader(pdf);
      readers.add(reader);
      contents.add(pdf);
      return pagesOf(reader);
    }

    /**
     * Finds the document an output consists of, page by page.
     *
     * @param pages the pages to output
     * @return the bytes of the document, or {@code null} if the output is another one
     */
    byte @Nullable [] unchanged(List<Page> pages) {
      for (int index = 0; index < readers.size(); index++) {
        if (pages.equals(pagesOf(readers.get(index)))) {
          return contents.get(index);
        }
      }
      return null;
    }

    /**
     * The pages of a document.
     *
     * @param reader the document
     * @return the pages in order
     */
    private static List<Page> pagesOf(PdfReader reader) {
      return IntStream.rangeClosed(1, reader.getNumberOfPages())
          .mapToObj(number -> new Page(reader, number))
          .toList();
    }

    @Override
    public void close() {
      readers.forEach(PdfReader::close);
    }
  }
}

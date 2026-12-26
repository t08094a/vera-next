package de.vera.next.mandate.internal;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdfwriter.compress.CompressParameters;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionJavaScript;

/** Files for the tests of the letters, created here and without personal data (030). */
public final class LetterTestFiles {

  /** Utility class. */
  private LetterTestFiles() {}

  /**
   * A plain PDF as most scanners write it.
   *
   * @param pages the number of pages
   * @param title a title, so files differ and can be searched for
   * @return the bytes
   * @throws IOException if writing fails
   */
  public static byte[] pdf(int pages, String title) throws IOException {
    try (PDDocument document = new PDDocument()) {
      for (int i = 0; i < pages; i++) {
        document.addPage(new PDPage());
      }
      PDDocumentInformation information = new PDDocumentInformation();
      information.setTitle(title);
      document.setDocumentInformation(information);
      return saved(document);
    }
  }

  /**
   * A PDF with a script that runs when it is opened.
   *
   * @return the bytes
   * @throws IOException if writing fails
   */
  public static byte[] pdfWithScript() throws IOException {
    try (PDDocument document = new PDDocument()) {
      document.addPage(new PDPage());
      document.getDocumentCatalog().setOpenAction(new PDActionJavaScript("app.alert(1)"));
      return saved(document);
    }
  }

  /**
   * A white image.
   *
   * @param format {@code jpeg} or {@code png}
   * @return the bytes
   * @throws IOException if writing fails
   */
  public static byte[] image(String format) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(60, 80, BufferedImage.TYPE_INT_RGB), format, out);
    return out.toByteArray();
  }

  /**
   * Saves without compressed objects.
   *
   * @param document the document
   * @return the bytes
   * @throws IOException if writing fails
   */
  private static byte[] saved(PDDocument document) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    document.save(out, CompressParameters.NO_COMPRESSION);
    return out.toByteArray();
  }
}

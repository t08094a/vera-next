package de.vera.next.mandate.internal.document;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.util.Map;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfTemplate;

/**
 * Draws the QR code of the insurance certificate (047 FR-001, FR-004; research R5): black shapes
 * without an image, so that it stays sharp in every print. The quiet zone is the free space of the
 * page around it.
 */
final class CheckCodeDrawing {

  /** Utility class. */
  private CheckCodeDrawing() {}

  /**
   * Draws a QR code once, to be placed on every page.
   *
   * @param canvas any canvas of the document
   * @param text the text of the QR code
   * @param size width and height in points
   * @return the drawing
   */
  static PdfTemplate draw(PdfContentByte canvas, String text, float size) {
    BitMatrix modules = encode(text);
    float module = size / modules.getWidth();
    PdfTemplate drawing = canvas.createTemplate(size, size);
    drawing.setGrayFill(0);
    for (int row = 0; row < modules.getHeight(); row++) {
      int start = 0;
      while (start < modules.getWidth()) {
        int end = start;
        while (end < modules.getWidth() && modules.get(end, row)) {
          end++;
        }
        if (end > start) {
          drawing.rectangle(
              start * module, size - (row + 1) * module, (end - start) * module, module);
        }
        start = end + 1;
      }
    }
    // One fill for all shapes: single ones would leave fine white lines between the rows.
    drawing.fill();
    return drawing;
  }

  /**
   * Calculates the modules with error correction M (FR-004).
   *
   * @param text the text
   * @return the modules without quiet zone
   */
  private static BitMatrix encode(String text) {
    try {
      return new QRCodeWriter()
          .encode(
              text,
              BarcodeFormat.QR_CODE,
              0,
              0,
              Map.of(
                  EncodeHintType.ERROR_CORRECTION,
                  ErrorCorrectionLevel.M,
                  EncodeHintType.MARGIN,
                  0,
                  // Digits and capital letters take less space, so the modules get larger.
                  EncodeHintType.QR_COMPACT,
                  true));
    } catch (WriterException tooLong) {
      // Without the text: it holds the check code.
      throw new IllegalStateException("The check code does not fit into a QR code");
    }
  }
}

package de.vera.next.mandate.internal.document;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.NotFoundException;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.ResultMetadataType;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/** Reads the QR code of a rendered page, as a scanner does (047 SC-001, SC-002). */
public final class QrCodes {

  /** Usual resolution of a scan. */
  private static final int DPI = 200;

  /** Brightness above which a pixel counts as paper. */
  private static final int LIGHT = 200;

  /** Utility class. */
  private QrCodes() {}

  /**
   * The text of the QR code on a page.
   *
   * @param pdf the document
   * @param page the page, from 1
   * @return the text
   * @throws IOException if the document cannot be read
   * @throws ReaderException if the page has no readable QR code
   */
  public static String read(byte[] pdf, int page) throws IOException, ReaderException {
    return read(render(pdf, page, DPI));
  }

  /**
   * Whether a page has a QR code.
   *
   * @param pdf the document
   * @param page the page, from 1
   * @return whether one is found
   * @throws IOException if the document cannot be read
   * @throws ReaderException if there is one that cannot be read
   */
  public static boolean present(byte[] pdf, int page) throws IOException, ReaderException {
    try {
      read(pdf, page);
      return true;
    } catch (NotFoundException none) {
      return false;
    }
  }

  /**
   * The text of the QR code in an image.
   *
   * @param image the page or a part of it
   * @return the text
   * @throws ReaderException if there is no readable QR code
   */
  static String read(BufferedImage image) throws ReaderException {
    return decode(image).getText();
  }

  /**
   * The level of the error correction.
   *
   * @param image the page or a part of it
   * @return L, M, Q or H
   * @throws ReaderException if there is no readable QR code
   */
  static String errorCorrection(BufferedImage image) throws ReaderException {
    return String.valueOf(
        decode(image).getResultMetadata().get(ResultMetadataType.ERROR_CORRECTION_LEVEL));
  }

  /**
   * Renders a page.
   *
   * @param pdf the document
   * @param page the page, from 1
   * @param dpi the resolution
   * @return the image
   * @throws IOException if the document cannot be read
   */
  static BufferedImage render(byte[] pdf, int page, int dpi) throws IOException {
    try (PDDocument document = Loader.loadPDF(pdf)) {
      return new PDFRenderer(document).renderImageWithDPI(page - 1, dpi, ImageType.RGB);
    }
  }

  /**
   * Whether a pixel is paper.
   *
   * @param image the page or a part of it
   * @param x the column
   * @param y the row
   * @return whether nothing is printed there
   */
  static boolean isLight(BufferedImage image, int x, int y) {
    return new Color(image.getRGB(x, y)).getGreen() > LIGHT;
  }

  /**
   * The image in two colours only, as a fax or a simple copier makes it.
   *
   * @param image the page or a part of it
   * @return the changed image
   */
  static BufferedImage blackAndWhite(BufferedImage image) {
    return drawn(image, new AffineTransform(), BufferedImage.TYPE_BYTE_BINARY);
  }

  /**
   * The image slightly out of focus.
   *
   * @param image the page or a part of it
   * @return the changed image
   */
  static BufferedImage blurred(BufferedImage image) {
    float[] weights = new float[9];
    Arrays.fill(weights, 1f / weights.length);
    return new ConvolveOp(new Kernel(3, 3, weights), ConvolveOp.EDGE_NO_OP, null)
        .filter(image, null);
  }

  /**
   * The image turned around its centre.
   *
   * @param image the page or a part of it
   * @param degrees the angle
   * @return the changed image
   */
  static BufferedImage rotated(BufferedImage image, double degrees) {
    return drawn(
        image,
        AffineTransform.getRotateInstance(
            Math.toRadians(degrees), image.getWidth() / 2.0, image.getHeight() / 2.0),
        BufferedImage.TYPE_INT_RGB);
  }

  /**
   * The image in another size, for example A4 on A5.
   *
   * @param image the page or a part of it
   * @param factor the new size, 1 for the same
   * @return the changed image
   */
  static BufferedImage scaled(BufferedImage image, double factor) {
    return drawn(
        image, AffineTransform.getScaleInstance(factor, factor), BufferedImage.TYPE_INT_RGB);
  }

  /**
   * Draws the image on white paper.
   *
   * @param image the page or a part of it
   * @param change how it is turned or resized
   * @param type the colours, a type of {@link BufferedImage}
   * @return the paper
   */
  private static BufferedImage drawn(BufferedImage image, AffineTransform change, int type) {
    BufferedImage paper = new BufferedImage(image.getWidth(), image.getHeight(), type);
    Graphics2D graphics = paper.createGraphics();
    graphics.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    graphics.setColor(Color.WHITE);
    graphics.fillRect(0, 0, paper.getWidth(), paper.getHeight());
    graphics.drawImage(image, change, null);
    graphics.dispose();
    return paper;
  }

  /**
   * Finds and decodes the QR code.
   *
   * @param image the page or a part of it
   * @return the code
   * @throws ReaderException if there is no readable QR code
   */
  private static Result decode(BufferedImage image) throws ReaderException {
    int width = image.getWidth();
    int height = image.getHeight();
    int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
    return new QRCodeReader()
        .decode(
            new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(width, height, pixels))),
            Map.of(DecodeHintType.TRY_HARDER, true));
  }
}

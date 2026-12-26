package de.vera.next.mandate.internal;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

/**
 * Checks an uploaded photo and writes it anew (spec 010 FR-020, research R4, threats T-P2 to T-P4).
 *
 * <p>Only JPEG and PNG are read, recognized by their signature and not by name or declared type.
 * The size in pixels is read before the image is decoded, so a small file cannot claim a huge
 * image. The pixels are written anew as JPEG without any metadata, so location, device and any
 * embedded data are dropped. The EXIF orientation of a JPEG is applied first.
 */
public final class PhotoProcessing {

  /** Largest upload in bytes (FR-020). */
  public static final int MAX_BYTES = 10 * 1024 * 1024;

  /** Largest number of pixels of an upload (FR-020). */
  static final long MAX_PIXELS = 40_000_000L;

  /** Longest side of the stored image (FR-020). */
  static final int IMAGE_SIDE = 2000;

  /** Longest side of a stored letter: A4 with 300 dpi stays readable (030 FR-012). */
  static final int LETTER_SIDE = 3500;

  /** Longest side of the thumbnail. */
  static final int THUMBNAIL_SIDE = 320;

  /** EXIF orientation: mirrored left to right. */
  private static final int MIRROR_HORIZONTAL = 2;

  /** EXIF orientation: turned by 180 degrees. */
  private static final int ROTATE_180 = 3;

  /** EXIF orientation: mirrored top to bottom. */
  private static final int MIRROR_VERTICAL = 4;

  /** EXIF orientation: mirrored along the main diagonal; from here width and height swap. */
  private static final int TRANSPOSE = 5;

  /** EXIF orientation: to be turned clockwise by 90 degrees. */
  private static final int ROTATE_90 = 6;

  /** EXIF orientation: mirrored along the other diagonal. */
  private static final int TRANSVERSE = 7;

  /** JPEG quality of the stored images. */
  private static final float QUALITY = 0.85f;

  /** Signature of a JPEG. */
  private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

  /** Signature of a PNG. */
  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

  /** Utility class. */
  private PhotoProcessing() {}

  /**
   * Checks and writes a photo anew.
   *
   * @param upload the uploaded bytes
   * @return the image and thumbnail as JPEG without metadata
   * @throws PhotoRejectedException with the reason if the upload is not accepted
   */
  public static Processed process(byte[] upload) {
    BufferedImage image = readable(upload, IMAGE_SIDE);
    BufferedImage thumbnail = scale(image, THUMBNAIL_SIDE);
    return new Processed(jpeg(image), jpeg(thumbnail), image.getWidth(), image.getHeight());
  }

  /**
   * Checks and writes the image of a letter anew, without thumbnail (030 FR-012).
   *
   * @param upload the uploaded bytes
   * @return the image as JPEG without metadata, longest side at most 3,500 pixels
   * @throws PhotoRejectedException with the reason if the upload is not accepted
   */
  static byte[] letter(byte[] upload) {
    return jpeg(readable(upload, LETTER_SIDE));
  }

  /**
   * Checks and decodes an upload.
   *
   * @param upload the uploaded bytes
   * @param side the longest side of the result
   * @return the upright image without metadata
   * @throws PhotoRejectedException with the reason if the upload is not accepted
   */
  private static BufferedImage readable(byte[] upload, int side) {
    if (upload.length == 0 || upload.length > MAX_BYTES) {
      throw new PhotoRejectedException("SIZE");
    }
    String format = format(upload);
    BufferedImage decoded = decode(upload, format);
    int orientation = "jpeg".equals(format) ? ExifOrientation.of(upload) : ExifOrientation.UPRIGHT;
    return scale(orient(toRgb(decoded), orientation), side);
  }

  /**
   * Recognizes the format by its signature.
   *
   * @param upload the bytes
   * @return {@code jpeg} or {@code png}
   * @throws PhotoRejectedException {@code FORMAT} otherwise
   */
  private static String format(byte[] upload) {
    if (startsWith(upload, JPEG)) {
      return "jpeg";
    }
    if (startsWith(upload, PNG)) {
      return "png";
    }
    throw new PhotoRejectedException("FORMAT");
  }

  /**
   * Whether the bytes start with the signature.
   *
   * @param bytes the bytes
   * @param signature the signature
   * @return true if so
   */
  private static boolean startsWith(byte[] bytes, byte[] signature) {
    if (bytes.length < signature.length) {
      return false;
    }
    for (int i = 0; i < signature.length; i++) {
      if (bytes[i] != signature[i]) {
        return false;
      }
    }
    return true;
  }

  /**
   * Decodes the image after checking its size in pixels; metadata is ignored.
   *
   * @param upload the bytes
   * @param format the recognized format
   * @return the decoded image
   * @throws PhotoRejectedException {@code DIMENSIONS} or {@code UNREADABLE}
   */
  private static BufferedImage decode(byte[] upload, String format) {
    Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(format);
    if (!readers.hasNext()) {
      throw new PhotoRejectedException("FORMAT");
    }
    ImageReader reader = readers.next();
    try (ImageInputStream input =
        ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
      reader.setInput(input, true, true);
      long width = reader.getWidth(0);
      long height = reader.getHeight(0);
      if (width < 1 || height < 1 || width * height > MAX_PIXELS) {
        throw new PhotoRejectedException("DIMENSIONS");
      }
      return reader.read(0);
    } catch (IOException | RuntimeException unreadable) {
      if (unreadable instanceof PhotoRejectedException rejected) {
        throw rejected;
      }
      throw new PhotoRejectedException("UNREADABLE");
    } finally {
      reader.dispose();
    }
  }

  /**
   * Draws the image on white without transparency.
   *
   * @param source the decoded image
   * @return an RGB image
   */
  private static BufferedImage toRgb(BufferedImage source) {
    BufferedImage rgb =
        new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
    Graphics2D g = rgb.createGraphics();
    try {
      g.setColor(Color.WHITE);
      g.fillRect(0, 0, source.getWidth(), source.getHeight());
      g.drawImage(source, 0, 0, null);
    } finally {
      g.dispose();
    }
    return rgb;
  }

  /**
   * Applies an EXIF orientation (1 to 8).
   *
   * @param source the image as stored
   * @param orientation the EXIF value; other values leave the image unchanged
   * @return the upright image
   */
  static BufferedImage orient(BufferedImage source, int orientation) {
    if (orientation <= ExifOrientation.UPRIGHT || orientation > ExifOrientation.MAX_ORIENTATION) {
      return source;
    }
    int w = source.getWidth();
    int h = source.getHeight();
    boolean swap = orientation >= TRANSPOSE;
    AffineTransform t = new AffineTransform();
    switch (orientation) {
      case MIRROR_HORIZONTAL -> t.scale(-1, 1);
      case ROTATE_180 -> t.rotate(Math.PI);
      case MIRROR_VERTICAL -> t.scale(1, -1);
      case TRANSPOSE -> {
        t.rotate(Math.PI / 2);
        t.scale(1, -1);
      }
      case ROTATE_90 -> t.rotate(Math.PI / 2);
      case TRANSVERSE -> {
        t.rotate(-Math.PI / 2);
        t.scale(1, -1);
      }
      default -> t.rotate(-Math.PI / 2);
    }
    java.awt.geom.Rectangle2D bounds =
        t.createTransformedShape(new java.awt.Rectangle(0, 0, w, h)).getBounds2D();
    AffineTransform shift = AffineTransform.getTranslateInstance(-bounds.getX(), -bounds.getY());
    shift.concatenate(t);
    BufferedImage target =
        new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = target.createGraphics();
    try {
      g.drawImage(source, shift, null);
    } finally {
      g.dispose();
    }
    return target;
  }

  /**
   * Scales the image so that its longest side is at most the limit.
   *
   * @param source the image
   * @param side the longest side
   * @return the scaled image, or the image itself if it is small enough
   */
  private static BufferedImage scale(BufferedImage source, int side) {
    int w = source.getWidth();
    int h = source.getHeight();
    if (Math.max(w, h) <= side) {
      return source;
    }
    BufferedImage current = source;
    // Halve in steps for an even result, then scale to the exact size.
    while (Math.max(current.getWidth(), current.getHeight()) / 2 >= side) {
      current = draw(current, current.getWidth() / 2, current.getHeight() / 2);
    }
    double factor = (double) side / Math.max(current.getWidth(), current.getHeight());
    int targetW = Math.max(1, (int) Math.round(current.getWidth() * factor));
    int targetH = Math.max(1, (int) Math.round(current.getHeight() * factor));
    return draw(current, targetW, targetH);
  }

  /**
   * Draws the image in another size.
   *
   * @param source the image
   * @param width the width
   * @param height the height
   * @return the drawn image
   */
  private static BufferedImage draw(BufferedImage source, int width, int height) {
    BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = target.createGraphics();
    try {
      g.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.drawImage(source, 0, 0, width, height, null);
    } finally {
      g.dispose();
    }
    return target;
  }

  /**
   * Writes an image as JPEG without metadata.
   *
   * @param image the image
   * @return the JPEG bytes
   */
  private static byte[] jpeg(BufferedImage image) {
    ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
      writer.setOutput(output);
      ImageWriteParam param = writer.getDefaultWriteParam();
      param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
      param.setCompressionQuality(QUALITY);
      writer.write(null, new IIOImage(image, null, null), param);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } finally {
      writer.dispose();
    }
    return bytes.toByteArray();
  }

  /** A processed photo: image and thumbnail as JPEG without metadata. */
  public static final class Processed {

    private final byte[] image;
    private final byte[] thumbnail;
    private final int width;
    private final int height;

    /**
     * Creates the result.
     *
     * @param image the image, longest side at most 2000 pixels
     * @param thumbnail the thumbnail, longest side at most 320 pixels
     * @param width width of the image
     * @param height height of the image
     */
    Processed(byte[] image, byte[] thumbnail, int width, int height) {
      this.image = image.clone();
      this.thumbnail = thumbnail.clone();
      this.width = width;
      this.height = height;
    }

    /**
     * Returns the image.
     *
     * @return a copy of the JPEG bytes
     */
    public byte[] image() {
      return image.clone();
    }

    /**
     * Returns the thumbnail.
     *
     * @return a copy of the JPEG bytes
     */
    public byte[] thumbnail() {
      return thumbnail.clone();
    }

    /**
     * Returns the width of the image.
     *
     * @return pixels
     */
    public int width() {
      return width;
    }

    /**
     * Returns the height of the image.
     *
     * @return pixels
     */
    public int height() {
      return height;
    }
  }

  /** An upload that is not accepted, with the reason as code. */
  public static final class PhotoRejectedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** The reason: {@code SIZE}, {@code FORMAT}, {@code DIMENSIONS} or {@code UNREADABLE}. */
    private final String code;

    /**
     * Creates the exception.
     *
     * @param code the reason
     */
    PhotoRejectedException(String code) {
      super("Photo rejected: " + code);
      this.code = code;
    }

    /**
     * Returns the reason.
     *
     * @return the code
     */
    public String code() {
      return code;
    }
  }
}

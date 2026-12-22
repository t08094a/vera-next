package de.vera.next.organisation.internal.logo;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * Checks a PNG and writes it anew (022 FR-002, FR-006, research R3, threats T-L4, T-L5).
 *
 * <p>The size in pixels is read from the header before the image is decoded, so a small file cannot
 * claim a huge image. The pixels are written anew as PNG with transparency but without text,
 * metadata or other additional chunks; only the new image is stored and delivered.
 */
final class PngLogoCheck {

  /** Signature of a PNG. */
  static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

  /** Utility class. */
  private PngLogoCheck() {}

  /**
   * Whether the bytes start with the PNG signature.
   *
   * @param bytes the bytes
   * @return {@code true} for a PNG by content
   */
  static boolean isPng(byte[] bytes) {
    if (bytes.length < SIGNATURE.length) {
      return false;
    }
    for (int i = 0; i < SIGNATURE.length; i++) {
      if (bytes[i] != SIGNATURE[i]) {
        return false;
      }
    }
    return true;
  }

  /**
   * Checks the PNG and writes it anew.
   *
   * @param upload the bytes, starting with the signature
   * @return the new PNG with its size
   * @throws LogoRejectedException {@code UNREADABLE} if damaged or outside 16 to 5,000 pixels
   */
  static CheckedImage check(byte[] upload) {
    BufferedImage image = decode(upload);
    byte[] written = write(image);
    return new CheckedImage(written, image.getWidth(), image.getHeight());
  }

  /**
   * Decodes the image after checking its size in pixels.
   *
   * @param upload the bytes
   * @return the image
   */
  private static BufferedImage decode(byte[] upload) {
    Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
    if (!readers.hasNext()) {
      throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
    }
    ImageReader reader = readers.next();
    try (ImageInputStream input =
        ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
      reader.setInput(input, true, true);
      LogoLimits.requireSides(reader.getWidth(0), reader.getHeight(0));
      BufferedImage image = reader.read(0);
      if (image == null) {
        throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
      }
      return image;
    } catch (IOException | RuntimeException damaged) {
      if (damaged instanceof LogoRejectedException rejected) {
        throw rejected;
      }
      throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
    } finally {
      reader.dispose();
    }
  }

  /**
   * Writes the pixels as PNG without additional chunks.
   *
   * @param image the image
   * @return the PNG
   */
  private static byte[] write(BufferedImage image) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      if (!ImageIO.write(image, "png", out)) {
        throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
      }
    } catch (IOException failure) {
      throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
    }
    return out.toByteArray();
  }
}

package de.vera.next.organisation.internal.logo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;

/** Test files of feature 022: generated PNG images and the SVG files under {@code logos/}. */
public final class TestLogos {

  /** Utility class. */
  private TestLogos() {}

  /**
   * A PNG with transparency.
   *
   * @param width the width
   * @param height the height
   * @return the PNG
   */
  public static byte[] png(int width, int height) {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    Graphics2D graphics = image.createGraphics();
    graphics.setColor(new Color(0x1a, 0x5f, 0x8a));
    graphics.fillOval(0, 0, width, height);
    graphics.dispose();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      ImageIO.write(image, "png", out);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return out.toByteArray();
  }

  /**
   * A PNG with a text chunk carrying the given text, after the header chunk.
   *
   * @param text the text, for example an author name
   * @return the PNG
   */
  public static byte[] pngWithText(String text) {
    byte[] png = png(64, 64);
    byte[] data = ("Author\0" + text).getBytes(StandardCharsets.ISO_8859_1);
    byte[] type = "tEXt".getBytes(StandardCharsets.US_ASCII);
    CRC32 crc = new CRC32();
    crc.update(type);
    crc.update(data);
    int afterHeader = 8 + 4 + 4 + 13 + 4;
    ByteBuffer chunk = ByteBuffer.allocate(4 + 4 + data.length + 4);
    chunk.putInt(data.length).put(type).put(data).putInt((int) crc.getValue());
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.write(png, 0, afterHeader);
    out.writeBytes(chunk.array());
    out.write(png, afterHeader, png.length - afterHeader);
    return out.toByteArray();
  }

  /**
   * A damaged PNG: the signature followed by garbage.
   *
   * @return the bytes
   */
  public static byte[] corruptPng() {
    byte[] bytes = new byte[200];
    System.arraycopy(PngLogoCheck.SIGNATURE, 0, bytes, 0, PngLogoCheck.SIGNATURE.length);
    for (int i = PngLogoCheck.SIGNATURE.length; i < bytes.length; i++) {
      bytes[i] = (byte) (i * 7);
    }
    return bytes;
  }

  /**
   * An SVG that embeds a PNG.
   *
   * @param png the embedded PNG
   * @return the SVG
   */
  public static byte[] svgWithPng(byte[] png) {
    return ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\">"
            + "<image href=\"data:image/png;base64,"
            + Base64.getEncoder().encodeToString(png)
            + "\" width=\"100\" height=\"100\"/></svg>")
        .getBytes(StandardCharsets.UTF_8);
  }

  /**
   * Reads a file under {@code logos/} of the test resources.
   *
   * @param name the file name
   * @return the bytes
   */
  public static byte[] file(String name) {
    try (InputStream in = TestLogos.class.getResourceAsStream("/logos/" + name)) {
      if (in == null) {
        throw new IllegalArgumentException("missing test file " + name);
      }
      return in.readAllBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}

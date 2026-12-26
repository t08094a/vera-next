package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Checking and writing photos anew (spec 010 FR-020, SC-004; tasks.md T016). */
class PhotoProcessingTest {

  /**
   * An image with a red left half, so the orientation can be checked.
   *
   * @param width the width
   * @param height the height
   * @return the image
   */
  static BufferedImage image(int width, int height) {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = image.createGraphics();
    g.setColor(Color.WHITE);
    g.fillRect(0, 0, width, height);
    g.setColor(Color.RED);
    g.fillRect(0, 0, width / 2, height);
    g.dispose();
    return image;
  }

  /**
   * Encodes an image.
   *
   * @param image the image
   * @param format {@code jpeg} or {@code png}
   * @return the bytes
   * @throws IOException if writing fails
   */
  static byte[] encode(BufferedImage image, String format) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(image, format, out);
    return out.toByteArray();
  }

  /**
   * Inserts an APP1 EXIF segment with orientation and a GPS marker text after the SOI marker.
   *
   * @param jpeg the JPEG
   * @param orientation the orientation
   * @return the JPEG with EXIF
   */
  static byte[] withExif(byte[] jpeg, int orientation) {
    byte[] marker = "GPS-48.3705N-10.8978E".getBytes(StandardCharsets.US_ASCII);
    // Exif\0\0, TIFF big endian, IFD0 at 8 with one entry (orientation), then the marker text.
    ByteArrayOutputStream tiff = new ByteArrayOutputStream();
    tiff.writeBytes(new byte[] {'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8});
    tiff.writeBytes(new byte[] {0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0});
    tiff.writeBytes(new byte[] {0, 0, 0, 0});
    tiff.writeBytes(marker);
    byte[] data = tiff.toByteArray();
    int length = data.length + 2;
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.write(jpeg, 0, 2);
    out.writeBytes(new byte[] {(byte) 0xFF, (byte) 0xE1, (byte) (length >> 8), (byte) length});
    out.writeBytes(data);
    out.write(jpeg, 2, jpeg.length - 2);
    return out.toByteArray();
  }

  /**
   * Decodes a JPEG.
   *
   * @param jpeg the bytes
   * @return the image
   * @throws IOException if reading fails
   */
  static BufferedImage decode(byte[] jpeg) throws IOException {
    return ImageIO.read(new ByteArrayInputStream(jpeg));
  }

  /**
   * Whether the bytes contain a text.
   *
   * @param bytes the bytes
   * @param text the text
   * @return true if found
   */
  static boolean contains(byte[] bytes, String text) {
    return new String(bytes, StandardCharsets.ISO_8859_1).contains(text);
  }

  /** Großes JPEG wird auf 2000 Pixel verkleinert, Vorschau auf 320. */
  @Test
  @DisplayName("Großes JPEG wird auf 2000 Pixel verkleinert, Vorschau auf 320")
  void scales() throws IOException {
    PhotoProcessing.Processed processed =
        PhotoProcessing.process(encode(image(4000, 3000), "jpeg"));
    assertThat(processed.width()).isEqualTo(2000);
    assertThat(processed.height()).isEqualTo(1500);
    assertThat(decode(processed.image()).getWidth()).isEqualTo(2000);
    assertThat(decode(processed.thumbnail()).getWidth()).isEqualTo(320);
  }

  /** PNG wird als JPEG gespeichert, kleine Bilder bleiben in ihrer Größe. */
  @Test
  @DisplayName("PNG wird als JPEG gespeichert, kleine Bilder bleiben in ihrer Größe")
  void png() throws IOException {
    PhotoProcessing.Processed processed = PhotoProcessing.process(encode(image(200, 100), "png"));
    byte[] image = processed.image();
    assertThat(image[0]).isEqualTo((byte) 0xFF);
    assertThat(image[1]).isEqualTo((byte) 0xD8);
    assertThat(processed.width()).isEqualTo(200);
  }

  /** EXIF wird entfernt, die Ausrichtung angewendet (SC-004). */
  @Test
  @DisplayName("EXIF wird entfernt, die Ausrichtung angewendet (SC-004)")
  void exif() throws IOException {
    byte[] upload = withExif(encode(image(400, 200), "jpeg"), 6);
    assertThat(contains(upload, "GPS-48.3705N")).isTrue();
    PhotoProcessing.Processed processed = PhotoProcessing.process(upload);
    assertThat(contains(processed.image(), "Exif")).isFalse();
    assertThat(contains(processed.image(), "GPS-48.3705N")).isFalse();
    assertThat(contains(processed.thumbnail(), "Exif")).isFalse();
    // Orientation 6: turned clockwise, the red left half is now on top.
    BufferedImage upright = decode(processed.image());
    assertThat(upright.getWidth()).isEqualTo(200);
    assertThat(upright.getHeight()).isEqualTo(400);
    assertThat(new Color(upright.getRGB(100, 50)).getRed()).isGreaterThan(200);
    assertThat(new Color(upright.getRGB(100, 50)).getGreen()).isLessThan(60);
    assertThat(new Color(upright.getRGB(100, 350)).getGreen()).isGreaterThan(200);
  }

  /** Ausrichtung 3 dreht um 180 Grad. */
  @Test
  @DisplayName("Ausrichtung 3 dreht um 180 Grad")
  void rotate180() throws IOException {
    BufferedImage turned =
        decode(PhotoProcessing.process(withExif(encode(image(400, 200), "jpeg"), 3)).image());
    assertThat(turned.getWidth()).isEqualTo(400);
    assertThat(new Color(turned.getRGB(350, 100)).getGreen()).isLessThan(60);
    assertThat(new Color(turned.getRGB(50, 100)).getGreen()).isGreaterThan(200);
  }

  /** Kein Bild, SVG, HTML und Polyglot werden abgewiesen. */
  @Test
  @DisplayName("Kein Bild, SVG, HTML und Polyglot werden abgewiesen")
  void formats() {
    assertRejected(
        "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes(StandardCharsets.UTF_8), "FORMAT");
    assertRejected("<html><script>alert(1)</script>".getBytes(StandardCharsets.UTF_8), "FORMAT");
    assertRejected("GIF89a".getBytes(StandardCharsets.US_ASCII), "FORMAT");
    assertRejected(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2, 3}, "UNREADABLE");
    assertRejected(new byte[0], "SIZE");
    assertRejected(new byte[PhotoProcessing.MAX_BYTES + 1], "SIZE");
  }

  /** Zu viele Pixel werden vor dem Dekodieren abgewiesen (Dekompressionsbombe). */
  @Test
  @DisplayName("Zu viele Pixel werden vor dem Dekodieren abgewiesen (Dekompressionsbombe)")
  void tooManyPixels() throws IOException {
    // A PNG of 1 x 1 pixel whose header claims 10000 x 10000 pixels.
    byte[] png = encode(image(1, 1), "png");
    byte[] header = {0, 0, 0x27, 0x10, 0, 0, 0x27, 0x10};
    System.arraycopy(header, 0, png, 16, 8);
    assertRejected(png, "DIMENSIONS");
  }

  /** Letters stay readable: 3,500 pixels, no metadata, upright (030 FR-012). */
  @Test
  @DisplayName("Schreiben: 3500 Pixel, ohne Metadaten, aufrecht; Fotos bleiben bei 2000")
  void letters() throws IOException {
    byte[] upload = withExif(encode(image(4000, 3000), "jpeg"), 6);

    byte[] letter = PhotoProcessing.letter(upload);

    BufferedImage stored = decode(letter);
    assertThat(stored.getHeight()).isEqualTo(3500);
    assertThat(stored.getWidth()).isEqualTo(2625);
    assertThat(contains(letter, "GPS")).isFalse();
    assertThat(contains(letter, "Exif")).isFalse();
    assertThat(PhotoProcessing.process(upload).height()).isEqualTo(2000);
    assertThatThrownBy(() -> PhotoProcessing.letter(new byte[] {1, 2, 3}))
        .isInstanceOf(PhotoProcessing.PhotoRejectedException.class);
  }

  /**
   * Asserts the rejection with the code.
   *
   * @param upload the bytes
   * @param code the expected code
   */
  private static void assertRejected(byte[] upload, String code) {
    assertThatThrownBy(() -> PhotoProcessing.process(upload))
        .isInstanceOfSatisfying(
            PhotoProcessing.PhotoRejectedException.class,
            rejected -> assertThat(rejected.code()).isEqualTo(code));
  }
}

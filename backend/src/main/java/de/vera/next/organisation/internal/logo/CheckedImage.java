package de.vera.next.organisation.internal.logo;

/** The bytes and size of an image that passed a check (022 FR-002, FR-006). */
final class CheckedImage {

  private final byte[] content;
  private final int width;
  private final int height;

  /**
   * Creates the result.
   *
   * @param content the bytes to store
   * @param width the width
   * @param height the height
   */
  CheckedImage(byte[] content, int width, int height) {
    this.content = content.clone();
    this.width = width;
    this.height = height;
  }

  /**
   * Returns a copy of the bytes.
   *
   * @return the bytes to store
   */
  byte[] content() {
    return content.clone();
  }

  /**
   * Returns the width.
   *
   * @return the width in pixels or SVG user units
   */
  int width() {
    return width;
  }

  /**
   * Returns the height.
   *
   * @return the height in pixels or SVG user units
   */
  int height() {
    return height;
  }
}

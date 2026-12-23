package de.vera.next.organisation;

import java.util.Arrays;
import java.util.Objects;

/**
 * A checked logo of the organisation (022 data-model.md: Logo). A PNG was written anew without
 * additional data, an SVG passed the positive list (022 FR-002, FR-003); both have 16 to 5,000
 * pixels per side (FR-006). The content is copied in and out, so the record cannot be changed.
 *
 * @param type PNG or SVG
 * @param content the bytes of the image
 * @param width the width in pixels or SVG user units
 * @param height the height in pixels or SVG user units
 * @param sha256 the SHA-256 of the content as lower-case hex
 */
@SuppressWarnings("ArrayRecordComponent")
public record LogoImage(Type type, byte[] content, int width, int height, String sha256) {

  /** The two accepted formats (Jochen 2026-12-22). */
  public enum Type {
    /** Portable Network Graphics, written anew. */
    PNG,
    /** Scalable Vector Graphics without text, scripts or external references. */
    SVG
  }

  /**
   * Copies the content.
   *
   * @param type PNG or SVG
   * @param content the bytes of the image
   * @param width the width
   * @param height the height
   * @param sha256 the checksum
   */
  public LogoImage {
    content = content.clone();
  }

  /**
   * Returns a copy of the content.
   *
   * @return the bytes of the image
   */
  @Override
  public byte[] content() {
    return content.clone();
  }

  /**
   * Compares type, content, size and checksum.
   *
   * @param other the other object
   * @return {@code true} for the same logo
   */
  @Override
  public boolean equals(Object other) {
    return other instanceof LogoImage that
        && type == that.type
        && width == that.width
        && height == that.height
        && sha256.equals(that.sha256)
        && Arrays.equals(content, that.content);
  }

  /**
   * Hash over type, content, size and checksum.
   *
   * @return the hash
   */
  @Override
  public int hashCode() {
    return Objects.hash(type, width, height, sha256, Arrays.hashCode(content));
  }

  /**
   * Describes the logo without its content (022 FR-011).
   *
   * @return type, size and size in bytes
   */
  @Override
  public String toString() {
    return "LogoImage[type="
        + type
        + ", width="
        + width
        + ", height="
        + height
        + ", bytes="
        + content.length
        + "]";
  }
}

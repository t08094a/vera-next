package de.vera.next.organisation.internal.logo;

import de.vera.next.organisation.LogoImage;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Entry point of the logo checks (022 FR-002, FR-003, FR-006): size first, then the type by
 * content, then the check of that type. The result is the logo as it is stored.
 */
public final class LogoChecks {

  /** Utility class. */
  private LogoChecks() {}

  /**
   * Checks an uploaded file.
   *
   * @param upload the bytes
   * @param maxBytes the maximum size in force (FR-008)
   * @return the checked logo; a PNG written anew
   * @throws LogoRejectedException with the reason
   */
  public static LogoImage check(byte[] upload, long maxBytes) {
    if (upload.length > maxBytes || upload.length > LogoLimits.MAX_BYTES) {
      throw new LogoRejectedException(LogoRejectedException.TOO_LARGE);
    }
    if (upload.length == 0) {
      throw new LogoRejectedException(LogoRejectedException.UNSUPPORTED_TYPE);
    }
    LogoImage.Type type;
    CheckedImage checked;
    if (PngLogoCheck.isPng(upload)) {
      type = LogoImage.Type.PNG;
      checked = PngLogoCheck.check(upload);
    } else if (SvgLogoCheck.looksLikeXml(upload)) {
      type = LogoImage.Type.SVG;
      checked = SvgLogoCheck.check(upload);
    } else {
      throw new LogoRejectedException(LogoRejectedException.UNSUPPORTED_TYPE);
    }
    byte[] content = checked.content();
    if (content.length > LogoLimits.MAX_BYTES) {
      // A PNG written anew can grow; it never exceeds the fixed upper limit.
      throw new LogoRejectedException(LogoRejectedException.TOO_LARGE);
    }
    return new LogoImage(type, content, checked.width(), checked.height(), sha256(content));
  }

  /**
   * The SHA-256 of the content as lower-case hex.
   *
   * @param content the bytes
   * @return the checksum
   */
  public static String sha256(byte[] content) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException("SHA-256 not available", missing);
    }
  }
}

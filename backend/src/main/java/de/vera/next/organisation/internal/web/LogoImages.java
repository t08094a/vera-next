package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.LogoImage;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.WebRequest;

/**
 * Delivers a logo only as image (022 FR-007, FR-011, research R7): the content type of the checked
 * type, no type guessing ({@code nosniff} is set by the security headers), shown inline with a
 * fixed file name, revalidated on every page view by its checksum. The content security policy of
 * the API ({@code default-src 'none'; sandbox}) applies, so an SVG opened directly runs nothing.
 */
final class LogoImages {

  /** Content type of an SVG. */
  static final MediaType SVG = MediaType.parseMediaType("image/svg+xml");

  /** Utility class. */
  private LogoImages() {}

  /**
   * The answer 304 if the browser already has the logo with this checksum; decided before the image
   * is loaded (code review 022).
   *
   * @param sha256 the checksum of the stored logo
   * @param request the request, for {@code If-None-Match}
   * @return 304, or {@code null} if the image must be sent
   */
  static @org.jspecify.annotations.Nullable ResponseEntity<byte[]> notModified(
      String sha256, WebRequest request) {
    String etag = etag(sha256);
    if (!request.checkNotModified(etag)) {
      return null;
    }
    return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_MODIFIED)
        .eTag(etag)
        .cacheControl(CacheControl.noCache())
        .build();
  }

  /**
   * The answer with the image.
   *
   * @param logo the logo
   * @return the answer
   */
  static ResponseEntity<byte[]> answer(LogoImage logo) {
    String etag = etag(logo.sha256());
    CacheControl revalidate = CacheControl.noCache();
    boolean svg = logo.type() == LogoImage.Type.SVG;
    return ResponseEntity.ok()
        .contentType(svg ? SVG : MediaType.IMAGE_PNG)
        .eTag(etag)
        .cacheControl(revalidate)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.inline().filename(svg ? "logo.svg" : "logo.png").build().toString())
        .body(logo.content());
  }

  /**
   * The entity tag of a logo.
   *
   * @param sha256 the checksum
   * @return the quoted checksum
   */
  private static String etag(String sha256) {
    return "\"" + sha256 + "\"";
  }

  /**
   * The view of a logo without image for administrators (AdminLogo).
   *
   * @param logo the logo, or {@code null}
   * @param version the version
   * @param lastChangedAt the last change, or {@code null}
   * @param lastChangedBy the user name of the last change, or {@code null}
   * @return the view
   */
  static Map<String, Object> view(
      @org.jspecify.annotations.Nullable LogoImage logo,
      long version,
      java.util.@org.jspecify.annotations.Nullable Date lastChangedAt,
      @org.jspecify.annotations.Nullable String lastChangedBy) {
    Map<String, Object> view = new java.util.LinkedHashMap<>();
    if (logo != null) {
      view.put("type", logo.type().name());
      view.put("width", logo.width());
      view.put("height", logo.height());
      view.put("bytes", logo.content().length);
      view.put("sha256", logo.sha256());
    }
    view.put("version", version);
    if (lastChangedAt != null) {
      view.put("lastChangedAt", lastChangedAt.toInstant().toString());
      view.put("lastChangedBy", lastChangedBy);
    }
    return view;
  }
}

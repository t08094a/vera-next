package de.vera.next.web.internal;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;

/**
 * Parses multipart requests only for the preview and the import of files of the old system (024
 * FR-012); every other request stays JSON only (001 FR-044) and a multipart body there is answered
 * like any other unsupported type.
 *
 * <p>The parts are held in memory: {@code spring.servlet.multipart.file-size-threshold} lies above
 * the largest request, so nothing is written to a temporary file (024 FR-004).
 */
@Component("multipartResolver")
public class LegacyMultipartResolver extends StandardServletMultipartResolver {

  /** The two paths that accept multipart, always with POST. */
  private static final Set<String> IMPORT_PATHS =
      Set.of("/api/legacy-import/preview", "/api/legacy-import");

  /**
   * Whether the request is a preview or an import of files of the old system.
   *
   * @param request the request
   * @return {@code true} for {@code POST} on one of the two paths
   */
  public static boolean isImportRequest(HttpServletRequest request) {
    return "POST".equals(request.getMethod()) && IMPORT_PATHS.contains(request.getRequestURI());
  }

  /**
   * Multipart only on the two import paths.
   *
   * @param request the request
   * @return {@code true} for a multipart request on one of the two paths
   */
  @Override
  public boolean isMultipart(HttpServletRequest request) {
    return isImportRequest(request) && super.isMultipart(request);
  }
}

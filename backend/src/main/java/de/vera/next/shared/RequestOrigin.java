package de.vera.next.shared;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Who sent the current request: user and client address, for security events (since 050 shared by
 * the modules instead of a copy in each).
 */
public final class RequestOrigin {

  /** Not instantiable; static lookups only. */
  private RequestOrigin() {}

  /**
   * Returns the logged-in user of the current request.
   *
   * @return the user, or null if nobody is logged in
   */
  public static @Nullable UserId user() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
      return user.id();
    }
    return null;
  }

  /**
   * Returns the client address as seen by the application (behind the load balancer from the
   * forwarded header, configured by the platform).
   *
   * @return the address, or null outside a request
   */
  public static @Nullable String sourceAddress() {
    RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
    if (attributes instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }
}

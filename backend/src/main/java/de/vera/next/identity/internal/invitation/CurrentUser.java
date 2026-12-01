package de.vera.next.identity.internal.invitation;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.UserId;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** The logged in user of a request; the filter chain has already checked step and role. */
public final class CurrentUser {

  /** Not instantiable; static access only. */
  private CurrentUser() {}

  /**
   * Returns the logged in user.
   *
   * @return the user ID
   * @throws AccessDeniedException if nobody is logged in (deny by default)
   */
  public static UserId id() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !authentication.isAuthenticated()
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
      throw new AccessDeniedException("Not logged in");
    }
    return user.id();
  }
}

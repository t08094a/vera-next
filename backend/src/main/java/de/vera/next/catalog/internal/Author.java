package de.vera.next.catalog.internal;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The administrator who changes the catalog. The filter chain already allows only administrators
 * with both factors on {@code /api/admin/**}; this type checks the role once more (plan T-V1).
 *
 * @param id the account ID
 * @param name the user name, stored in the history
 */
record Author(UserId id, String name) {

  /**
   * Returns the administrator of the current request.
   *
   * @return the administrator
   * @throws AccessDeniedException without account or without the role
   */
  static Author current() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)
        || authentication.getAuthorities().stream()
            .noneMatch(granted -> Authorities.ADMINISTRATOR_ROLE.equals(granted.getAuthority()))) {
      throw new AccessDeniedException("no administrator");
    }
    return new Author(user.id(), authentication.getName());
  }
}

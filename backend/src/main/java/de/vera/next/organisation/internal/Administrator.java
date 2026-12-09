package de.vera.next.organisation.internal;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The administrator of the current request. The filter chain already allowed only administrators
 * with both factors on {@code /api/admin/**} (006 FR-002); this type checks the role once more
 * (threat model T-O4) and reads who it is.
 *
 * @param id account ID
 * @param name user name, stored as author of a change
 */
public record Administrator(UserId id, String name) {

  /**
   * Returns the administrator of the current request.
   *
   * @return the administrator
   * @throws AccessDeniedException without authenticated account or without the role
   */
  public static Administrator current() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
      throw new AccessDeniedException("no account");
    }
    boolean administrator =
        authentication.getAuthorities().stream()
            .anyMatch(granted -> Authorities.ADMINISTRATOR_ROLE.equals(granted.getAuthority()));
    if (!administrator) {
      throw new AccessDeniedException("no administrator");
    }
    return new Administrator(user.id(), authentication.getName());
  }
}

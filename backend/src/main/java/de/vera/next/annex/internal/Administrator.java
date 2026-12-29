package de.vera.next.annex.internal;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** The administrator of the current request, for the texts of the annexes. */
public final class Administrator {

  /** Utility class. */
  private Administrator() {}

  /**
   * Requires the role administrator. The filter chain already allows only administrators with both
   * factors on {@code /api/admin/**}; this checks the role once more (plan T-A2).
   *
   * @return the account ID
   * @throws AccessDeniedException without account or without the role
   */
  public static UserId require() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)
        || authentication.getAuthorities().stream()
            .noneMatch(granted -> Authorities.ADMINISTRATOR_ROLE.equals(granted.getAuthority()))) {
      throw new AccessDeniedException("no administrator");
    }
    return user.id();
  }
}

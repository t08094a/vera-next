package de.vera.next.catalog.internal;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Who uses the catalog. The filter chain already checks roles and factors; this type checks them
 * once more (037 plan T-V1, 048 plan T-S1).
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

  /**
   * Returns who decides on proposals and evaluates the positions of all mandates (048 FR-005).
   *
   * @return the Geschäftsführer or administrator
   * @throws AccessDeniedException without account, role or one of the factors
   */
  static Author decider() {
    return withFactors(Set.of(Authorities.OFFICE_MANAGER_ROLE, Authorities.ADMINISTRATOR_ROLE));
  }

  /**
   * Returns the trusted person of the current request (048 FR-004).
   *
   * @return the trusted person
   * @throws AccessDeniedException without account, role or one of the factors
   */
  static Author trustedPerson() {
    return withFactors(Set.of(Authorities.TRUSTED_PERSON_ROLE));
  }

  /**
   * Returns the account of the current request if it is logged in with both factors.
   *
   * @param roles the roles, one of which it needs
   * @return the account
   * @throws AccessDeniedException without account, role or one of the factors
   */
  private static Author withFactors(Set<String> roles) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !authentication.isAuthenticated()
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
      throw new AccessDeniedException("Not logged in");
    }
    Set<String> granted =
        authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toSet());
    if (!granted.contains(Authorities.PASSWORD_FACTOR)
        || !granted.contains(Authorities.PASSKEY_FACTOR)
        || Collections.disjoint(granted, roles)) {
      throw new AccessDeniedException("Role or factor missing");
    }
    return new Author(user.id(), authentication.getName());
  }
}

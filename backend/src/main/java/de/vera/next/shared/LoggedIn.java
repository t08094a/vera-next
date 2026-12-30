package de.vera.next.shared;

import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The account of the current request, logged in with both factors. The filter chain checks roles
 * and factors already; services check them once more with this type, so they stay deny-by-default
 * even if a route is configured wrongly.
 *
 * @param id the account
 * @param name the user name
 * @param authorities the granted authorities, see {@link Authorities}
 */
public record LoggedIn(UserId id, String name, Set<String> authorities) {

  /**
   * Copies the authorities.
   *
   * @param id the account
   * @param name the user name
   * @param authorities the granted authorities
   */
  public LoggedIn {
    authorities = Set.copyOf(authorities);
  }

  /**
   * Returns the account of the current request if it has one of the roles.
   *
   * @param roles the roles as authorities, one of which is needed
   * @return the account
   * @throws AccessDeniedException without login, without one of the factors or without the roles
   */
  public static LoggedIn withOneOf(Set<String> roles) {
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
        || roles.stream().noneMatch(granted::contains)) {
      throw new AccessDeniedException("Role or factor missing");
    }
    return new LoggedIn(user.id(), authentication.getName(), granted);
  }
}

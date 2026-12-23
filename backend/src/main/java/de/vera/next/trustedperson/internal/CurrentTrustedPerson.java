package de.vera.next.trustedperson.internal;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Checks in the service that the caller is a fully logged in trusted person and returns her account
 * (023 FR-005). The filter chain checks the same; this second check keeps the details
 * deny-by-default even if a route is configured wrongly (Constitution I). The account always comes
 * from the session, never from the request.
 */
@Component
class CurrentTrustedPerson {

  /** Authorities the details need: the role and both factors. */
  private static final Set<String> REQUIRED =
      Set.of(
          Authorities.TRUSTED_PERSON_ROLE, Authorities.PASSWORD_FACTOR, Authorities.PASSKEY_FACTOR);

  /**
   * Returns the account of the logged in trusted person.
   *
   * @return the account
   * @throws AccessDeniedException if not logged in with both factors and the role
   */
  UserId account() {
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
    if (!granted.containsAll(REQUIRED)) {
      throw new AccessDeniedException("Role or factor missing");
    }
    return user.id();
  }
}

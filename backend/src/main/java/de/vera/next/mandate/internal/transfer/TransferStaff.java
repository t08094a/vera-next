package de.vera.next.mandate.internal.transfer;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Checks in the service that the caller may hand over the mandates of a locked account (049 FR-013,
 * FR-014). The filter chain checks the same; the second check keeps it deny-by-default even if a
 * route is configured wrongly.
 */
@Component
@ConditionalOnWebApplication
class TransferStaff {

  /** Both factors, needed besides a role. */
  private static final Set<String> FACTORS =
      Set.of(Authorities.PASSWORD_FACTOR, Authorities.PASSKEY_FACTOR);

  /**
   * The caller.
   *
   * @return the account of a Geschäftsführer or administrator
   * @throws AccessDeniedException without role or factor
   */
  Member current() {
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
    boolean manager = granted.contains(Authorities.OFFICE_MANAGER_ROLE);
    if (!granted.containsAll(FACTORS)
        || !(manager || granted.contains(Authorities.ADMINISTRATOR_ROLE))) {
      throw new AccessDeniedException("Role or factor missing");
    }
    return new Member(user.id(), manager);
  }

  /**
   * Somebody who acts for an absent trusted person.
   *
   * @param id the account
   * @param seesNames whether the names of the members may be shown: only to a Geschäftsführer
   */
  record Member(UserId id, boolean seesNames) {}
}

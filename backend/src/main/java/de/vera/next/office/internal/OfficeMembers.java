package de.vera.next.office.internal;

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
 * Checks in the service that the caller has a role of the office and is logged in with both factors
 * (046 FR-001, FR-002; plan T-G1). The filter chain checks the same; the second check keeps the
 * module deny-by-default even if a route is configured wrongly.
 */
@Component
@ConditionalOnWebApplication
class OfficeMembers {

  /** Both factors, needed besides a role. */
  private static final Set<String> FACTORS =
      Set.of(Authorities.PASSWORD_FACTOR, Authorities.PASSKEY_FACTOR);

  /**
   * The caller as a reader of notices.
   *
   * @return the account of a Geschäftsführer or a Schreibkraft
   * @throws AccessDeniedException without role or factor
   */
  Member reader() {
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
        || !(manager || granted.contains(Authorities.OFFICE_CLERK_ROLE))) {
      throw new AccessDeniedException("Role or factor missing");
    }
    return new Member(user.id(), manager);
  }

  /**
   * The caller as someone who processes notices.
   *
   * @return the account of a Geschäftsführer
   * @throws AccessDeniedException without role or factor
   */
  UserId manager() {
    Member member = reader();
    if (!member.manager()) {
      throw new AccessDeniedException("Only a Geschäftsführer changes notices");
    }
    return member.id();
  }

  /**
   * A logged in account of the office.
   *
   * @param id the account
   * @param manager whether it is a Geschäftsführer
   */
  record Member(UserId id, boolean manager) {}
}

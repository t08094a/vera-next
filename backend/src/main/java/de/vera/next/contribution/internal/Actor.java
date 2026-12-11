package de.vera.next.contribution.internal;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The person of the current request. The filter chain already checked the role; this type checks it
 * once more (plan T-C1) and reads who it is.
 *
 * @param id account ID
 * @param name user name, stored as author
 * @param administrator whether the account has the role administrator
 * @param directDebit whether the account has the role „Lastschrift“
 */
public record Actor(UserId id, String name, boolean administrator, boolean directDebit) {

  /**
   * Returns the person of the current request.
   *
   * @return the person
   * @throws AccessDeniedException without authenticated account
   */
  public static Actor current() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
      throw new AccessDeniedException("no account");
    }
    boolean administrator = false;
    boolean directDebit = false;
    for (GrantedAuthority granted : authentication.getAuthorities()) {
      administrator |= Authorities.ADMINISTRATOR_ROLE.equals(granted.getAuthority());
      directDebit |= Authorities.DIRECT_DEBIT_ROLE.equals(granted.getAuthority());
    }
    return new Actor(user.id(), authentication.getName(), administrator, directDebit);
  }

  /**
   * Returns the administrator of the current request.
   *
   * @return the person
   * @throws AccessDeniedException without the role administrator
   */
  public static Actor currentAdministrator() {
    Actor actor = current();
    if (!actor.administrator()) {
      throw new AccessDeniedException("no administrator");
    }
    return actor;
  }

  /**
   * Returns the holder of the role „Lastschrift“ of the current request.
   *
   * @return the person
   * @throws AccessDeniedException without the role
   */
  public static Actor currentDirectDebit() {
    Actor actor = current();
    if (!actor.directDebit()) {
      throw new AccessDeniedException("no direct debit role");
    }
    return actor;
  }
}

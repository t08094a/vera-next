package de.vera.next.retention.internal.web;

import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.UserId;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The administrator of the current request: account ID for the records and user name for the
 * display to other administrators (contracts/openapi.yaml: Hold.setBy).
 *
 * @param id the account
 * @param name the user name
 */
record Administrator(UserId id, String name) {

  /**
   * Returns the administrator of the current request.
   *
   * @return the administrator
   * @throws AccessDeniedException without an authenticated account
   */
  static Administrator current() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
      throw new AccessDeniedException("no account");
    }
    return new Administrator(user.id(), authentication.getName());
  }
}

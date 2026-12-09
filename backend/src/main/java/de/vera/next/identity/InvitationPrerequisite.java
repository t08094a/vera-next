package de.vera.next.identity;

/**
 * Precondition for creating invitation codes (006 FR-004, research R2, R8).
 *
 * <p>The module {@code identity} defines this port and does not know who answers it; the module
 * {@code organisation} implements it. Without an implementation (only in module tests of {@code
 * identity}) the precondition counts as met.
 */
public interface InvitationPrerequisite {

  /**
   * Tells whether the organisation of the instance exists.
   *
   * @return {@code true} if invitation codes may be created
   */
  boolean organisationPresent();
}

package de.vera.next.organisation;

import java.util.Optional;

/**
 * Read access to the organisation of the instance (006 contracts/modules.md). Usable without login;
 * returns only public details.
 */
public interface OrganisationDirectory {

  /**
   * Returns the current organisation.
   *
   * @return the public details, or empty if no organisation was created yet
   */
  Optional<PublicOrganisation> current();
}

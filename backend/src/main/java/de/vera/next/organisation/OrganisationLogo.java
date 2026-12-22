package de.vera.next.organisation;

import java.util.Optional;

/**
 * The logo of the insurance certificate in force (022 FR-004, FR-010), read when a version is
 * closed. The logo of the program surface is not published: only the web layer of this module
 * delivers it.
 */
public interface OrganisationLogo {

  /**
   * Returns the stored logo of the insurance certificate.
   *
   * @return the logo, or empty if none is stored
   */
  Optional<LogoImage> certificate();
}

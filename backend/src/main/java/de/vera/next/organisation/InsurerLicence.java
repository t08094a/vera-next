package de.vera.next.organisation;

import java.util.Optional;

/**
 * The licence number of the association as insurer (043 FR-020). It stands on the product
 * information sheet, as soon as administrators know and enter it.
 */
public interface InsurerLicence {

  /** Most characters of a licence number. */
  int MAX_LENGTH = 60;

  /**
   * The licence number stored today.
   *
   * @return the number, or empty if none is stored
   */
  Optional<String> number();
}

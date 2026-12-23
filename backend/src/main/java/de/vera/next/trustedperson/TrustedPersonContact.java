package de.vera.next.trustedperson;

import de.vera.next.shared.UserId;
import java.util.Optional;

/**
 * Port for the module {@code mandate} (023 FR-003, FR-007, research R4, R5): the details of the
 * responsible trusted person for the insurance certificate, and whether she may create mandates and
 * close versions. Reading through this port is not logged; it serves the person's own work.
 */
public interface TrustedPersonContact {

  /**
   * Returns what the certificate shows of a trusted person.
   *
   * @param account the account of the trusted person
   * @return name, phone, mobile and e-mail; empty while name or phone is missing or the stored
   *     details cannot be read
   */
  Optional<TrustedPersonLine> contact(UserId account);

  /**
   * Tells whether name and phone are stored and readable (023 FR-007, FR-011). A stored detail that
   * cannot be decrypted counts as incomplete and is recorded as a security event.
   *
   * @param account the account of the trusted person
   * @return whether mandates may be created and versions closed
   */
  boolean complete(UserId account);
}

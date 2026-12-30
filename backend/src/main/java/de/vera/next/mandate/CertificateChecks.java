package de.vera.next.mandate;

import java.util.Optional;

/**
 * Check of the code printed on an insurance certificate, only for the module {@code office} (047
 * FR-003, FR-009).
 *
 * <p>Reads the mandates of all trusted persons, so it hands out the main data of a version only for
 * a genuine code. The caller checks the role, limits the attempts and records the check before it
 * returns anything.
 */
public interface CertificateChecks {

  /**
   * Checks a code against the stored version.
   *
   * @param code mandate number, version and signature, as in the QR code
   * @return the main data of the version; empty if VERA did not form the code for it, and just the
   *     same if there is no such version or its mandate is deleted or restricted (004)
   * @throws de.vera.next.shared.ValidationFailedException field {@code code} with {@code
   *     INVALID_FORMAT}
   * @throws de.vera.next.shared.StateConflictException {@code CHECK_NOT_POSSIBLE} if the version
   *     cannot be decrypted
   */
  Optional<CheckedCertificate> check(String code);
}

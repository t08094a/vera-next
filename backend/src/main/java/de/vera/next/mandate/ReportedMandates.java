package de.vera.next.mandate;

import de.vera.next.shared.UserId;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Reading of closed versions for the notices to the office, for the module {@code office} (046
 * FR-009 to FR-011; research R3). The module {@code question} only checks with {@link #heads}
 * whether a trusted person refers to a mandate of her own that the office knows (050 FR-005).
 *
 * <p>Reads the mandates of all trusted persons, so it hands out fixed fields only: never positions,
 * remarks, photos or letters. Restricted, deleted and erased mandates (004) are unavailable. The
 * caller checks the role and records the read before it returns anything.
 */
public interface ReportedMandates {

  /**
   * What a list shows of closed versions.
   *
   * @param references the versions
   * @return a reading for each of them
   */
  Map<Reference, Reading<ReportedHead>> heads(Collection<Reference> references);

  /**
   * What a closed version changed.
   *
   * @param reference the version
   * @return the reading
   */
  Reading<ReportedVersion> version(Reference reference);

  /**
   * The page „Versicherungsschein“ of the document stored when the version was closed. A damaged
   * document is recorded as a security event of the reader.
   *
   * @param reference the version
   * @param reader the account that reads it
   * @return file name and page; empty if the mandate is unavailable or the version has no document
   * @throws de.vera.next.shared.StateConflictException {@code DOCUMENT_DAMAGED} if the checksum
   *     does not match
   */
  Optional<ReportedCertificate> certificate(Reference reference, UserId reader);

  /**
   * A closed version.
   *
   * @param mandateId the mandate
   * @param number the number of the version
   */
  record Reference(String mandateId, int number) {}

  /** Whether a version can be shown. */
  enum State {
    /** It can. */
    AVAILABLE,
    /** Its mandate is restricted, deleted or unknown. */
    UNAVAILABLE,
    /** It cannot be decrypted; the log names the mandate by its ID. */
    UNREADABLE
  }

  /**
   * The result of reading a version.
   *
   * @param <T> what was read
   * @param state whether it can be shown
   * @param value what was read, only if available
   */
  record Reading<T>(State state, @Nullable T value) {

    /**
     * Checks that exactly an available version has a value.
     *
     * @param state the state
     * @param value the value
     */
    public Reading {
      if ((state == State.AVAILABLE) != (value != null)) {
        throw new IllegalArgumentException("Only an available version has a value");
      }
    }
  }
}

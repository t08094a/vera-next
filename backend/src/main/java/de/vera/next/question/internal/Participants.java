package de.vera.next.question.internal;

import de.vera.next.shared.Authorities;
import de.vera.next.shared.LoggedIn;
import de.vera.next.shared.UserId;
import java.util.Set;

/**
 * Who may do what with questions, besides both factors (050 FR-008, FR-010; plan T-Q1, T-Q2). The
 * filter chain checks the same.
 */
final class Participants {

  /** Not instantiable. */
  private Participants() {}

  /**
   * The caller as somebody who asks.
   *
   * @return the account of a trusted person
   * @throws org.springframework.security.access.AccessDeniedException without role or factor
   */
  static UserId trustedPerson() {
    return LoggedIn.withOneOf(Set.of(Authorities.TRUSTED_PERSON_ROLE)).id();
  }

  /**
   * The caller as a member of the office, who reads, answers and closes all questions.
   *
   * @return the account of a Geschäftsführer or a Schreibkraft
   * @throws org.springframework.security.access.AccessDeniedException without role or factor
   */
  static UserId office() {
    return LoggedIn.withOneOf(
            Set.of(Authorities.OFFICE_MANAGER_ROLE, Authorities.OFFICE_CLERK_ROLE))
        .id();
  }
}

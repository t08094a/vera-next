package de.vera.next.trustedperson;

/**
 * The profiles for printing and PDF of the logged in trusted person (036 FR-030), for {@code
 * mandate}, which puts the pages together. Profiles contain no mandate data; reading them is not
 * recorded.
 */
public interface OutputProfiles {

  /**
   * Returns a profile of the logged in trusted person.
   *
   * @param kind the list to look in
   * @param profileId the ID of a given or own profile
   * @return the profile
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.StateConflictException {@code PROFILE_NOT_AVAILABLE} if the list
   *     has no such profile
   */
  OutputProfile require(OutputKind kind, String profileId);
}

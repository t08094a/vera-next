package de.vera.next.trustedperson.internal;

import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import de.vera.next.trustedperson.OutputKind;
import de.vera.next.trustedperson.OutputProfile;
import de.vera.next.trustedperson.OutputProfiles;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * The profiles for printing and PDF of a trusted person (036 FR-001 to FR-006, FR-030, FR-032,
 * FR-033): always of the logged in account, never of another one. Every storage counts towards the
 * limit of 60 per hour before it is processed. Changes are not recorded in the change log, because
 * profiles contain neither mandate data nor data about the person (FR-034).
 */
@Service
public class OutputProfilesService implements OutputProfiles {

  private final OutputProfilesStore store;
  private final CurrentTrustedPerson current;
  private final UsageLimiter limiter;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param store the stored profiles
   * @param current the logged in trusted person
   * @param limiter the usage limit
   * @param clock time source
   */
  OutputProfilesService(
      OutputProfilesStore store, CurrentTrustedPerson current, UsageLimiter limiter, Clock clock) {
    this.store = store;
    this.current = current;
    this.limiter = limiter;
    this.clock = clock;
  }

  /**
   * Returns the own profiles.
   *
   * @return the given and own profiles
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   */
  public OutputProfilesView profiles() {
    return OutputProfilesView.of(store.find(current.account()));
  }

  /**
   * Replaces the own profiles.
   *
   * @param input the unchecked profiles with the version read before
   * @return the stored profiles
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 60 storages in the hour
   * @throws ValidationFailedException with the field errors
   * @throws StateConflictException {@code STALE_VERSION} if changed since they were read
   */
  public OutputProfilesView change(OutputProfilesInput input) {
    UserId account = current.account();
    Long version = input.version();
    if (version == null || version < 0) {
      throw new ValidationFailedException(List.of(new FieldError("version", "REQUIRED")));
    }
    limiter.consume(account, UsageKind.OUTPUT_PROFILES_SAVE);
    // The version first: IDs of profiles removed in another window are stale, not invalid.
    OutputProfileSettings stored = store.find(account);
    if (stored.version() != version.longValue()) {
      throw new StateConflictException(TrustedPersonDetailsService.STALE_VERSION);
    }
    OutputProfileSettings checked = OutputProfilesValidation.validate(input, stored);
    if (!store.save(account, checked, clock.instant())) {
      throw new StateConflictException(TrustedPersonDetailsService.STALE_VERSION);
    }
    return OutputProfilesView.of(store.find(account));
  }

  @Override
  public OutputProfile require(OutputKind kind, String profileId) {
    return OutputProfilesView.list(kind, store.find(current.account())).profiles().stream()
        .filter(profile -> profile.id().equals(profileId))
        .findFirst()
        .map(profile -> new OutputProfile(profile.parts(), profile.blankPages()))
        .orElseThrow(() -> new StateConflictException("PROFILE_NOT_AVAILABLE"));
  }
}

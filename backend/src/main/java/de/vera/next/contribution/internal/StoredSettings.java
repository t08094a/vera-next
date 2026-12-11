package de.vera.next.contribution.internal;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * The stored settings with version and last changes (009 FR-006, FR-007).
 *
 * @param settings the settings
 * @param version the version, 0 before the first change
 * @param lastChangedAt time of the last change
 * @param lastChangedByName user name of the last change
 * @param creditorVersion counts changes of creditor ID or IBAN, 0 before the first
 * @param creditorChangedBy account ID of the last such change
 * @param creditorChangedByName user name of the last such change
 * @param creditorChangedAt time of the last such change
 * @param previousCreditor the creditor before the last such change
 */
public record StoredSettings(
    ContributionSettings settings,
    long version,
    @Nullable Instant lastChangedAt,
    @Nullable String lastChangedByName,
    long creditorVersion,
    @Nullable String creditorChangedBy,
    @Nullable String creditorChangedByName,
    @Nullable Instant creditorChangedAt,
    @Nullable Creditor previousCreditor) {

  /**
   * Returns the settings before the first change.
   *
   * @return the defaults with version 0
   */
  static StoredSettings initial() {
    return new StoredSettings(
        ContributionSettings.defaults(), 0, null, null, 0, null, null, null, null);
  }
}

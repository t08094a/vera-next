package de.vera.next.organisation.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Checks the maximum size of logos (022 FR-008, data-model.md: LogoSettings.maxBytes): 0.1 to 2.0
 * MB in steps of 0.1 MB, where 1 MB is 1,000,000 bytes.
 */
final class LogoSettingsValidation {

  /** Default: 1 MB (Jochen 2026-12-22). */
  static final long DEFAULT_MAX_BYTES = 1_000_000L;

  /** Smallest setting: 0.1 MB. */
  static final long MIN_MAX_BYTES = 100_000L;

  /** Largest setting: 2.0 MB. */
  static final long MAX_MAX_BYTES = 2_000_000L;

  /** Step: 0.1 MB. */
  static final long STEP = 100_000L;

  /** Utility class. */
  private LogoSettingsValidation() {}

  /**
   * Checks a new maximum size.
   *
   * @param maxBytes the entered value
   * @param version the version read before
   * @return the checked value
   * @throws ValidationFailedException {@code REQUIRED} or {@code OUT_OF_RANGE} at the field
   */
  static long forChange(@Nullable Long maxBytes, @Nullable Long version) {
    if (version == null || version < 0) {
      throw new ValidationFailedException(List.of(new FieldError("version", "REQUIRED")));
    }
    if (maxBytes == null) {
      throw new ValidationFailedException(List.of(new FieldError("maxBytes", "REQUIRED")));
    }
    if (maxBytes < MIN_MAX_BYTES || maxBytes > MAX_MAX_BYTES || maxBytes % STEP != 0) {
      throw new ValidationFailedException(List.of(new FieldError("maxBytes", "OUT_OF_RANGE")));
    }
    return maxBytes;
  }
}

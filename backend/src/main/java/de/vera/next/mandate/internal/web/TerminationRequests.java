package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.Termination;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Request bodies of the termination, revocation and deletion endpoints (contracts/openapi.yaml).
 */
final class TerminationRequests {

  /** Format of dates in requests; checked at the boundary before any business rule. */
  static final String ISO_DATE = "[0-9]{4}-[0-9]{2}-[0-9]{2}";

  /** Highest accepted number of a version, a technical limit. */
  private static final int MAX_VERSION_NUMBER = 100_000;

  /** Holder of the request types. */
  private TerminationRequests() {}

  /**
   * Body of {@code previewTermination}.
   *
   * @param kind the kind of termination
   * @param receivedOn the receipt as ISO date, for terminations
   * @param endsOn the day of the notice as ISO date, for exclusions
   */
  record Preview(
      @NotNull Termination.Kind kind,
      @Nullable @Pattern(regexp = ISO_DATE) String receivedOn,
      @Nullable @Pattern(regexp = ISO_DATE) String endsOn) {}

  /**
   * Body of {@code terminateMandate}; the confirmation must be given explicitly (FR-072).
   *
   * @param version the version the termination is based on
   * @param confirmed must be {@code true}
   * @param kind the kind of termination
   * @param receivedOn the receipt as ISO date, for terminations
   * @param endsOn the day of the notice as ISO date, for exclusions
   * @param archivesImmediately whether the person was warned that the mandate is archived at once
   */
  record Terminate(
      @NotNull @Min(0) Long version,
      @NotNull @AssertTrue Boolean confirmed,
      @NotNull Termination.Kind kind,
      @Nullable @Pattern(regexp = ISO_DATE) String receivedOn,
      @Nullable @Pattern(regexp = ISO_DATE) String endsOn,
      @NotNull Boolean archivesImmediately) {}

  /**
   * Body of {@code revokeTermination}. A malformed date is rejected at the boundary like in {@link
   * Terminate}; the service answers a missing or wrong one with 422 at its field (030
   * contracts/api.md).
   *
   * @param version the version the revocation is based on
   * @param receivedOn the receipt of the revocation as ISO date
   */
  record Revoke(
      @NotNull @Min(0) Long version, @Nullable @Pattern(regexp = ISO_DATE) String receivedOn) {}

  /**
   * Body of {@code removeErroneousTermination}; the confirmation must be given explicitly (030
   * FR-009).
   *
   * @param version the version the correction is based on
   * @param confirmed must be {@code true}
   */
  record Correction(@NotNull @Min(0) Long version, @NotNull @AssertTrue Boolean confirmed) {}

  /**
   * Body of {@code undoErroneousRevocation}; the confirmation must be given explicitly (030 FR-008,
   * FR-009).
   *
   * @param version the version the correction is based on
   * @param confirmed must be {@code true}
   * @param archivesImmediately whether the person was warned that the mandate is archived at once
   */
  record RevocationUndo(
      @NotNull @Min(0) Long version,
      @NotNull @AssertTrue Boolean confirmed,
      @NotNull Boolean archivesImmediately) {}

  /**
   * Body of {@code revokeDirectDebit}; the confirmation must be given explicitly (027 FR-024).
   *
   * @param version the version the revocation is based on
   * @param confirmed must be {@code true}
   * @param versionNumber the version of the change that replaced the policyholder who revokes (042
   *     FR-014); missing for the current policyholder
   */
  record DirectDebitRevocation(
      @NotNull @Min(0) Long version,
      @NotNull @AssertTrue Boolean confirmed,
      @Nullable @Min(2) @Max(MAX_VERSION_NUMBER) Integer versionNumber) {}

  /**
   * Body of {@code deleteErroneousMandate}; the confirmation must be given explicitly (FR-072).
   *
   * @param version the version the deletion is based on
   * @param confirmed must be {@code true}
   */
  record Deletion(@NotNull @Min(0) Long version, @NotNull @AssertTrue Boolean confirmed) {}

  /**
   * Body of {@code recordObjection}; the confirmation must be given explicitly (FR-072).
   *
   * @param version the version the objection is based on
   * @param confirmed must be {@code true}
   * @param receivedOn the receipt of the objection as ISO date
   */
  record Objection(
      @NotNull @Min(0) Long version,
      @NotNull @AssertTrue Boolean confirmed,
      @NotNull @Pattern(regexp = ISO_DATE) String receivedOn) {}

  /**
   * Answer of {@code previewTermination} (contracts/openapi.yaml: TerminationPreview).
   *
   * @param endsOn the end of the contract
   * @param archivesImmediately whether the mandate is archived at once
   */
  record PreviewAnswer(java.time.LocalDate endsOn, boolean archivesImmediately) {}
}

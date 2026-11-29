package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.Termination;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/** Request bodies of the termination and deletion endpoints (contracts/openapi.yaml). */
final class TerminationRequests {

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
      @NotNull Termination.Kind kind, @Nullable String receivedOn, @Nullable String endsOn) {}

  /**
   * Body of {@code terminateMandate}; the confirmation must be given explicitly (FR-072).
   *
   * @param version the version the termination is based on
   * @param confirmed must be {@code true}
   * @param kind the kind of termination
   * @param receivedOn the receipt as ISO date, for terminations
   * @param endsOn the day of the notice as ISO date, for exclusions
   */
  record Terminate(
      @NotNull @Min(0) Long version,
      @NotNull @AssertTrue Boolean confirmed,
      @NotNull Termination.Kind kind,
      @Nullable String receivedOn,
      @Nullable String endsOn) {}

  /**
   * Body of {@code revokeTermination}.
   *
   * @param version the version the revocation is based on
   */
  record Revoke(@NotNull @Min(0) Long version) {}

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
      @NotNull String receivedOn) {}

  /**
   * Answer of {@code previewTermination} (contracts/openapi.yaml: TerminationPreview).
   *
   * @param endsOn the end of the contract
   * @param archivesImmediately whether the mandate is archived at once
   */
  record PreviewAnswer(java.time.LocalDate endsOn, boolean archivesImmediately) {}
}

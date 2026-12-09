package de.vera.next.export.internal;

import org.jspecify.annotations.Nullable;

/**
 * Body of {@code requestExport} (contracts/openapi.yaml: ExportRequest). All values are still
 * unchecked; unknown fields are refused by the strict JSON settings (400).
 *
 * @param kind {@code TAX_AUDIT} or {@code FULL}
 * @param scope the scope
 * @param purposeConfirmed confirmation of the purpose, only for {@code FULL}
 */
record ExportInput(
    @Nullable String kind, @Nullable Scope scope, @Nullable Boolean purposeConfirmed) {

  /**
   * The scope (contracts/openapi.yaml: ExportScope).
   *
   * @param type {@code ALL}, {@code TRUSTED_PERSON} or {@code PERIOD}
   * @param accountId the trusted person, only for {@code TRUSTED_PERSON}
   * @param from the first day, only for {@code PERIOD}
   * @param to the last day, only for {@code PERIOD}
   */
  record Scope(
      @Nullable String type,
      @Nullable String accountId,
      @Nullable String from,
      @Nullable String to) {}
}

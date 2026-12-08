package de.vera.next.retention.internal.web;

import org.jspecify.annotations.Nullable;

/**
 * Body of {@code setDeletionHold} (contracts/openapi.yaml: HoldInput). All values are still
 * unchecked; unknown fields are refused by the strict JSON settings. {@link #toString()} names no
 * note.
 *
 * @param scope {@code INSTANCE} or {@code MANDATE}
 * @param mandateNumber the number, only for {@code MANDATE}
 * @param reasonKind {@code TAX_AUDIT}, {@code CLAIM} or {@code OTHER_LEGAL}
 * @param note the note of the administrator
 */
record HoldInput(
    @Nullable String scope,
    @Nullable Integer mandateNumber,
    @Nullable String reasonKind,
    @Nullable String note) {

  /**
   * Hides the note.
   *
   * @return the scope only
   */
  @Override
  public String toString() {
    return "HoldInput[scope=" + scope + "]";
  }
}

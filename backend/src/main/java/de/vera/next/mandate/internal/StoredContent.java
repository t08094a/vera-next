package de.vera.next.mandate.internal;

/**
 * Plaintext of the encrypted field {@code mandates.content}: the content and the totals kept by the
 * system (data-model.md: MandateContent.totalSumNew, MandateContent.totalSumPrevious).
 *
 * @param content the checked content
 * @param totals the totals
 */
public record StoredContent(MandateContent content, TotalSums totals) {

  /**
   * Returns this content with the sums 1 to 4 computed from its positions and the totals that
   * follow (spec 017 FR-006, research R2): a sum without positions is 0.00, and if the total
   * changes, the computed total becomes the new one and the stored one the previous one (001
   * FR-019). Content whose sums already follow its positions comes back equal. Has no side effects;
   * nothing is stored.
   *
   * @return the content as it is shown, changed and exported
   */
  public StoredContent withSumsFromPositions() {
    MandateContent computed = content.withPositions(content.positions());
    return new StoredContent(computed, totals.afterChange(computed.insuredSums()));
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "StoredContent[redacted]";
  }
}

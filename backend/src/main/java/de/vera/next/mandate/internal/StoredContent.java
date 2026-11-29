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
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "StoredContent[redacted]";
  }
}

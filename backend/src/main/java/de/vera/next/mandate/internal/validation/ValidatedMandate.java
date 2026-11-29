package de.vera.next.mandate.internal.validation;

import de.vera.next.mandate.internal.MandateContent;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Result of a successful check of a {@code MandateInput}.
 *
 * @param content the checked content
 * @param documentsHandedOverOn the handover date (data-model.md: mandates.documentsHandedOverOn),
 *     kept outside the encrypted content because it decides deadlines
 */
public record ValidatedMandate(MandateContent content, @Nullable LocalDate documentsHandedOverOn) {

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "ValidatedMandate[redacted]";
  }
}

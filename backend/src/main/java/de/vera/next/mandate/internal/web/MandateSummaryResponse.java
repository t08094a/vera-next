package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.Termination;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * One line of the mandate list (contracts/openapi.yaml: MandateSummary; FR-023).
 *
 * <p>Deliberately without bank account and contact data; {@link #toString()} names no values.
 *
 * @param id public ID
 * @param mandateNumber the mandate number
 * @param policyholderName name of the policyholder
 * @param city city of the address
 * @param validFrom start of the insurance
 * @param status the effective status
 * @param terminationEndsOn end of the contract, if terminated
 * @param terminationKind kind of the termination, if terminated
 */
public record MandateSummaryResponse(
    String id,
    int mandateNumber,
    String policyholderName,
    String city,
    LocalDate validFrom,
    String status,
    @Nullable LocalDate terminationEndsOn,
    @Nullable String terminationKind) {

  /**
   * Builds the line.
   *
   * @param view the decrypted mandate
   * @return the line
   */
  static MandateSummaryResponse of(MandateView view) {
    Termination termination = view.document().termination();
    return new MandateSummaryResponse(
        view.document().id(),
        view.document().mandateNumber(),
        view.stored().content().policyholder().displayName(),
        view.stored().content().address().city(),
        view.stored().content().validFrom(),
        view.status().name(),
        termination == null ? null : termination.endsOn(),
        termination == null ? null : termination.kind().name());
  }

  /**
   * Names the mandate without content.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "MandateSummaryResponse[id=" + id + "]";
  }
}

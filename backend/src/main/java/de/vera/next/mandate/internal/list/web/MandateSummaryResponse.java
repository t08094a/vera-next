package de.vera.next.mandate.internal.list.web;

import de.vera.next.mandate.internal.ListEntry;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Termination;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * One line of the mandate list (contracts/openapi.yaml: MandateSummary; 001 FR-023, 028 FR-009).
 *
 * <p>Deliberately without bank account, contact data, street and notes; {@link #toString()} names
 * no values.
 *
 * @param id public ID
 * @param mandateNumber the mandate number
 * @param policyholderName name of the policyholder as shown
 * @param postalCode postal code of the address
 * @param city city of the address
 * @param validFrom start of the insurance
 * @param totalSum total of the insured sums in the state of the mandate page
 * @param draft whether that state is an open version
 * @param updatedAt time of the last change
 * @param status the effective status
 * @param terminationEndsOn end of the contract, if terminated
 * @param terminationKind kind of the termination, if terminated
 */
record MandateSummaryResponse(
    String id,
    int mandateNumber,
    String policyholderName,
    String postalCode,
    String city,
    LocalDate validFrom,
    String totalSum,
    boolean draft,
    Instant updatedAt,
    String status,
    @Nullable LocalDate terminationEndsOn,
    @Nullable String terminationKind) {

  /**
   * Builds the line.
   *
   * @param entry the entry of the list
   * @return the line
   */
  static MandateSummaryResponse of(ListEntry entry) {
    Termination termination = entry.termination();
    return new MandateSummaryResponse(
        entry.id(),
        entry.mandateNumber(),
        entry.policyholderName(),
        entry.postalCode(),
        entry.city(),
        entry.validFrom(),
        MandateContent.plain(entry.totalSum()),
        entry.draft(),
        entry.updatedAt(),
        entry.status().name(),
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

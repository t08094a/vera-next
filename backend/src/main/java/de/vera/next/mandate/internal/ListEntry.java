package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * The values of a mandate that the list shows, filters and sorts by (028 FR-001, FR-009;
 * data-model.md: MandateSummary). Deliberately without bank account, contact data, street and
 * notes.
 *
 * @param id the public ID
 * @param mandateNumber the mandate number
 * @param company company of the policyholder, if any
 * @param firstName first name of the policyholder, if any
 * @param lastName last name of the policyholder, if any
 * @param postalCode postal code of the address
 * @param city city of the address
 * @param validFrom start of the insurance
 * @param totalSum total of the insured sums in the state of the mandate page
 * @param draft whether that state is an open version (FR-010)
 * @param updatedAt time of the last change
 * @param status the effective status
 * @param termination the termination, if any
 */
public record ListEntry(
    String id,
    int mandateNumber,
    @Nullable String company,
    @Nullable String firstName,
    @Nullable String lastName,
    String postalCode,
    String city,
    LocalDate validFrom,
    BigDecimal totalSum,
    boolean draft,
    Instant updatedAt,
    MandateStatus status,
    @Nullable Termination termination) {

  /**
   * Takes the shown values of a decrypted mandate.
   *
   * @param mandate the stored mandate
   * @param stored its decrypted content
   * @param now the current time
   * @return the entry
   */
  static ListEntry of(MandateDocument mandate, StoredContent stored, Instant now) {
    MandateContent content = stored.content();
    return new ListEntry(
        mandate.id(),
        mandate.mandateNumber(),
        content.policyholder().company(),
        content.policyholder().firstName(),
        content.policyholder().lastName(),
        content.address().postalCode(),
        content.address().city(),
        content.validFrom(),
        stored.totals().totalSumNew(),
        mandate.openVersion() != null,
        mandate.updatedAt(),
        EffectiveStatus.of(mandate, now),
        mandate.termination());
  }

  /**
   * The name as shown everywhere (028 FR-023).
   *
   * @return the name of the policyholder
   */
  public String policyholderName() {
    return MandateContent.Policyholder.displayName(company, firstName, lastName);
  }

  /**
   * Names the mandate without content.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "ListEntry[id=" + id + "]";
  }
}

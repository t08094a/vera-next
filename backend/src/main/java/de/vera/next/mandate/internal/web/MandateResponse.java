package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MandateContent.Contact;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.ContactInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * A complete own mandate (contracts/openapi.yaml: Mandate).
 *
 * <p>The content has the shape of the input, so the form can show it unchanged. Amounts and totals
 * are decimal texts with two places. {@link #toString()} names no values (research R11).
 *
 * @param id public ID
 * @param mandateNumber the mandate number
 * @param status the effective status
 * @param termination the termination, if any
 * @param deletableUntil end of the deletion as mistaken creation, while possible
 * @param objectionPossibleUntil last day of an objection, while possible
 * @param documentsHandoverEditable whether the handover date may still be recorded
 * @param retentionReduced whether the values without retention duty are deleted (spec 004 FR-003);
 *     they are missing then
 * @param version the version for the optimistic lock
 * @param content the content
 * @param totalSumNew total of the insured sums
 * @param totalSumPrevious previous total
 */
public record MandateResponse(
    String id,
    int mandateNumber,
    String status,
    @Nullable TerminationResponse termination,
    @Nullable Instant deletableUntil,
    @Nullable LocalDate objectionPossibleUntil,
    boolean documentsHandoverEditable,
    boolean retentionReduced,
    long version,
    MandateInput content,
    String totalSumNew,
    String totalSumPrevious) {

  /**
   * Builds the answer.
   *
   * @param view the decrypted mandate
   * @return the answer
   */
  static MandateResponse of(MandateView view) {
    MandateContent content = view.stored().content();
    return new MandateResponse(
        view.document().id(),
        view.document().mandateNumber(),
        view.status().name(),
        TerminationResponse.of(view.document().termination()),
        view.deletableUntil(),
        view.objectionPossibleUntil(),
        view.documentsHandoverEditable(),
        view.document().retention() != null && view.document().retention().reducedAt() != null,
        view.document().version(),
        input(content, view.document().documentsHandedOverOn()),
        MandateContent.plain(view.stored().totals().totalSumNew()),
        MandateContent.plain(view.stored().totals().totalSumPrevious()));
  }

  /**
   * Converts the content into the shape of the input.
   *
   * @param content the content
   * @param documentsHandedOverOn the handover date
   * @return the content as input
   */
  private static MandateInput input(
      MandateContent content, @Nullable LocalDate documentsHandedOverOn) {
    Contact contact = content.policyholder().contact();
    MandateContent.BankAccount bank = content.bankAccount();
    InsuredSums sums = content.insuredSums();
    return new MandateInput(
        new PolicyholderInput(
            content.policyholder().name(),
            contact == null
                ? null
                : new ContactInput(contact.phone(), contact.mobile(), contact.email())),
        new AddressInput(
            content.address().street(),
            content.address().houseNumber(),
            content.address().postalCode(),
            content.address().city()),
        content.directDebit(),
        bank == null ? null : new BankAccountInput(bank.accountHolder(), bank.iban()),
        content.validFrom().toString(),
        content.memberSince() == null ? null : content.memberSince().toString(),
        documentsHandedOverOn == null ? null : documentsHandedOverOn.toString(),
        content.publicNote(),
        content.internalNote(),
        content.vatDeductible(),
        new InsuredSumsInput(
            MandateContent.plain(sums.harvestValue()),
            MandateContent.plain(sums.deadStock()),
            MandateContent.plain(sums.deadStockCommercial()),
            MandateContent.plain(sums.deadStockSingleItems()),
            MandateContent.plain(sums.livestock()),
            MandateContent.plain(sums.householdContents()),
            MandateContent.plain(sums.precautionaryCover()),
            MandateContent.plain(sums.fireBrigadeCosts()),
            MandateContent.plain(sums.clearanceAndSalvageCosts())));
  }

  /**
   * Names the mandate without content.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "MandateResponse[id=" + id + "]";
  }
}

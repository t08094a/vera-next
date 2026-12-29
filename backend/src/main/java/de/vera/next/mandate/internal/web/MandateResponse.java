package de.vera.next.mandate.internal.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import de.vera.next.banking.Bank;
import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.AcquirerTerminations;
import de.vera.next.mandate.internal.LetterRules;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MandateContent.Contact;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.mandate.internal.MandateVersion;
import de.vera.next.mandate.internal.MandateVersions;
import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.OpenVersion;
import de.vera.next.mandate.internal.ZeroVersions;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.ContactInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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
 * @param pastTerminations earlier terminations with their end, the oldest first (030 FR-004)
 * @param revocationUndo set if the last revocation can be undone as recorded by mistake (030
 *     FR-008)
 * @param zeroVersion the version that sets the terminated mandate to 0,00 €, if any (045 FR-007)
 * @param lettersAddable whether missing letters can be added (030 FR-013, FR-014)
 * @param deletableUntil end of the deletion as mistaken creation, while possible
 * @param objectionPossibleUntil last day of an objection, while possible
 * @param documentsHandedOverOn handover of policy and statutes, stored with the closing of version
 *     1 (033 FR-006)
 * @param retentionReduced whether the values without retention duty are deleted (spec 004 FR-003);
 *     they are missing then
 * @param version the version for the optimistic lock
 * @param content the content
 * @param totalSumNew total of the insured sums
 * @param totalSumPrevious previous total
 * @param bank the bank of a German IBAN from the bank sort code directory in use; looked up for
 *     each answer and never stored (007 FR-008); null without IBAN, for a foreign IBAN or an
 *     unknown bank code
 * @param positions the positions in display order (spec 010 FR-006)
 * @param positionGroups the position groups in display order (spec 015 FR-005, 016 FR-010)
 * @param buildings the buildings under the household contents in their order (spec 016 FR-006a)
 * @param depreciation the depreciation plans of the single items and the sums 2c and 5 on today
 *     (019 FR-010, FR-013); null without plan, then left out of the answer
 * @param openVersion the version in progress with its preview (020), if any
 * @param lastVersion the last closed version (020), if any
 * @param policyholderChanges the changes of the policyholder, oldest first (042)
 * @param acquirerTerminationUntil last day on which a termination by the acquirer of the farm can
 *     be received (042 FR-011); missing if the last change was no transfer of the farm
 * @param letterheadIncomplete only with open version: the letterhead still lacks its main parts
 *     (021), otherwise missing
 */
public record MandateResponse(
    String id,
    int mandateNumber,
    String status,
    @Nullable TerminationResponse termination,
    List<PastTerminationResponse> pastTerminations,
    @Nullable RevocationUndoResponse revocationUndo,
    @JsonInclude(JsonInclude.Include.NON_NULL) ZeroVersions.@Nullable Zeroed zeroVersion,
    boolean lettersAddable,
    @Nullable Instant deletableUntil,
    @Nullable LocalDate objectionPossibleUntil,
    @Nullable LocalDate documentsHandedOverOn,
    boolean retentionReduced,
    long version,
    MandateInput content,
    String totalSumNew,
    String totalSumPrevious,
    @Nullable BankResponse bank,
    List<PositionResponse> positions,
    List<PositionGroupResponse> positionGroups,
    List<BuildingResponse> buildings,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable DepreciationResponse depreciation,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable OpenVersionResponse openVersion,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable LastVersionResponse lastVersion,
    List<PolicyholderChangeResponse> policyholderChanges,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable LocalDate acquirerTerminationUntil,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable Boolean letterheadIncomplete) {

  /**
   * Builds the answer.
   *
   * @param view the decrypted mandate
   * @param banks the bank sort code directory in use
   * @param depreciation the computation of the depreciation plans (019)
   * @param versions the versions of the insurance certificate (020)
   * @param acquirers the period of a termination by the acquirer (042)
   * @param zeroVersions the versions of 0,00 € (045)
   * @param letterheadIncomplete whether the letterhead still lacks its main parts (021)
   * @return the answer
   */
  static MandateResponse of(
      MandateView view,
      BankDirectory banks,
      MandateDepreciation depreciation,
      MandateVersions versions,
      AcquirerTerminations acquirers,
      ZeroVersions zeroVersions,
      boolean letterheadIncomplete) {
    OpenVersion open = view.document().openVersion();
    MandateContent content = view.stored().content();
    MandateContent.BankAccount account = content.bankAccount();
    AcquirerTerminations.Period period = acquirers.period(content);
    return new MandateResponse(
        view.document().id(),
        view.document().mandateNumber(),
        view.status().name(),
        TerminationResponse.of(view),
        PastTerminationResponse.of(view),
        RevocationUndoResponse.of(view, acquirers, zeroVersions),
        zeroVersions.describe(view.document()).orElse(null),
        LetterRules.addable(view.document(), view.asOf()),
        view.deletableUntil(),
        view.objectionPossibleUntil(),
        view.document().documentsHandedOverOn(),
        view.document().retention() != null && view.document().retention().reducedAt() != null,
        view.document().version(),
        input(content),
        MandateContent.plain(view.stored().totals().totalSumNew()),
        MandateContent.plain(view.stored().totals().totalSumPrevious()),
        account == null
            ? null
            : banks.findForIban(account.iban()).map(BankResponse::of).orElse(null),
        PositionResponse.of(content.positions(), Boolean.TRUE.equals(content.vatDeductible())),
        PositionGroupResponse.of(content.groups()),
        BuildingResponse.of(content.buildings()),
        depreciation.of(content).map(DepreciationResponse::of).orElse(null),
        open == null
            ? null
            : new OpenVersionResponse(
                open.number(),
                open.startedAt(),
                open.takenOver() ? Boolean.TRUE : null,
                versions.preview(view).map(VersionSummaryResponse::of).orElse(null)),
        versions.latest(view.document()).map(LastVersionResponse::of).orElse(null),
        PolicyholderChangeResponse.of(view),
        period == null ? null : period.until(),
        (open != null && letterheadIncomplete) ? Boolean.TRUE : null);
  }

  /**
   * The version in progress (020 FR-012) with the preview of its summary (FR-011).
   *
   * @param number the number
   * @param startedAt when it was opened
   * @param takenOver true for version 1 of a mandate taken over from the old system, which closes
   *     without handover (033 FR-013); otherwise missing
   * @param preview the net changes so far
   */
  public record OpenVersionResponse(
      int number,
      Instant startedAt,
      @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable Boolean takenOver,
      @Nullable VersionSummaryResponse preview) {}

  /**
   * The last closed version (020 FR-012).
   *
   * @param number the number
   * @param validFrom from when it applies
   * @param closedAt when it was closed
   * @param kind the derived kind
   */
  public record LastVersionResponse(
      int number, LocalDate validFrom, Instant closedAt, String kind) {

    /**
     * Converts a stored version.
     *
     * @param version the version
     * @return the answer
     */
    static LastVersionResponse of(MandateVersion version) {
      return new LastVersionResponse(
          version.number(), version.validFrom(), version.closedAt(), version.kind().name());
    }
  }

  /**
   * The bank of the IBAN (007 contracts/openapi.yaml: Bank).
   *
   * @param name the short name
   * @param place the place
   * @param bic the BIC, if the directory lists one
   */
  public record BankResponse(String name, String place, @Nullable String bic) {

    /**
     * Converts a bank of the directory.
     *
     * @param bank the bank
     * @return the answer
     */
    static BankResponse of(Bank bank) {
      return new BankResponse(bank.name(), bank.place(), bank.bic());
    }
  }

  /**
   * Converts the content into the shape of the input.
   *
   * @param content the content
   * @return the content as input
   */
  static MandateInput input(MandateContent content) {
    Contact contact = content.policyholder().contact();
    MandateContent.BankAccount bank = content.bankAccount();
    InsuredSums sums = content.insuredSums();
    return new MandateInput(
        new PolicyholderInput(
            content.policyholder().company(),
            content.policyholder().firstName(),
            content.policyholder().lastName(),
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
            MandateContent.plain(sums.clearanceAndSalvageCosts())),
        content.commercialOperation());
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

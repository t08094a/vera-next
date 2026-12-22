package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.internal.LetterheadInput;
import org.jspecify.annotations.Nullable;

/**
 * Input of the sample certificate (022 contracts/api.md: LetterheadSample): the entered letterhead
 * like {@link LetterheadInput} and optionally the selected, not yet stored logo of the certificate
 * (022 FR-004). Unknown fields are refused by the JSON reader.
 *
 * @param version the version the change is based on; checked for presence only
 * @param website the web address
 * @param managerName the managing director
 * @param officeAddress the address of the office
 * @param officePhone the phone of the office
 * @param chairman the first chairman
 * @param board further members of the board
 * @param bankAccountHolder the account holder
 * @param bankIban the IBAN
 * @param bankName the bank
 * @param mutualityText the sentence on the mutual insurance
 * @param taxNoticeText the notice on § 35
 * @param receiptText the confirmation of receipt
 * @param certificateLogo the selected logo, or {@code null} for the stored one
 */
record LetterheadSampleInput(
    @Nullable Long version,
    @Nullable String website,
    @Nullable String managerName,
    @Nullable String officeAddress,
    @Nullable String officePhone,
    @Nullable String chairman,
    @Nullable String board,
    @Nullable String bankAccountHolder,
    @Nullable String bankIban,
    @Nullable String bankName,
    @Nullable String mutualityText,
    @Nullable String taxNoticeText,
    @Nullable String receiptText,
    @Nullable SelectedLogo certificateLogo) {

  /**
   * The letterhead part.
   *
   * @return the input of the letterhead
   */
  LetterheadInput letterhead() {
    return new LetterheadInput(
        version,
        website,
        managerName,
        officeAddress,
        officePhone,
        chairman,
        board,
        bankAccountHolder,
        bankIban,
        bankName,
        mutualityText,
        taxNoticeText,
        receiptText);
  }

  /**
   * A selected logo.
   *
   * @param type {@code PNG} or {@code SVG}
   * @param content the file in Base64
   */
  record SelectedLogo(@Nullable String type, @Nullable String content) {}
}

package de.vera.next.organisation.internal;

import org.jspecify.annotations.Nullable;

/**
 * Input of an administrator for the letterhead (021 contracts/api.md: LetterheadChange). Unknown
 * fields are refused by the JSON reader; the values are checked by {@link LetterheadValidation}.
 *
 * @param version the version the change is based on; 0 while the defaults apply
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
 */
public record LetterheadInput(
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
    @Nullable String receiptText) {}

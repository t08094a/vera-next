package de.vera.next.organisation;

import org.jspecify.annotations.Nullable;

/**
 * Letterhead and fixed texts of the insurance certificate (021 FR-011, FR-018), as an administrator
 * maintains them. All fields but the texts are optional; multi-line fields use {@code \n}.
 *
 * @param website the web address of the association
 * @param managerName the managing director
 * @param officeAddress the address of the office, may span lines
 * @param officePhone the phone of the office
 * @param chairman the first chairman
 * @param board further members of the board, may span lines
 * @param bankAccountHolder the account holder of the association's bank account
 * @param bankIban the IBAN of the association, without spaces
 * @param bankName the bank of the association
 * @param mutualityText the sentence on the mutual insurance
 * @param taxNoticeText the notice on § 35 of the statutes
 * @param receiptText the confirmation of receipt
 */
public record LetterheadValues(
    @Nullable String website,
    @Nullable String managerName,
    @Nullable String officeAddress,
    @Nullable String officePhone,
    @Nullable String chairman,
    @Nullable String board,
    @Nullable String bankAccountHolder,
    @Nullable String bankIban,
    @Nullable String bankName,
    String mutualityText,
    String taxNoticeText,
    String receiptText) {

  /** Default of the sentence on the mutual insurance (Jochen 2026-12-22, FR-018). */
  public static final String DEFAULT_MUTUALITY_TEXT =
      "Inhaltsversicherung auf Gegenseitigkeit – der genaue Versicherungsumfang ist aus der"
          + " aktuellen Satzung inkl. Sicherheitsvorschriften zu erfahren.";

  /** Default of the notice on § 35 (Jochen 2026-12-22, FR-018). */
  public static final String DEFAULT_TAX_NOTICE_TEXT =
      "Gemäß §35 unserer Satzungen sind die Versicherungssteuer und die Feuerschutzsteuer in den"
          + " Beiträgen und Gebühren enthalten.";

  /** Default of the confirmation of receipt (Jochen 2026-12-22, FR-018). */
  public static final String DEFAULT_RECEIPT_TEXT =
      "Ich bestätige hiermit, dass ich die aktuelle Satzung, die Sicherheitsvorschriften, die"
          + " Produktinformationen sowie das Beratungsprotokoll des Versicherungsvereins Buchheim"
          + " erhalten habe.";

  /**
   * The letterhead until an administrator changes it: empty, with the default texts.
   *
   * @return the defaults
   */
  public static LetterheadValues defaults() {
    return new LetterheadValues(
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        DEFAULT_MUTUALITY_TEXT,
        DEFAULT_TAX_NOTICE_TEXT,
        DEFAULT_RECEIPT_TEXT);
  }

  /**
   * Whether the letterhead still lacks a required part (021 FR-011): address and phone of the
   * office, manager, chairman and the bank account of the association. Web address and further
   * board members are optional. Without them no mandate can be created (FR-021).
   *
   * @return {@code true} if one of them is empty
   */
  public boolean incomplete() {
    return java.util.stream.Stream.of(
            officeAddress,
            officePhone,
            managerName,
            chairman,
            bankAccountHolder,
            bankIban,
            bankName)
        .anyMatch(java.util.Objects::isNull);
  }

  @Override
  public String toString() {
    return "LetterheadValues[redacted]";
  }
}

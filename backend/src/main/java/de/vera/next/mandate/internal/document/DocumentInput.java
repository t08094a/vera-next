package de.vera.next.mandate.internal.document;

import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.VersionKind;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.organisation.LogoImage;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Everything the insurance certificate of a version shows, as it is at closing (021 FR-002,
 * FR-012).
 *
 * @param organisationName the name of the association (006), or empty
 * @param letterhead the letterhead and texts at closing
 * @param logo the logo of the certificate at closing, or {@code null} (022 FR-010)
 * @param mandateNumber the mandate number
 * @param versionNumber the number of the version
 * @param kind the kind of the version (020 FR-009)
 * @param validFrom from when the version applies
 * @param closedAt when the version was closed, the „Stand“ of the document
 * @param content the snapshot of the version
 * @param totalSumNew the total of this version
 * @param totalSumPrevious the total of the previous version
 * @param trustedPerson name, phone, mobile and e-mail of the responsible trusted person at closing
 *     (023 FR-003)
 * @param bankName the bank of the IBAN at closing, if known
 * @param bic the BIC of the bank at closing, if known
 * @param tractorLimit the limit of „Schlepper über …“ at closing
 * @param checkLink the text of the QR code on every page (047 FR-001)
 */
public record DocumentInput(
    String organisationName,
    LetterheadValues letterhead,
    @Nullable LogoImage logo,
    int mandateNumber,
    int versionNumber,
    VersionKind kind,
    LocalDate validFrom,
    Instant closedAt,
    MandateContent content,
    BigDecimal totalSumNew,
    BigDecimal totalSumPrevious,
    TrustedPersonLine trustedPerson,
    @Nullable String bankName,
    @Nullable String bic,
    BigDecimal tractorLimit,
    String checkLink) {

  /**
   * Whether the version takes away the insurance cover that existed before (045 FR-008).
   *
   * @return true for a reduction to 0,00 €
   */
  boolean endsCover() {
    return kind == VersionKind.DECREASE && totalSumNew.signum() == 0;
  }

  /**
   * The same input without logo, for a logo that cannot be drawn (022 FR-010).
   *
   * @return the input without logo
   */
  public DocumentInput withoutLogo() {
    return new DocumentInput(
        organisationName,
        letterhead,
        null,
        mandateNumber,
        versionNumber,
        kind,
        validFrom,
        closedAt,
        content,
        totalSumNew,
        totalSumPrevious,
        trustedPerson,
        bankName,
        bic,
        tractorLimit,
        checkLink);
  }

  /**
   * Describes the input without personal data.
   *
   * @return mandate and version number
   */
  @Override
  public String toString() {
    return "DocumentInput[mandateNumber=" + mandateNumber + ", version=" + versionNumber + "]";
  }
}

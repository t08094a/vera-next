package de.vera.next.mandate.internal;

import de.vera.next.banking.Bank;
import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.document.DocumentInput;
import de.vera.next.mandate.internal.document.InsuranceDocument;
import de.vera.next.organisation.Letterhead;
import de.vera.next.organisation.LetterheadTooLongException;
import de.vera.next.organisation.LogoNotDrawableException;
import de.vera.next.organisation.OrganisationDirectory;
import de.vera.next.organisation.OrganisationLogo;
import de.vera.next.organisation.PublicOrganisation;
import de.vera.next.organisation.VersionRules;
import de.vera.next.shared.StateConflictException;
import de.vera.next.trustedperson.TrustedPersonContact;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Creates the PDF of a closed version with everything as it is at closing (021 FR-002, FR-012) and
 * reads it back with its checksum checked (FR-015).
 */
@Component
class VersionDocuments {

  /** Conflict code while name or phone of the trusted person are missing (023 FR-007). */
  static final String TRUSTED_PERSON_INCOMPLETE = "TRUSTED_PERSON_INCOMPLETE";

  private static final Logger LOG = LoggerFactory.getLogger(VersionDocuments.class);

  private final InsuranceDocument builder;
  private final ContentProtection protection;
  private final OrganisationDirectory organisation;
  private final Letterhead letterhead;
  private final TrustedPersonContact trustedPersons;
  private final BankDirectory banks;
  private final VersionRules rules;
  private final OrganisationLogo logos;
  private final CheckCodes checkCodes;

  /**
   * Creates the component.
   *
   * @param builder the creation of the PDF
   * @param protection the encryption
   * @param organisation the name of the association
   * @param letterhead the letterhead in force
   * @param trustedPersons name and phone of the trusted persons (023)
   * @param banks the bank sort code directory in use; only the web application has one
   * @param rules the limit of „Schlepper über …“
   * @param logos the logo of the certificate (022); none where the module organisation has no web
   *     layer
   * @param checkCodes signs the check code (047)
   */
  VersionDocuments(
      InsuranceDocument builder,
      ContentProtection protection,
      OrganisationDirectory organisation,
      Letterhead letterhead,
      TrustedPersonContact trustedPersons,
      ObjectProvider<BankDirectory> banks,
      VersionRules rules,
      ObjectProvider<OrganisationLogo> logos,
      CheckCodes checkCodes) {
    this.builder = builder;
    this.protection = protection;
    this.organisation = organisation;
    this.letterhead = letterhead;
    this.trustedPersons = trustedPersons;
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
    this.rules = rules;
    this.logos = logos.getIfAvailable(() -> Optional::empty);
    this.checkCodes = checkCodes;
  }

  /**
   * Creates the PDF of a version being closed and encrypts it.
   *
   * @param mandate the mandate
   * @param version the version as it will be stored
   * @param snapshot the content of the version
   * @return the document to store with the version
   * @throws StateConflictException {@code SETTINGS_INCOMPLETE} while the letterhead lacks a
   *     required part (FR-021), {@code TRUSTED_PERSON_INCOMPLETE} while name or phone of the
   *     trusted person are missing or unreadable (023 FR-007), {@code DOCUMENT_FAILED} if it cannot
   *     be created or is larger than 5 MB; nothing is stored then (FR-002)
   */
  VersionDocument create(MandateDocument mandate, MandateVersion version, StoredContent snapshot) {
    if (letterhead.current().incomplete()) {
      // A stored document never changes, so it is not created without the letterhead.
      throw new StateConflictException("SETTINGS_INCOMPLETE");
    }
    // Read once: the document never mixes two states of the details (023 Edge Cases).
    TrustedPersonLine trustedPerson =
        trustedPersons
            .contact(mandate.ownerId())
            .orElseThrow(() -> new StateConflictException(TRUSTED_PERSON_INCOMPLETE));
    byte[] pdf;
    try {
      pdf =
          createWithLogoIfPossible(
              input(mandate, version, snapshot, trustedPerson), mandate, version);
    } catch (RuntimeException failure) {
      LOG.warn(
          "version_document_failed mandate={} version={} cause={}",
          mandate.id(),
          version.number(),
          failure.getClass().getSimpleName());
      throw new StateConflictException("DOCUMENT_FAILED");
    }
    if (pdf.length > VersionDocument.MAX_SIZE) {
      LOG.warn("version_document_too_large mandate={} size={}", mandate.id(), pdf.length);
      throw new StateConflictException("DOCUMENT_FAILED");
    }
    return new VersionDocument(
        version.id(),
        mandate.id(),
        version.number(),
        protection.encryptDocument(pdf, mandate.dataKey(), mandate.id(), version.number()),
        sha256(pdf),
        pdf.length,
        version.closedAt());
  }

  /**
   * Creates the PDF. The optional logo never makes closing fail (022 FR-010, Jochen 2026-12-22): if
   * it cannot be drawn, if the head does not fit with it (two administrators may have stored logo
   * and a longer letterhead at the same time) or if the PDF would be larger than 5 MB with it, the
   * document is created without the logo.
   *
   * @param input everything the document shows
   * @param mandate the mandate, for the log
   * @param version the version, for the log
   * @return the PDF
   */
  private byte[] createWithLogoIfPossible(
      DocumentInput input, MandateDocument mandate, MandateVersion version) {
    if (input.logo() == null) {
      return builder.create(input);
    }
    String reason;
    try {
      byte[] pdf = builder.create(input);
      if (pdf.length <= VersionDocument.MAX_SIZE) {
        return pdf;
      }
      reason = "too_large";
    } catch (LogoNotDrawableException notDrawable) {
      reason = "not_drawable";
    } catch (LetterheadTooLongException tooLong) {
      reason = "head_too_long";
    }
    LOG.warn(
        "certificate_logo_skipped mandate={} version={} reason={}",
        mandate.id(),
        version.number(),
        reason);
    return builder.create(input.withoutLogo());
  }

  /**
   * Decrypts a stored PDF and compares its checksum (FR-015).
   *
   * @param mandate the mandate
   * @param document the stored document
   * @return the PDF, or empty if it is damaged or belongs to another version
   */
  Optional<byte[]> read(MandateDocument mandate, VersionDocument document) {
    try {
      byte[] pdf =
          protection.decryptDocument(
              document.content(), mandate.dataKey(), mandate.id(), document.number());
      return sha256(pdf).equals(document.sha256()) ? Optional.of(pdf) : Optional.empty();
    } catch (RuntimeException damaged) {
      return Optional.empty();
    }
  }

  /**
   * Everything the document shows, as it is now (at closing).
   *
   * @param mandate the mandate
   * @param version the version
   * @param snapshot its content
   * @param trustedPerson name, phone, mobile and e-mail of the trusted person, read once
   * @return the input
   */
  private DocumentInput input(
      MandateDocument mandate,
      MandateVersion version,
      StoredContent snapshot,
      TrustedPersonLine trustedPerson) {
    MandateContent content = snapshot.content();
    MandateContent.BankAccount account = content.bankAccount();
    Optional<Bank> bank = account == null ? Optional.empty() : banks.findForIban(account.iban());
    return new DocumentInput(
        organisation.current().map(PublicOrganisation::name).orElse(""),
        letterhead.current(),
        logos.certificate().orElse(null),
        mandate.mandateNumber(),
        version.number(),
        version.kind(),
        version.validFrom(),
        version.closedAt(),
        content,
        version.totalSumNew(),
        version.totalSumPrevious(),
        trustedPerson,
        bank.map(Bank::name).orElse(null),
        bank.map(Bank::bic).orElse(null),
        rules.tractorValueLimit(),
        checkCodes.link(CheckCodes.SignedValues.of(mandate.mandateNumber(), version, content)));
  }

  /**
   * The SHA-256 of a document as hex.
   *
   * @param pdf the document
   * @return the checksum
   */
  private static String sha256(byte[] pdf) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pdf));
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException("SHA-256 not available", missing);
    }
  }
}

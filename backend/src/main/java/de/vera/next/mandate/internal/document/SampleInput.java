package de.vera.next.mandate.internal.document;

import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VersionKind;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.organisation.LogoImage;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Invented data of the sample certificate (021 FR-020); no real person, mandate or account. The
 * IBAN is the example IBAN of the Bundesbank documentation.
 */
final class SampleInput {

  /** Invented mandate number of the sample. */
  private static final int MANDATE_NUMBER = 10001;

  /** Invented amount of the sample position. */
  private static final BigDecimal AMOUNT = new BigDecimal("25000.00");

  /** Invented limit of „Schlepper über …“ for the sample. */
  private static final BigDecimal TRACTOR_LIMIT = new BigDecimal("50000.00");

  /** Invented date for member since, valid from and the version. */
  private static final LocalDate SAMPLE_DATE = LocalDate.of(2026, 1, 1);

  /**
   * Text of the QR code of the sample: of a similar length as a real one, but no code (047 FR-005).
   */
  private static final String CHECK_LINK =
      "PROBEDOKUMENT. DIESER QR-CODE IST KEIN PRUEFCODE UND BESTEHT KEINE PRUEFUNG.";

  /** Utility class. */
  private SampleInput() {}

  /**
   * The input of a sample certificate.
   *
   * @param organisationName the name of the association
   * @param letterhead the letterhead to show
   * @param logo the logo of the certificate, or {@code null}
   * @return the input
   */
  static DocumentInput of(
      String organisationName, LetterheadValues letterhead, @Nullable LogoImage logo) {
    BigDecimal zero = BigDecimal.ZERO;
    Position position =
        new Position(
            "sample",
            PositionKind.GENERAL,
            "deadStock",
            "Beispielgerät",
            AMOUNT,
            1,
            null,
            null,
            null,
            "Probedokument, keine echten Daten",
            null,
            null,
            null,
            null,
            null,
            Instant.EPOCH,
            null);
    MandateContent content =
        new MandateContent(
                new MandateContent.Policyholder(
                    null,
                    "Erika",
                    "Mustermann (Probedokument)",
                    new MandateContent.Contact(null, null, "erika@example.org")),
                new MandateContent.Address("Musterweg", "1", "12345", "Musterstadt"),
                true,
                new MandateContent.BankAccount("Erika Mustermann", "DE02120300000000202051"),
                SAMPLE_DATE,
                SAMPLE_DATE,
                "Probedokument mit erfundenen Daten.",
                null,
                null,
                new MandateContent.InsuredSums(
                    zero, AMOUNT, zero, zero, zero, zero, zero, zero, zero))
            .withBuildings(List.of(Building.first()), List.of(), List.of(position));
    return new DocumentInput(
        organisationName,
        letterhead,
        logo,
        MANDATE_NUMBER,
        1,
        VersionKind.NEW,
        SAMPLE_DATE,
        Instant.EPOCH,
        content,
        AMOUNT,
        zero,
        new TrustedPersonLine(
            "Max Beispiel (Probedokument)", "09123 4567", "0171 1234567", "max@example.org"),
        "Beispielbank",
        null,
        TRACTOR_LIMIT,
        CHECK_LINK);
  }
}

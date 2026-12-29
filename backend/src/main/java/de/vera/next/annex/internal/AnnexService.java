package de.vera.next.annex.internal;

import de.vera.next.annex.AnnexCreditor;
import de.vera.next.annex.AnnexCreditor.Payee;
import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.AnnexSubject;
import de.vera.next.annex.Annexes;
import de.vera.next.annex.DebitAccount;
import de.vera.next.annex.internal.AnnexBody.PlainText;
import de.vera.next.annex.internal.AnnexBody.Sheet;
import de.vera.next.annex.internal.document.AnnexContent;
import de.vera.next.annex.internal.document.AnnexContent.DirectDebit;
import de.vera.next.annex.internal.document.AnnexDocument;
import de.vera.next.organisation.OrganisationDirectory;
import de.vera.next.organisation.PublicOrganisation;
import de.vera.next.shared.StateConflictException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/** Creates the annexes with the version that applies (041 FR-020, FR-021; research R3). */
@Service
class AnnexService implements Annexes {

  /** Date of a version in the time zone of the association. */
  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.of("Europe/Berlin"));

  /** The annexes a receipt lists, in this order (FR-006). */
  private static final List<AnnexKind> RECEIVED =
      List.of(
          AnnexKind.PRODUCT_INFORMATION, AnnexKind.CONSULTATION_RECORD, AnnexKind.PRIVACY_NOTICE);

  private final AnnexTextStore store;
  private final AnnexDocument document;
  private final ProductSheets sheets;
  private final OrganisationDirectory organisation;
  private final AnnexCreditor creditor;

  /**
   * Creates the service.
   *
   * @param store the texts
   * @param document the layout of the texts
   * @param sheets the layout of the product information
   * @param organisation the name of the association
   * @param creditor the payee; only the web application has one
   */
  AnnexService(
      AnnexTextStore store,
      AnnexDocument document,
      ProductSheets sheets,
      OrganisationDirectory organisation,
      ObjectProvider<AnnexCreditor> creditor) {
    this.store = store;
    this.document = document;
    this.sheets = sheets;
    this.organisation = organisation;
    this.creditor = creditor.getIfAvailable(() -> Optional::empty);
  }

  @Override
  public byte[] create(AnnexKind kind, AnnexSubject subject, Instant asOf) {
    if (kind == AnnexKind.SEPA_MANDATE) {
      throw new IllegalArgumentException("the SEPA form is always up to date");
    }
    AnnexText text = applying(kind, asOf).orElseThrow(AnnexService::textMissing);
    return switch (text.body()) {
      case Sheet sheet -> sheets.create(sheet.sheet(), edition(text));
      case PlainText plain ->
          document.create(
              new AnnexContent(
                  kind,
                  organisationName(),
                  subject,
                  edition(text),
                  plain.text(),
                  kind == AnnexKind.RECEIPT ? received(asOf) : List.of(),
                  null));
    };
  }

  @Override
  public byte[] directDebitMandate(AnnexSubject subject, DebitAccount account) {
    AnnexText text = store.latest(AnnexKind.SEPA_MANDATE).orElseThrow(AnnexService::textMissing);
    Payee payee = creditor.payee().orElseThrow(() -> new StateConflictException(CREDITOR_MISSING));
    if (!(text.body() instanceof PlainText plain)) {
      throw new IllegalStateException("only the product information has a sheet");
    }
    return document.create(
        new AnnexContent(
            AnnexKind.SEPA_MANDATE,
            organisationName(),
            subject,
            edition(text),
            plain.text(),
            List.of(),
            new DirectDebit(payee, account)));
  }

  /**
   * The version that applied at a time; the first one if there was none yet (FR-020).
   *
   * @param kind the annex
   * @param asOf the time
   * @return the version, or empty without any text
   */
  private Optional<AnnexText> applying(AnnexKind kind, Instant asOf) {
    return store.at(kind, asOf).or(() -> store.find(kind, 1));
  }

  /**
   * The annexes a receipt lists, with the versions that applied (FR-006).
   *
   * @param asOf the time
   * @return title and version of every annex that has a text
   */
  private List<String> received(Instant asOf) {
    return RECEIVED.stream()
        .flatMap(kind -> applying(kind, asOf).stream())
        .map(text -> text.title() + ", " + edition(text))
        .toList();
  }

  /**
   * Names a version.
   *
   * @param text the version
   * @return for example „Fassung 2 vom 28.12.2026“
   */
  private static String edition(AnnexText text) {
    return "Fassung " + text.number() + " vom " + DATE.format(text.publishedAt());
  }

  /**
   * The name of the association.
   *
   * @return the name
   */
  private String organisationName() {
    return organisation.current().map(PublicOrganisation::name).orElse("");
  }

  /**
   * The refusal without a text (FR-024).
   *
   * @return the exception
   */
  private static StateConflictException textMissing() {
    return new StateConflictException(ANNEX_TEXT_MISSING);
  }
}

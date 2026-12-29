package de.vera.next.annex.internal;

import de.vera.next.annex.AnnexCreditor.Payee;
import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.AnnexSubject;
import de.vera.next.annex.DebitAccount;
import de.vera.next.annex.internal.AnnexBody.PlainText;
import de.vera.next.annex.internal.AnnexBody.Sheet;
import de.vera.next.annex.internal.document.AnnexContent;
import de.vera.next.annex.internal.document.AnnexContent.DirectDebit;
import de.vera.next.annex.internal.document.AnnexDocument;
import de.vera.next.annex.internal.document.SheetDocument;
import de.vera.next.organisation.OrganisationDirectory;
import de.vera.next.organisation.PublicOrganisation;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Samples of the annexes with invented details, for an administrator who checks a text before
 * publishing it (041 FR-014). Reads no mandate and stores nothing.
 */
@Component
public class AnnexSamples {

  /** Stands in the footer instead of a version. */
  private static final String EDITION = "Probedokument";

  private static final AnnexSubject SUBJECT =
      new AnnexSubject("Erika Beispiel", "Musterweg 1", "12345 Musterstadt", 123456);

  /** Invented payee and account; creditor ID and IBAN are the published examples of the banks. */
  private static final DirectDebit DEBIT =
      new DirectDebit(
          new Payee("Zahlungsempfänger des Vereins", "DE98ZZZ09999999999"),
          new DebitAccount(
              "Erika Beispiel", "DE89370400440532013000", "Beispielbank", "BEISPIELXXX"));

  private final AnnexDocument document;
  private final ProductSheets sheets;
  private final OrganisationDirectory organisation;

  /**
   * Creates the component.
   *
   * @param document the layout of the texts
   * @param sheets the layout of the product information
   * @param organisation the name of the association
   */
  AnnexSamples(AnnexDocument document, ProductSheets sheets, OrganisationDirectory organisation) {
    this.document = document;
    this.sheets = sheets;
    this.organisation = organisation;
  }

  /**
   * Creates a sample.
   *
   * @param kind the annex
   * @param body the checked text or sheet
   * @return the PDF
   */
  public byte[] create(AnnexKind kind, AnnexBody body) {
    return switch (body) {
      case Sheet sheet -> sheets.create(sheet.sheet(), EDITION);
      case PlainText plain -> create(kind, plain.text());
    };
  }

  /**
   * Creates a sample of a text.
   *
   * @param kind the annex
   * @param text the checked text
   * @return the PDF
   */
  private byte[] create(AnnexKind kind, String text) {
    List<String> documents =
        kind == AnnexKind.RECEIPT
            ? List.of(
                SheetDocument.TITLE,
                AnnexKind.CONSULTATION_RECORD.title(),
                AnnexKind.PRIVACY_NOTICE.title())
            : List.of();
    return document.create(
        new AnnexContent(
            kind,
            organisation.current().map(PublicOrganisation::name).orElse(""),
            SUBJECT,
            EDITION,
            text,
            documents,
            kind == AnnexKind.SEPA_MANDATE ? DEBIT : null));
  }
}

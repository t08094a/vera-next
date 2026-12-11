package de.vera.next.contribution.internal;

import java.io.OutputStream;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import org.jspecify.annotations.Nullable;

/**
 * Writes a SEPA core direct debit file (009 FR-010, FR-014, FR-022; research R2).
 *
 * <p>One group header, one payment information block with sequence type RCUR and the debits in the
 * given order. The two versions differ only in the name of the BIC element ({@code BIC} or {@code
 * BICFI}). Without a BIC the agent is {@code Othr/Id = NOTPROVIDED}. Texts must already be in the
 * SEPA character set ({@link SepaText}); the writer escapes them as XML.
 */
public final class Pain008Writer {

  /** Value for an unknown BIC. */
  static final String NOT_PROVIDED = "NOTPROVIDED";

  /** Utility class. */
  private Pain008Writer() {}

  /**
   * The creditor side of the file.
   *
   * @param messageId unique message ID, at most 35 characters
   * @param createdAt time of creation
   * @param name name of the creditor, at most 70 characters
   * @param iban IBAN of the creditor
   * @param bic BIC of the creditor, or {@code null}
   * @param creditorId creditor identifier
   * @param dueDate requested collection date
   */
  public record Header(
      String messageId,
      OffsetDateTime createdAt,
      String name,
      String iban,
      @Nullable String bic,
      String creditorId,
      LocalDate dueDate) {}

  /**
   * One debit.
   *
   * @param endToEndId end-to-end ID, at most 35 characters
   * @param cents the amount in cents, positive
   * @param mandateId the mandate reference
   * @param signedOn date of signature of the mandate
   * @param debtorName name of the account holder, at most 70 characters
   * @param iban IBAN of the debtor
   * @param bic BIC of the debtor, or {@code null}
   * @param remittance unstructured remittance text, at most 140 characters
   */
  public record Debit(
      String endToEndId,
      long cents,
      String mandateId,
      LocalDate signedOn,
      String debtorName,
      String iban,
      @Nullable String bic,
      String remittance) {

    /**
     * Hides the personal values.
     *
     * @return the end-to-end ID only
     */
    @Override
    public String toString() {
      return "Debit[" + endToEndId + "]";
    }
  }

  /**
   * Writes the file.
   *
   * @param version the format version
   * @param header the creditor side
   * @param debits the debits, at least one
   * @param out the target; not closed
   * @throws XMLStreamException if writing fails
   */
  public static void write(
      FormatVersion version, Header header, List<Debit> debits, OutputStream out)
      throws XMLStreamException {
    if (debits.isEmpty()) {
      throw new IllegalArgumentException("no debits");
    }
    long total = 0;
    for (Debit debit : debits) {
      if (debit.cents() <= 0) {
        throw new IllegalArgumentException("amount must be positive");
      }
      total = Math.addExact(total, debit.cents());
    }
    String count = Integer.toString(debits.size());
    String sum = ContributionAmount.plain(total);
    XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(out, "UTF-8");
    xml.writeStartDocument("UTF-8", "1.0");
    xml.writeStartElement("Document");
    xml.writeDefaultNamespace(version.namespace());
    xml.writeStartElement("CstmrDrctDbtInitn");

    xml.writeStartElement("GrpHdr");
    text(xml, "MsgId", header.messageId());
    text(
        xml,
        "CreDtTm",
        header
            .createdAt()
            .truncatedTo(ChronoUnit.SECONDS)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
    text(xml, "NbOfTxs", count);
    text(xml, "CtrlSum", sum);
    xml.writeStartElement("InitgPty");
    text(xml, "Nm", header.name());
    xml.writeEndElement();
    xml.writeEndElement();

    xml.writeStartElement("PmtInf");
    text(xml, "PmtInfId", header.messageId() + "-1");
    text(xml, "PmtMtd", "DD");
    text(xml, "NbOfTxs", count);
    text(xml, "CtrlSum", sum);
    xml.writeStartElement("PmtTpInf");
    code(xml, "SvcLvl", "SEPA");
    code(xml, "LclInstrm", "CORE");
    text(xml, "SeqTp", "RCUR");
    xml.writeEndElement();
    text(xml, "ReqdColltnDt", header.dueDate().toString());
    xml.writeStartElement("Cdtr");
    text(xml, "Nm", header.name());
    xml.writeEndElement();
    account(xml, "CdtrAcct", header.iban());
    agent(xml, version, "CdtrAgt", header.bic());
    text(xml, "ChrgBr", "SLEV");
    xml.writeStartElement("CdtrSchmeId");
    xml.writeStartElement("Id");
    xml.writeStartElement("PrvtId");
    xml.writeStartElement("Othr");
    text(xml, "Id", header.creditorId());
    xml.writeStartElement("SchmeNm");
    text(xml, "Prtry", "SEPA");
    xml.writeEndElement();
    xml.writeEndElement();
    xml.writeEndElement();
    xml.writeEndElement();
    xml.writeEndElement();
    for (Debit debit : debits) {
      debit(xml, version, debit);
    }
    xml.writeEndElement();

    xml.writeEndElement();
    xml.writeEndElement();
    xml.writeEndDocument();
    xml.flush();
    xml.close();
  }

  /**
   * Writes one transaction.
   *
   * @param xml the writer
   * @param version the format version
   * @param debit the debit
   * @throws XMLStreamException if writing fails
   */
  private static void debit(XMLStreamWriter xml, FormatVersion version, Debit debit)
      throws XMLStreamException {
    xml.writeStartElement("DrctDbtTxInf");
    xml.writeStartElement("PmtId");
    text(xml, "EndToEndId", debit.endToEndId());
    xml.writeEndElement();
    xml.writeStartElement("InstdAmt");
    xml.writeAttribute("Ccy", "EUR");
    xml.writeCharacters(ContributionAmount.plain(debit.cents()));
    xml.writeEndElement();
    xml.writeStartElement("DrctDbtTx");
    xml.writeStartElement("MndtRltdInf");
    text(xml, "MndtId", debit.mandateId());
    text(xml, "DtOfSgntr", debit.signedOn().toString());
    xml.writeEndElement();
    xml.writeEndElement();
    agent(xml, version, "DbtrAgt", debit.bic());
    xml.writeStartElement("Dbtr");
    text(xml, "Nm", debit.debtorName());
    xml.writeEndElement();
    account(xml, "DbtrAcct", debit.iban());
    xml.writeStartElement("RmtInf");
    text(xml, "Ustrd", debit.remittance());
    xml.writeEndElement();
    xml.writeEndElement();
  }

  /**
   * Writes an account with IBAN.
   *
   * @param xml the writer
   * @param element the element name
   * @param iban the IBAN
   * @throws XMLStreamException if writing fails
   */
  private static void account(XMLStreamWriter xml, String element, String iban)
      throws XMLStreamException {
    xml.writeStartElement(element);
    xml.writeStartElement("Id");
    text(xml, "IBAN", iban);
    xml.writeEndElement();
    xml.writeEndElement();
  }

  /**
   * Writes an agent with BIC or {@code NOTPROVIDED}.
   *
   * @param xml the writer
   * @param version the format version
   * @param element the element name
   * @param bic the BIC, or {@code null}
   * @throws XMLStreamException if writing fails
   */
  private static void agent(
      XMLStreamWriter xml, FormatVersion version, String element, @Nullable String bic)
      throws XMLStreamException {
    xml.writeStartElement(element);
    xml.writeStartElement("FinInstnId");
    if (bic == null) {
      xml.writeStartElement("Othr");
      text(xml, "Id", NOT_PROVIDED);
      xml.writeEndElement();
    } else {
      text(xml, version == FormatVersion.PAIN_008_001_02 ? "BIC" : "BICFI", bic);
    }
    xml.writeEndElement();
    xml.writeEndElement();
  }

  /**
   * Writes an element with a code child.
   *
   * @param xml the writer
   * @param element the element name
   * @param value the code
   * @throws XMLStreamException if writing fails
   */
  private static void code(XMLStreamWriter xml, String element, String value)
      throws XMLStreamException {
    xml.writeStartElement(element);
    text(xml, "Cd", value);
    xml.writeEndElement();
  }

  /**
   * Writes a simple text element.
   *
   * @param xml the writer
   * @param element the element name
   * @param value the text
   * @throws XMLStreamException if writing fails
   */
  private static void text(XMLStreamWriter xml, String element, String value)
      throws XMLStreamException {
    xml.writeStartElement(element);
    xml.writeCharacters(value);
    xml.writeEndElement();
  }
}

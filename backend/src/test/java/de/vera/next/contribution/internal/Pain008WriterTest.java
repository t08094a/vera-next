package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.contribution.internal.Pain008Writer.Debit;
import de.vera.next.contribution.internal.Pain008Writer.Header;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** SEPA direct debit file (009 FR-010, FR-014, FR-022, research R2, SC-001). */
class Pain008WriterTest {

  private static final Header HEADER =
      new Header(
          "VERA-2026-ABCDEFGHIJKLMNOP",
          OffsetDateTime.of(2026, 12, 10, 9, 30, 15, 123, ZoneOffset.ofHours(1)),
          "Brandversicherung Musterdorf",
          "DE02120300000000202051",
          null,
          "DE98ZZZ09999999999",
          LocalDate.of(2026, 12, 14));

  private static final List<Debit> DEBITS =
      List.of(
          new Debit(
              "B2026-10001",
              7440,
              "10001",
              LocalDate.of(2020, 1, 1),
              "Juergen Mueller",
              "DE89370400440532013000",
              "COBADEFFXXX",
              "Beitrag 2026 Mandat 10001"),
          new Debit(
              "B2026-10002",
              3000,
              "10002",
              LocalDate.of(2024, 6, 15),
              "A & B <GbR>",
              "AT611904300234573201",
              null,
              "Beitrag 2026 Mandat 10002"));

  /**
   * Datei ist gültig gegen das Schema der Version.
   *
   * @param version the version
   * @throws Exception if writing or validating fails
   */
  @ParameterizedTest
  @EnumSource(FormatVersion.class)
  @DisplayName("Datei ist gültig gegen das Schema der Version")
  void validAgainstSchema(FormatVersion version) throws Exception {
    byte[] file = write(version, DEBITS);

    var schema =
        SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
            .newSchema(getClass().getResource("/sepa/" + version.code() + ".xsd"));
    schema.newValidator().validate(new StreamSource(new ByteArrayInputStream(file)));
  }

  /** Summen, Kennungen, Sequenztyp und Mandatsangaben stehen in der Datei. */
  @Test
  @DisplayName("Summen, Kennungen, Sequenztyp und Mandatsangaben stehen in der Datei")
  void content() throws Exception {
    String xml = new String(write(FormatVersion.PAIN_008_001_08, DEBITS), StandardCharsets.UTF_8);

    assertThat(xml)
        .contains("xmlns=\"urn:iso:std:iso:20022:tech:xsd:pain.008.001.08\"")
        .contains("<NbOfTxs>2</NbOfTxs><CtrlSum>104.40</CtrlSum>")
        .contains("<CreDtTm>2026-12-10T09:30:15+01:00</CreDtTm>")
        .contains("<SeqTp>RCUR</SeqTp>")
        .contains("<LclInstrm><Cd>CORE</Cd></LclInstrm>")
        .contains("<ReqdColltnDt>2026-12-14</ReqdColltnDt>")
        .contains("<InstdAmt Ccy=\"EUR\">74.40</InstdAmt>")
        .contains("<MndtId>10001</MndtId><DtOfSgntr>2020-01-01</DtOfSgntr>")
        .contains("<BICFI>COBADEFFXXX</BICFI>")
        .contains("<Othr><Id>NOTPROVIDED</Id></Othr>")
        .contains("A &amp; B &lt;GbR&gt;")
        .contains("<Id>DE98ZZZ09999999999</Id><SchmeNm><Prtry>SEPA</Prtry></SchmeNm>");
    assertThat(new String(write(FormatVersion.PAIN_008_001_02, DEBITS), StandardCharsets.UTF_8))
        .contains("<BIC>COBADEFFXXX</BIC>")
        .doesNotContain("BICFI");
  }

  /** ohne Lastschrift oder mit Betrag 0 entsteht keine Datei. */
  @Test
  @DisplayName("ohne Lastschrift oder mit Betrag 0 entsteht keine Datei")
  void refusesEmptyOrZero() {
    assertThatThrownBy(() -> write(FormatVersion.PAIN_008_001_08, List.of()))
        .isInstanceOf(IllegalArgumentException.class);
    Debit zero =
        new Debit(
            "B2026-1", 0, "1", LocalDate.of(2020, 1, 1), "X", "DE89370400440532013000", null, "x");
    assertThatThrownBy(() -> write(FormatVersion.PAIN_008_001_08, List.of(zero)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /**
   * Writes a file of 2026 for a fixed creditor.
   *
   * @param version the version
   * @param debits the debits
   * @return the file
   * @throws Exception if writing fails
   */
  private static byte[] write(FormatVersion version, List<Debit> debits) throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    Pain008Writer.write(version, HEADER, debits, out);
    return out.toByteArray();
  }
}

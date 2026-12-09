package de.vera.next.banking.internal;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Builds records in the layout of the Bundesbank text file for tests (007 research R4). */
public final class TestRecords {

  /** Utility class. */
  private TestRecords() {}

  /**
   * Builds one record of 168 characters.
   *
   * @param bankCode the bank code
   * @param feature the feature, 1 or 2
   * @param name the short name
   * @param place the place
   * @param bic the BIC or empty
   * @return the record
   */
  public static String record(
      String bankCode, char feature, String name, String place, String bic) {
    String record =
        bankCode
            + feature
            + pad("Langer Name " + name, 58)
            + "12345"
            + pad(place, 35)
            + pad(name, 27)
            + pad("", 5)
            + pad(bic, 11)
            + "00"
            + "000001"
            + "U"
            + "0"
            + "00000000";
    if (record.length() != 168) {
      throw new IllegalArgumentException("record too long");
    }
    return record;
  }

  /**
   * Joins records to a file with CR LF, ISO-8859-1.
   *
   * @param records the records
   * @return the bytes
   */
  public static byte[] file(List<String> records) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (String record : records) {
      out.writeBytes((record + "\r\n").getBytes(StandardCharsets.ISO_8859_1));
    }
    return out.toByteArray();
  }

  /**
   * Builds a file with the banks of the test directory and as many further banks as asked.
   *
   * @param further number of further banks with bank codes from 20000000
   * @return the bytes
   */
  public static byte[] plausibleFile(int further) {
    List<String> records = new ArrayList<>();
    records.add(record("10000000", '1', "BBk Berlin", "Berlin", "MARKDEF1100"));
    records.add(record("12030000", '1', "DKB Berlin", "Berlin", "BYLADEM1001"));
    records.add(record("37040044", '1', "Commerzbank Köln", "Köln", "COBADEFFXXX"));
    records.add(record("50010517", '1', "ING-DiBa Frankfurt", "Frankfurt am Main", "INGDDEFFXXX"));
    records.add(record("70150000", '1', "Stadtspk München", "München", "SSKMDEMMXXX"));
    records.add(record("76026000", '1', "norisbank Berlin", "Berlin", ""));
    for (int i = 0; i < further; i++) {
      records.add(
          record(Integer.toString(20_000_000 + i), '1', "Testbank " + i, "Teststadt", ""));
    }
    return file(records);
  }

  /**
   * Pads a text with spaces.
   *
   * @param text the text
   * @param length the length
   * @return the padded text
   */
  private static String pad(String text, int length) {
    return String.format("%-" + length + "s", text);
  }
}

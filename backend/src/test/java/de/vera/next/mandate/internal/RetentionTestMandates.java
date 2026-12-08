package de.vera.next.mandate.internal;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import tools.jackson.databind.json.JsonMapper;

/**
 * Encrypted test content of mandates for the tests of the retention run (feature 004): complete
 * invented content, encrypted like the application does, and change log values encrypted with the
 * data key of the mandate.
 */
public final class RetentionTestMandates {

  /** Invented telephone number, a value without retention duty. */
  public static final String PHONE = "089 4711";

  /** Invented internal note, a value without retention duty. */
  public static final String INTERNAL_NOTE = "interne Bemerkung Testhof";

  /** Invented name of the policyholder, a value with retention duty. */
  public static final String NAME = "Erika Aufbewahrung";

  /** The published example IBAN of the German banking industry. */
  public static final String IBAN = "DE89370400440532013000";

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Not instantiable. */
  private RetentionTestMandates() {}

  /**
   * A new data key and the encrypted complete content of a mandate.
   *
   * @param protector the encryption
   * @param mandateId the mandate
   * @return the fields {@code dataKey} and {@code content}
   */
  public static Document encryptedContent(DataProtector protector, String mandateId) {
    WrappedDataKey key = protector.newDataKey();
    MandateContent content = complete();
    byte[] ciphertext =
        new ContentProtection(protector)
            .encrypt(
                new StoredContent(content, TotalSums.forCreation(content.insuredSums())),
                key,
                mandateId);
    return new Document("dataKey", new Binary(key.bytes()))
        .append("content", new Binary(ciphertext));
  }

  /**
   * Decrypts the stored content of a mandate.
   *
   * @param protector the encryption
   * @param stored the stored mandate
   * @return the content
   */
  public static MandateContent decrypt(DataProtector protector, Document stored) {
    return new ContentProtection(protector).decrypt(MandateDocument.fromBson(stored)).content();
  }

  /**
   * A change log entry with values encrypted with the key of the mandate.
   *
   * @param protector the encryption
   * @param mandate the stored mandate with its data key
   * @param changes field path to old and new value
   * @return the entry
   */
  public static Document changeLogEntry(
      DataProtector protector, Document mandate, Map<String, List<String>> changes) {
    UUID id = UUID.randomUUID();
    List<Map<String, String>> values =
        changes.entrySet().stream()
            .map(change ->
                Map.of(
                    "field",
                    change.getKey(),
                    "oldValue",
                    change.getValue().get(0),
                    "newValue",
                    change.getValue().get(1)))
            .toList();
    byte[] ciphertext =
        protector.encrypt(
            JSON.writeValueAsBytes(values),
            key(mandate),
            new ProtectionContext("change_log", id.toString()));
    return new Document("_id", id)
        .append("subjectType", "MANDATE")
        .append("subjectId", mandate.getString("_id"))
        .append("action", "UPDATED")
        .append("fields", List.copyOf(changes.keySet()))
        .append("changes", new Binary(ciphertext));
  }

  /**
   * Decrypts the values of a change log entry.
   *
   * @param protector the encryption
   * @param mandate the stored mandate with its data key
   * @param entry the entry
   * @return the values as JSON text
   */
  public static String changeLogValues(DataProtector protector, Document mandate, Document entry) {
    return new String(
        protector.decrypt(
            entry.get("changes", Binary.class).getData(),
            key(mandate),
            new ProtectionContext("change_log", entry.get("_id", UUID.class).toString())),
        java.nio.charset.StandardCharsets.UTF_8);
  }

  /**
   * The data key of a stored mandate.
   *
   * @param mandate the stored mandate
   * @return the key
   */
  private static WrappedDataKey key(Document mandate) {
    return WrappedDataKey.of(mandate.get("dataKey", Binary.class).getData());
  }

  /**
   * Complete invented content with every optional value.
   *
   * @return the content
   */
  private static MandateContent complete() {
    BigDecimal sum = new BigDecimal("100.00");
    return new MandateContent(
        new MandateContent.Policyholder(
            NAME, new MandateContent.Contact(PHONE, "0170 4711", "erika@example.org")),
        new MandateContent.Address("Musterweg", "1", "80331", "München"),
        true,
        new MandateContent.BankAccount(NAME, IBAN),
        LocalDate.of(2020, 1, 1),
        LocalDate.of(2000, 1, 1),
        "öffentliche Bemerkung",
        INTERNAL_NOTE,
        Boolean.TRUE,
        new MandateContent.InsuredSums(sum, sum, sum, sum, sum, sum, sum, sum, sum));
  }
}

package de.vera.next.mandate.internal;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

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
  public static final String NAME = "Testhof GbR, Erika Aufbewahrung";

  /** Invented name of the former policyholder (042), a value with retention duty. */
  public static final String PREVIOUS_NAME = "Altbauer-Testhof";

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
   * A closed version 1 of a stored mandate with its content as snapshot and the summary against an
   * empty certificate (spec 020), encrypted with the data key of the mandate.
   *
   * @param protector the encryption
   * @param stored the stored mandate
   * @return the document of the collection {@code mandate_versions}
   */
  public static Document closedVersion(DataProtector protector, Document stored) {
    ContentProtection protection = new ContentProtection(protector);
    MandateDocument mandate = MandateDocument.fromBson(stored);
    StoredContent content = protection.decryptStored(mandate);
    VersionSummary summary = VersionChanges.between(null, content.content());
    return new MandateVersion(
            "v-" + mandate.id(),
            mandate.id(),
            1,
            mandate.createdAt(),
            mandate.createdAt(),
            content.content().validFrom(),
            VersionKind.NEW,
            summary.totals().after(),
            summary.totals().before(),
            protection.encryptVersion(content, mandate.dataKey(), mandate.id(), 1),
            protection.encryptSummary(summary, mandate.dataKey(), mandate.id(), 1),
            null)
        .toBson();
  }

  /**
   * Decrypts the snapshot of a stored version (spec 020).
   *
   * @param protector the encryption
   * @param mandate the stored mandate
   * @param version the stored version
   * @return the snapshot content
   */
  public static MandateContent versionContent(
      DataProtector protector, Document mandate, Document version) {
    return new ContentProtection(protector)
        .decryptVersion(
            MandateVersion.fromBson(version), MandateDocument.fromBson(mandate).dataKey())
        .content();
  }

  /**
   * Decrypts the summary of a stored version and lists its fields (spec 020).
   *
   * @param protector the encryption
   * @param mandate the stored mandate
   * @param version the stored version
   * @return the field names of the summary entries of positions and values
   */
  public static java.util.List<String> versionSummaryFields(
      DataProtector protector, Document mandate, Document version) {
    VersionSummary summary =
        new ContentProtection(protector)
            .decryptSummary(
                MandateVersion.fromBson(version), MandateDocument.fromBson(mandate).dataKey());
    java.util.List<String> fields = new java.util.ArrayList<>();
    summary.positions().forEach(change -> change.fields().forEach(f -> fields.add(f.field())));
    summary.values().forEach(value -> fields.add(value.field()));
    return fields;
  }

  /**
   * Whether the change of policyholder kept what has a retention duty and lost the rest: contact of
   * the former holder and handover (042 FR-020).
   *
   * @param content the reduced content
   * @return whether only the values with retention duty are left
   */
  public static boolean changeReduced(MandateContent content) {
    PolicyholderChange change = content.policyholderChanges().getFirst();
    MandateContent.BankAccount account = change.previous().bankAccount();
    return change.previous().policyholder().contact() == null
        && change.documentsHandedOverOn() == null
        && change.previous().policyholder().displayName().equals(PREVIOUS_NAME)
        && account != null
        && account.iban().equals(IBAN)
        && change.effectiveOn().equals(LocalDate.of(2025, 5, 1));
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
   * The stored plaintext of a mandate as JSON, without the sums computed on read (spec 017).
   *
   * @param protector the encryption
   * @param stored the stored mandate
   * @return the stored content and totals
   */
  public static JsonNode storedJson(DataProtector protector, Document stored) {
    return JSON.readTree(
        new ContentProtection(protector).decryptRaw(MandateDocument.fromBson(stored)));
  }

  /**
   * The encrypted content of a stored mandate as feature 015 stored it: without buildings, without
   * standard groups, without building of a room and without group of positions in a standard group
   * (spec 016, research R3). Encrypted again with the same data key.
   *
   * @param protector the encryption
   * @param stored the stored mandate
   * @return the new value of the field {@code content}
   */
  public static Binary contentAsBefore016(DataProtector protector, Document stored) {
    MandateDocument mandate = MandateDocument.fromBson(stored);
    ContentProtection protection = new ContentProtection(protector);
    ObjectNode json = (ObjectNode) JSON.readTree(protection.decryptRaw(mandate));
    ObjectNode content = (ObjectNode) json.get("content");
    content.remove("buildings");
    Set<String> standard = new HashSet<>();
    ArrayNode groups = (ArrayNode) content.get("groups");
    for (int i = groups.size() - 1; i >= 0; i--) {
      ObjectNode group = (ObjectNode) groups.get(i);
      if (group.get("kind").asString().startsWith("HOUSEHOLD_")) {
        standard.add(group.get("id").asString());
        groups.remove(i);
      } else {
        group.remove("buildingId");
      }
    }
    for (JsonNode node : content.get("positions")) {
      ObjectNode position = (ObjectNode) node;
      if (position.hasNonNull("groupId") && standard.contains(position.get("groupId").asString())) {
        position.putNull("groupId");
      }
    }
    return new Binary(
        protection.encryptRaw(JSON.writeValueAsBytes(json), mandate.dataKey(), mandate.id()));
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
    // Content as stored before 017: sums 1 to 4 without positions. The retention run must keep
    // them as stored (research R2: computing on read stores nothing).
    BigDecimal sum = new BigDecimal("100.00");
    MandateContent current =
        new MandateContent(
            new MandateContent.Policyholder(
                "Testhof GbR",
                "Erika",
                "Aufbewahrung",
                new MandateContent.Contact(PHONE, "0170 4711", "erika@example.org")),
            new MandateContent.Address("Musterweg", "1", "80331", "München"),
            true,
            new MandateContent.BankAccount(NAME, IBAN),
            LocalDate.of(2020, 1, 1),
            LocalDate.of(2000, 1, 1),
            "öffentliche Bemerkung",
            INTERNAL_NOTE,
            Boolean.TRUE,
            new MandateContent.InsuredSums(sum, sum, sum, sum, sum, sum, sum, sum, sum));
    PolicyholderChange change =
        new PolicyholderChange(
            2,
            PolicyholderChange.Reason.FARM_TRANSFER,
            LocalDate.of(2025, 5, 1),
            LocalDate.of(2025, 5, 2),
            LocalDate.of(2025, 5, 3),
            new PolicyholderChange.Holder(
                new MandateContent.Policyholder(
                    null, null, PREVIOUS_NAME, new MandateContent.Contact(PHONE, null, null)),
                new MandateContent.Address("Altweg", "1", "80331", "München"),
                true,
                new MandateContent.BankAccount(PREVIOUS_NAME, IBAN)));
    return current.withHolder(current.holder(), List.of(change));
  }
}

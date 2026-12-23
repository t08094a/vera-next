package de.vera.next.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.crypto.tink.KeysetHandle;
import com.google.crypto.tink.aead.PredefinedAeadParameters;
import com.google.crypto.tink.config.TinkConfig2026;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.protection.DataProtectionException;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.protection.internal.TinkDataProtector;
import de.vera.next.support.IdentityTestSupport;
import java.nio.charset.StandardCharsets;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Stored mandate data cannot be read without the key of the instance (tasks.md T108; SC-011,
 * SC-012; FR-009, FR-030, FR-036; threat T10 of plan.md).
 */
class StoredDataEncryptionIT extends MandateIntegrationTest {

  @Autowired private DataProtector protector;

  /**
   * A protector with the freshly created keyset of another instance.
   *
   * @return the protector
   * @throws Exception if Tink cannot create the keyset
   */
  private static DataProtector otherInstance() throws Exception {
    return new TinkDataProtector(
        KeysetHandle.newBuilder()
            .setConfiguration(TinkConfig2026.get())
            .addEntry(
                KeysetHandle.generateEntryFromParameters(PredefinedAeadParameters.AES256_GCM)
                    .withRandomId()
                    .makePrimary())
            .build());
  }

  /**
   * Reads a stored document.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the document
   */
  private Document stored(String collection, Document filter) {
    Document document = mongo.getCollection(collection).find(filter).first();
    assertThat(document).isNotNull();
    return document;
  }

  /** SC-012: neither content nor change log contain readable mandate data. */
  @Test
  @DisplayName("Inhalt und Änderungsprotokoll enthalten keine lesbaren Mandatsdaten")
  void noPlaintextInDatabase() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    String raw =
        new String(
                stored("mandates", new Document("_id", id)).get("content", Binary.class).getData(),
                StandardCharsets.ISO_8859_1)
            + new String(
                stored("change_log", new Document("subjectId", id))
                    .get("changes", Binary.class)
                    .getData(),
                StandardCharsets.ISO_8859_1)
            + stored("mandates", new Document("_id", id)).toJson()
            + stored("change_log", new Document("subjectId", id)).toJson();

    assertThat(raw)
        .doesNotContain("Mustermann")
        .doesNotContain(MandateTestData.IBAN)
        .doesNotContain("Musterweg")
        .doesNotContain("1000.50")
        .doesNotContain("interne Bemerkung");
  }

  /**
   * 023 FR-011: the details of a trusted person and their change log hold no readable values; the
   * IBAN is shortened in the change log even inside the ciphertext.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("023: Angaben der Vertrauensperson und ihr Verlauf ohne lesbare Werte")
  void trustedPersonDetailsEncrypted() throws Exception {
    TrustedPerson a = loggedInWithoutDetails();
    a.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, a.passkey());
    MvcResult saved =
        a.browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/trusted-person/details")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .content(
                        "{\"name\":\"Klara Klartext\",\"phone\":\"09876 54321\","
                            + "\"bankAccount\":{\"accountHolder\":\"Klara Klartext\","
                            + "\"iban\":\"DE75512108001245126199\"},\"version\":0}"));
    assertThat(saved.getResponse().getStatus()).isEqualTo(200);
    String id = a.id().value().toString();

    String raw =
        new String(
                stored("trusted_person_details", new Document("_id", id))
                    .get("content", Binary.class)
                    .getData(),
                StandardCharsets.ISO_8859_1)
            + new String(
                stored("change_log", new Document("subjectId", id))
                    .get("changes", Binary.class)
                    .getData(),
                StandardCharsets.ISO_8859_1)
            + stored("trusted_person_details", new Document("_id", id)).toJson()
            + stored("change_log", new Document("subjectId", id)).toJson();

    assertThat(raw)
        .doesNotContain("Klartext")
        .doesNotContain("09876")
        .doesNotContain("DE75512108001245126199")
        .doesNotContain("1245126199");
  }

  /** SC-011: the keyset of another instance reads neither data keys nor content. */
  @Test
  @DisplayName("mit dem Schlüsselsatz einer anderen Instanz unlesbar")
  void otherInstanceCannotRead() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    Document mandate = stored("mandates", new Document("_id", id));
    Document entry = stored("change_log", new Document("subjectId", id));
    WrappedDataKey key = WrappedDataKey.of(mandate.get("dataKey", Binary.class).getData());
    byte[] content = mandate.get("content", Binary.class).getData();
    byte[] changes = entry.get("changes", Binary.class).getData();
    DataProtector other = otherInstance();

    assertThat(protector.decrypt(content, key, new ProtectionContext("mandates", id))).isNotEmpty();
    assertThatThrownBy(() -> other.decrypt(content, key, new ProtectionContext("mandates", id)))
        .isInstanceOf(DataProtectionException.class);
    assertThatThrownBy(() ->
            other.decrypt(
                changes, key, new ProtectionContext("change_log", entry.get("_id").toString())))
        .isInstanceOf(DataProtectionException.class);
  }

  /** Without the data key of the mandate, or bound to another mandate, nothing is readable. */
  @Test
  @DisplayName("ohne passenden Datenschlüssel oder mit anderem Dokument unlesbar")
  void wrongKeyOrDocument() throws Exception {
    TrustedPerson a = loggedIn();
    String first = createMandate(a);
    String second = createMandate(a);
    Document one = stored("mandates", new Document("_id", first));
    Document two = stored("mandates", new Document("_id", second));
    byte[] content = one.get("content", Binary.class).getData();
    WrappedDataKey ownKey = WrappedDataKey.of(one.get("dataKey", Binary.class).getData());
    WrappedDataKey otherKey = WrappedDataKey.of(two.get("dataKey", Binary.class).getData());

    assertThatThrownBy(
            () -> protector.decrypt(content, otherKey, new ProtectionContext("mandates", first)))
        .isInstanceOf(DataProtectionException.class);
    assertThatThrownBy(
            () -> protector.decrypt(content, ownKey, new ProtectionContext("mandates", second)))
        .isInstanceOf(DataProtectionException.class);
  }
}

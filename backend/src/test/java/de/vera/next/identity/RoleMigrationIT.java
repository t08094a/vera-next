package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.RoleMigration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Migration of the role of accounts from 001 and new indexes of 002 (tasks.md T012, data-model.md:
 * accounts.roles, accounts.registrationExpiresAt, passkeys.pendingUntil).
 */
class RoleMigrationIT extends IdentityIntegrationTest {

  @Autowired private RoleMigration migration;

  /** Accounts of 001 get the set of roles; a second run changes nothing. */
  @Test
  @DisplayName("Konten aus 001 erhalten die Rollenmenge, zweiter Lauf ändert nichts")
  void migratesSingleRole() {
    UUID id = UUID.randomUUID();
    mongo
        .getCollection("accounts")
        .insertOne(
            new Document("_id", id)
                .append("username", "vp.alt")
                .append("role", "TRUSTED_PERSON")
                .append("status", "ACTIVE")
                .append("passwordHash", "x")
                .append("webAuthnUserHandle", new Binary(new byte[16]))
                .append("failedSinceLastLogin", 0));

    assertThat(migration.migrate()).isEqualTo(1);
    assertThat(migration.migrate()).isZero();

    Document account = account("vp.alt");
    assertThat(account.getList("roles", String.class)).containsExactly("TRUSTED_PERSON");
    assertThat(account.containsKey("role")).isFalse();
  }

  /** Provisional accounts and passkeys are removed by TTL indexes (FR-012, research R4). */
  @Test
  @DisplayName("TTL-Indizes für vorläufige Konten und Passkeys")
  void hasTtlIndexesForProvisionalRecords() {
    assertThat(ttlFields("accounts")).contains("registrationExpiresAt");
    assertThat(ttlFields("passkeys")).contains("pendingUntil");
  }

  /**
   * Lists the fields of TTL indexes of a collection.
   *
   * @param collection the collection
   * @return the indexed fields of indexes with expiry
   */
  private List<String> ttlFields(String collection) {
    List<String> fields = new ArrayList<>();
    mongo
        .getCollection(collection)
        .listIndexes()
        .forEach(index -> {
          if (index.containsKey("expireAfterSeconds")) {
            fields.addAll(index.get("key", Document.class).keySet());
          }
        });
    return fields;
  }
}

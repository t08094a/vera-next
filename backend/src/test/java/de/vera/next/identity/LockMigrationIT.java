package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.LockMigration;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Migration of the former status {@code DISABLED} into a lock (003 tasks.md T009, research R2,
 * data-model.md: accounts.status, accounts.lock).
 */
class LockMigrationIT extends IdentityIntegrationTest {

  @Autowired private LockMigration migration;

  /**
   * A disabled account becomes an active, locked account, so it stays without access; a second run
   * changes nothing.
   */
  @Test
  @DisplayName("DISABLED wird ACTIVE mit Sperre durch SYSTEM, zweiter Lauf ändert nichts")
  void disabledBecomesLocked() {
    UUID id = UUID.randomUUID();
    mongo.getCollection("accounts").insertOne(stored(id, "vp.gesperrt", "DISABLED"));

    assertThat(migration.migrate()).isEqualTo(1);
    assertThat(migration.migrate()).isZero();

    Document account = account("vp.gesperrt");
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    Document lock = account.get("lock", Document.class);
    assertThat(lock.getString("lockedBy")).isEqualTo("SYSTEM");
    assertThat(lock.getString("note")).isEqualTo("aus früherem Stand übernommen");
    assertThat(lock.getDate("lockedAt")).isEqualTo(Date.from(clock.instant()));
  }

  /** Accounts in other states are left unchanged. */
  @Test
  @DisplayName("Konten ohne DISABLED bleiben unverändert")
  void otherAccountsUnchanged() {
    mongo.getCollection("accounts").insertOne(stored(UUID.randomUUID(), "vp.aktiv", "ACTIVE"));

    assertThat(migration.migrate()).isZero();

    assertThat(account("vp.aktiv").containsKey("lock")).isFalse();
  }

  /**
   * Builds a stored account of an earlier version.
   *
   * @param id the account ID
   * @param username the user name
   * @param status the stored status
   * @return the document
   */
  private static Document stored(UUID id, String username, String status) {
    return new Document("_id", id)
        .append("username", username)
        .append("roles", List.of("TRUSTED_PERSON"))
        .append("status", status)
        .append("passwordHash", "x")
        .append("webAuthnUserHandle", new org.bson.types.Binary(new byte[16]));
  }
}

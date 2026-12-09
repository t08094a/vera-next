package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.shared.UserId;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Directory of accounts for an export (005 tasks.md T026; contracts/modules.md, identity): trusted
 * persons with ID and user name only, also locked ones; user names by ID.
 */
class AccountDirectoryIT extends IdentityIntegrationTest {

  @Autowired private AccountDirectory directory;

  /**
   * Approved trusted persons, also locked ones and those waiting for a reset; no administrators
   * only, no accounts still in their setup; ordered by user name, ID and user name only.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Vertrauenspersonen auch gesperrt, ohne reine Administratoren und unfertige Konten")
  void trustedPersons() throws Exception {
    String active = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String locked = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String admin = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String unfinished = newAccount();
    provisioning.grantRole(admin, AccountRole.ADMINISTRATOR);
    provisioning.revokeRole(admin, AccountRole.TRUSTED_PERSON);
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", locked),
            new Document(
                "$set",
                new Document(
                    "lock",
                    new Document("lockedAt", Date.from(clock.instant()))
                        .append("lockedBy", UUID.randomUUID().toString())
                        .append("note", "Verdacht"))));

    var listed = directory.trustedPersons();

    assertThat(listed)
        .extracting(DirectoryAccount::username)
        .containsExactlyElementsOf(java.util.stream.Stream.of(active, locked).sorted().toList())
        .doesNotContain(admin, unfinished);
    assertThat(listed.getFirst().id()).isNotNull();
  }

  /**
   * User names by ID; unknown IDs are left out.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Benutzerkennungen zu IDs, unbekannte fehlen")
  void usernames() throws Exception {
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    UserId id = UserId.of(account(username).get("_id", UUID.class));
    UserId unknown = UserId.of(UUID.randomUUID());

    Map<UserId, String> names = directory.usernames(Set.of(id, unknown));

    assertThat(names).containsExactly(Map.entry(id, username));
  }
}

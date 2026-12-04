package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Roles through the published interface for tests and the maintenance tool (002 tasks.md T011,
 * FR-023, contracts/modules.md).
 */
class AccountProvisioningIT extends IdentityIntegrationTest {

  /** Times after the real date, so the TTL monitor of MongoDB removes nothing during the test. */
  @BeforeEach
  void future() {
    clock.setBerlinTime(LocalDateTime.of(2030, 1, 1, 10, 0));
  }

  /** The roles are stored as a set; without roles there is no account. */
  @Test
  @DisplayName("Rollen werden als Menge gespeichert, ohne Rolle kein Konto")
  void storesRoles() {
    String username = IdentityTestSupport.newUsername();
    provisioning.provision(
        username,
        IdentityTestSupport.START_PASSWORD.toCharArray(),
        clock.instant().plus(Duration.ofDays(7)),
        Set.of(AccountRole.ADMINISTRATOR, AccountRole.TRUSTED_PERSON));

    assertThat(account(username).getList("roles", String.class))
        .containsExactly("ADMINISTRATOR", "TRUSTED_PERSON");
    assertThat(account(username).containsKey("role")).isFalse();
    assertThatThrownBy(() ->
            provisioning.provision(
                IdentityTestSupport.newUsername(),
                IdentityTestSupport.START_PASSWORD.toCharArray(),
                clock.instant().plus(Duration.ofDays(7)),
                Set.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** The operator grants and takes the role of an administrator; both are recorded. */
  @Test
  @DisplayName("Betreiber vergibt und entzieht die Rolle Administrator mit Ereignis")
  void grantsAndRevokesAdministrator() throws Exception {
    String admin = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    provisioning.grantRole(admin, AccountRole.ADMINISTRATOR);
    String other = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));

    provisioning.grantRole(other, AccountRole.ADMINISTRATOR);
    provisioning.revokeRole(other, AccountRole.ADMINISTRATOR);

    assertThat(account(other).getList("roles", String.class)).containsExactly("TRUSTED_PERSON");
    assertThat(events("ROLE_GRANTED")).isEqualTo(2);
    assertThat(events("ROLE_REVOKED")).isEqualTo(1);
    Document granted =
        mongo.getCollection("security_events").find(new Document("type", "ROLE_GRANTED")).first();
    assertThat(granted).isNotNull();
    assertThat(granted.get("details", Document.class))
        .containsEntry("actor", "OPERATOR")
        .containsEntry("role", "ADMINISTRATOR");
  }

  /** Only active accounts get roles. */
  @Test
  @DisplayName("Rollen nur für freigeschaltete Konten")
  void grantsOnlyToActiveAccounts() {
    String pending = newAccount();

    assertThatThrownBy(() -> provisioning.grantRole(pending, AccountRole.ADMINISTRATOR))
        .isInstanceOf(IllegalStateException.class);
  }

  /** An account keeps at least one role, and the instance at least one administrator. */
  @Test
  @DisplayName("mindestens eine Rolle und ein Administrator bleiben")
  void keepsLastRoleAndLastAdministrator() throws Exception {
    String admin = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    provisioning.grantRole(admin, AccountRole.ADMINISTRATOR);
    provisioning.revokeRole(admin, AccountRole.TRUSTED_PERSON);

    assertThatThrownBy(() -> provisioning.revokeRole(admin, AccountRole.ADMINISTRATOR))
        .isInstanceOf(IllegalStateException.class);
    assertThat(account(admin).getList("roles", String.class)).isEqualTo(List.of("ADMINISTRATOR"));
  }

  /**
   * The operator takes the role from an administrator who has no other role: the account keeps the
   * role of a trusted person (code review of 2026-12-04, finding 7).
   */
  @Test
  @DisplayName("Rolle Administrator entziehen, wenn sie die einzige ist: Vertrauensperson bleibt")
  void revokesOnlyRoleOfAdministrator() throws Exception {
    String first = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    provisioning.grantRole(first, AccountRole.ADMINISTRATOR);
    String second = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    provisioning.grantRole(second, AccountRole.ADMINISTRATOR);
    provisioning.revokeRole(second, AccountRole.TRUSTED_PERSON);

    provisioning.revokeRole(second, AccountRole.ADMINISTRATOR);

    assertThat(account(second).getList("roles", String.class)).containsExactly("TRUSTED_PERSON");
  }
}

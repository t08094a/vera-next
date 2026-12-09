package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.shared.UserId;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.util.EnumSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * The own account changes only the role „Export“, even when another administrator changes its roles
 * between the check and the change (005 FR-018; security-review.md, second review).
 */
class OwnExportRoleRaceIT extends RegistrationIntegrationTest {

  @MockitoSpyBean private AccountRepository accountsSpy;

  @Autowired private RoleChanges roleChanges;

  /**
   * Another administrator takes the role of an administrator while the own request for the role
   * „Export“ is checked; the own request must not give it back.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "eigenes Konto: gleichzeitiger Entzug der Administratorrolle wird nicht überschrieben")
  void concurrentRevocationStays() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    UUID adminId = account(admin.username()).get("_id", UUID.class);
    UserId self = UserId.of(adminId);
    admin.reauthenticate();
    long grantedBefore = administratorGranted(adminId);

    AtomicBoolean revoked = new AtomicBoolean();
    doAnswer(
            invocation -> {
              Object account = invocation.callRealMethod();
              if (self.equals(invocation.getArgument(0))
                  && calledByRoleManagement()
                  && revoked.compareAndSet(false, true)) {
                // the other administrator, right after the service read the roles
                roleChanges.set(self, EnumSet.of(AccountRole.TRUSTED_PERSON));
              }
              return account;
            })
        .when(accountsSpy)
        .findById(any(UserId.class));

    int status =
        admin
            .browser()
            .sendJson(
                put("/api/admin/accounts/" + adminId + "/roles"),
                "{\"roles\":[\"ADMINISTRATOR\",\"EXPORT\"]}")
            .getResponse()
            .getStatus();

    assertThat(revoked).isTrue();
    assertThat(status).isEqualTo(204);
    assertThat(account(admin.username()).getList("roles", String.class))
        .containsExactlyInAnyOrder("EXPORT", "TRUSTED_PERSON");
    assertThat(administratorGranted(adminId)).isEqualTo(grantedBefore);
  }

  /**
   * Counts the granted roles of an administrator for an account.
   *
   * @param account the account
   * @return the number of events
   */
  private long administratorGranted(UUID account) {
    return mongo
        .getCollection("security_events")
        .countDocuments(
            new Document("type", "ROLE_GRANTED")
                .append("details.role", "ADMINISTRATOR")
                .append("subjectIds", account.toString()));
  }

  /**
   * Tells whether the role management service reads the account.
   *
   * @return whether it is on the stack
   */
  private static boolean calledByRoleManagement() {
    return StackWalker.getInstance()
        .walk(frames ->
            frames.anyMatch(frame -> frame.getClassName().endsWith(".RoleManagementService")));
  }
}

package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import de.vera.next.identity.AccountRole;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.util.Date;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Taking the role „Export“ or locking the account ends the access to exports with the next request
 * (005 tasks.md T020, FR-020).
 */
class ExportRoleRevocationIT extends IdentityIntegrationTest {

  /**
   * Without the role the next request is refused.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Rolle entzogen: nächste Anfrage abgewiesen")
  void roleTaken() throws Exception {
    Exporter exporter = exporter();
    assertThat(status(exporter.browser())).isNotIn(401, 403);

    provisioning.revokeRole(exporter.username(), AccountRole.EXPORT);

    assertThat(status(exporter.browser())).isEqualTo(403);
  }

  /**
   * A locked account loses its session with the next request.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Konto gesperrt: nächste Anfrage abgewiesen")
  void accountLocked() throws Exception {
    Exporter exporter = exporter();
    assertThat(status(exporter.browser())).isNotIn(401, 403);

    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", exporter.username()),
            new Document(
                "$set",
                new Document(
                    "lock",
                    new Document("lockedAt", Date.from(clock.instant()))
                        .append("lockedBy", "6f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d11")
                        .append("note", "Verdacht"))));

    assertThat(status(exporter.browser())).isIn(401, 403);
  }

  /**
   * A logged in account with the roles trusted person and „Export“.
   *
   * @return user name and browser
   * @throws Exception if a request fails
   */
  private Exporter exporter() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    provisioning.grantRole(username, AccountRole.EXPORT);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    return new Exporter(username, browser);
  }

  /**
   * Status of the list of exports.
   *
   * @param browser the browser
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  private static int status(LoginBrowser browser) throws Exception {
    return browser.send(get("/api/exports")).getResponse().getStatus();
  }

  /**
   * A logged in account with the role „Export“.
   *
   * @param username the user name
   * @param browser the browser
   */
  private record Exporter(String username, LoginBrowser browser) {}
}

package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** One code creates at most one account, also in parallel (002 tasks.md T030, FR-012, T-A6). */
class RegistrationConcurrencyIT extends RegistrationIntegrationTest {

  /** Two creations with the same code completed at the same time: at most one account. */
  @Test
  @DisplayName("derselbe Code in zwei gleichzeitigen Abschlüssen: höchstens ein Konto")
  void createsAtMostOneAccount() throws Exception {
    String code = openCode(InvitationKind.INVITATION);
    List<LoginBrowser> browsers = new ArrayList<>();
    for (int i = 0; i < 2; i++) {
      LoginBrowser browser = new LoginBrowser(mvc);
      browser.state();
      assertThat(redeem(browser, code).getResponse().getStatus()).isEqualTo(200);
      assertThat(password(browser, PASSWORD).getResponse().getStatus()).isEqualTo(200);
      assertThat(browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN))).isEqualTo(200);
      browser.createRecoveryCodes();
      browsers.add(browser);
    }

    ExecutorService executor = Executors.newFixedThreadPool(2);
    List<Callable<Integer>> completions = new ArrayList<>();
    for (LoginBrowser browser : browsers) {
      completions.add(() ->
          browser.send(post("/api/auth/recovery-codes/acknowledge")).getResponse().getStatus());
    }
    List<Integer> statuses = new ArrayList<>();
    for (var result : executor.invokeAll(completions)) {
      statuses.add(result.get());
    }
    executor.shutdown();

    assertThat(statuses).containsOnlyOnce(200);
    assertThat(
            mongo
                .getCollection("accounts")
                .countDocuments(new Document("status", "PENDING_APPROVAL")))
        .isEqualTo(1);
  }
}

package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Concurrent completions and concurrent changes between administrators (003 tasks.md T036, US1-5,
 * SC-005, plan T-K9).
 */
class ResetConcurrencyIT extends ResetIntegrationTest {

  /**
   * The same reset is completed twice at once: at most one completion.
   *
   * @throws Exception if a request fails
   */
  @RepeatedTest(3)
  @DisplayName("derselbe Code in zwei gleichzeitigen Abschlüssen → höchstens einer")
  void completesOnce() throws Exception {
    Person person = person();
    String value = resetCode(person);
    LoginBrowser browser = new LoginBrowser(mvc);
    resetUpToRecoveryCodes(
        browser, person.username(), value, new SoftwarePasskey(LoginBrowser.ORIGIN));
    browser.createRecoveryCodes();

    List<Integer> statuses =
        together(
            () -> browser.send(post("/api/auth/recovery-codes/acknowledge")),
            () -> browser.send(post("/api/auth/recovery-codes/acknowledge")));

    assertThat(statuses).filteredOn(status -> status == 200).hasSizeLessThanOrEqualTo(1);
    assertThat(eventsOf("RESET_COMPLETED")).hasSize(1);
    assertThat(storedCode(value).getString("status")).isEqualTo("USED");
    assertThat(account(person.username()).getString("status")).isEqualTo("ACTIVE");
    assertThat(passkeys(person.username())).hasSize(1);
  }

  /**
   * Two administrators create reset codes for each other at once: exactly one succeeds. The other
   * request conflicts (409), finds its session ended (401), or, if it arrives after the other reset
   * took effect, is refused by the role check of each request because its own account waits for a
   * reset (403, {@code ACCESS_DENIED}).
   *
   * @throws Exception if a request fails
   */
  @RepeatedTest(3)
  @DisplayName("gegenseitiges gleichzeitiges Zurücksetzen: genau eines gelingt")
  void exactlyOneResetSucceeds() throws Exception {
    Administrator second = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    admin.reauthenticate();
    second.reauthenticate();

    List<Integer> statuses = together(() -> reset(admin, second), () -> reset(second, admin));

    assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
    int refused = statuses.stream().filter(status -> status != 201).findFirst().orElseThrow();
    assertThat(refused).isIn(409, 401, 403);
    if (refused == 403) {
      assertThat(eventsOf("ACCESS_DENIED")).hasSize(1);
    }
    assertThat(
            mongo.getCollection("accounts").countDocuments(new Document("status", "RESET_PENDING")))
        .isEqualTo(1);
    assertThat(eventsOf("RESET_CODE_CREATED")).hasSize(1);
  }

  /**
   * One administrator locks the other while that one resets the first: exactly one succeeds.
   *
   * @throws Exception if a request fails
   */
  @RepeatedTest(3)
  @DisplayName("Sperren gegen Zurücksetzen gleichzeitig: genau eines gelingt")
  void lockOrResetSucceeds() throws Exception {
    Administrator second = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    admin.reauthenticate();
    second.reauthenticate();

    List<Integer> statuses = together(() -> lock(admin, second), () -> reset(second, admin));

    assertThat(statuses).filteredOn(status -> status == 200 || status == 201).hasSize(1);
    int changed = eventsOf("ACCOUNT_LOCKED").size() + eventsOf("RESET_CODE_CREATED").size();
    assertThat(changed).isEqualTo(1);
  }

  /**
   * Runs two requests after one start signal.
   *
   * @param first the first request
   * @param second the second request
   * @return their HTTP statuses
   * @throws Exception if a request fails
   */
  private static List<Integer> together(Callable<MvcResult> first, Callable<MvcResult> second)
      throws Exception {
    CountDownLatch start = new CountDownLatch(1);
    List<Future<MvcResult>> results = new ArrayList<>();
    try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
      for (Callable<MvcResult> request : List.of(first, second)) {
        results.add(
            pool.submit(() -> {
              start.await();
              return request.call();
            }));
      }
      start.countDown();
      List<Integer> statuses = new ArrayList<>();
      for (Future<MvcResult> result : results) {
        statuses.add(result.get().getResponse().getStatus());
      }
      return statuses;
    }
  }

  /**
   * Creates a reset code for another administrator.
   *
   * @param actor the acting administrator
   * @param target the other administrator
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult reset(Administrator actor, Administrator target) throws Exception {
    return actor.browser().send(post("/api/admin/accounts/" + id(target) + "/reset-code"));
  }

  /**
   * Locks another administrator.
   *
   * @param actor the acting administrator
   * @param target the other administrator
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult lock(Administrator actor, Administrator target) throws Exception {
    return actor
        .browser()
        .sendJson(post("/api/admin/accounts/" + id(target) + "/lock"), "{\"note\":\"Verdacht\"}");
  }

  /**
   * Returns the account ID of an administrator.
   *
   * @param administrator the administrator
   * @return the ID
   */
  private String id(Administrator administrator) {
    return account(administrator.username()).get("_id", UUID.class).toString();
  }
}

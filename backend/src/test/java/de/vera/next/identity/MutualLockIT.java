package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SlowConcurrentWriter;
import de.vera.next.support.SoftwarePasskey;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Two administrators lock each other at the same time (003 tasks.md T024, US1-5, SC-005, research
 * R7, plan T-K6): exactly one lock happens, one capable administrator always remains.
 */
class MutualLockIT extends RegistrationIntegrationTest {

  @Autowired private RoleChanges roles;

  /**
   * Both locks start together; one succeeds, the other is refused because its actor is locked or
   * its session has already ended.
   *
   * @throws Exception if a request fails
   */
  @RepeatedTest(3)
  @DisplayName("gegenseitiges gleichzeitiges Sperren: genau eines gelingt")
  void exactlyOneLockSucceeds() throws Exception {
    Administrator first = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    Administrator second = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    first.reauthenticate();
    second.reauthenticate();
    assertThat(roles.activeAdministrators()).isEqualTo(2);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<MvcResult>> results = new ArrayList<>();

    try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
      results.add(pool.submit(() -> lock(first, second, start)));
      results.add(pool.submit(() -> lock(second, first, start)));
      start.countDown();
      List<String> answers = new ArrayList<>();
      for (Future<MvcResult> result : results) {
        MvcResult done = result.get();
        answers.add(done.getResponse().getStatus() + " " + code(done));
      }

      assertThat(answers).filteredOn(answer -> answer.startsWith("200")).hasSize(1);
      assertThat(answers)
          .filteredOn(answer -> !answer.startsWith("200"))
          .singleElement()
          .satisfies(answer -> assertThat(answer).isIn("409 ACTOR_NOT_ACTIVE", "401 UNAUTHORIZED"));
    }
    assertThat(roles.activeAdministrators()).isEqualTo(1);
    assertThat(
            mongo
                .getCollection("accounts")
                .countDocuments(new Document("lock", new Document("$exists", true))))
        .isEqualTo(1);
    assertThat(events("ACCOUNT_LOCKED")).isEqualTo(1);
  }

  /**
   * A lock that meets another change of administrators which takes longer waits for it and then
   * succeeds, instead of ending with 500.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("langsame gleichzeitige Änderung: Sperren wartet statt mit 500 zu scheitern")
  void waitsForSlowConcurrentChange() throws Exception {
    Administrator first = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    Administrator second = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    first.reauthenticate();

    MvcResult result =
        SlowConcurrentWriter.during(
            RoleChanges.COUNTER_COLLECTION,
            new Document("_id", RoleChanges.ADMINS_COUNTER),
            () -> lock(first, second, new CountDownLatch(0)));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(events("ACCOUNT_LOCKED")).isEqualTo(1);
  }

  /**
   * Sends the lock of another administrator after the start signal.
   *
   * @param actor the locking administrator
   * @param target the administrator to lock
   * @param start the start signal
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult lock(Administrator actor, Administrator target, CountDownLatch start)
      throws Exception {
    String id = account(target.username()).get("_id", UUID.class).toString();
    start.await();
    return actor
        .browser()
        .sendJson(post("/api/admin/accounts/" + id + "/lock"), "{\"note\":\"gegenseitig\"}");
  }

  /**
   * Reads the problem code of an answer.
   *
   * @param result the result
   * @return the code, or empty
   * @throws Exception if the body cannot be read
   */
  private static String code(MvcResult result) throws Exception {
    String body = result.getResponse().getContentAsString();
    return body.startsWith("{") ? JSON.readTree(body).path("code").asString("") : "";
  }
}

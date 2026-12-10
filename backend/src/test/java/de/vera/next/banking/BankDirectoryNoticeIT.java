package de.vera.next.banking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.banking.internal.DirectoryVersion;
import de.vera.next.banking.internal.DirectoryVersion.Origin;
import de.vera.next.banking.internal.notice.BankDirectoryNotices;
import de.vera.next.banking.internal.notice.DirectoryChanges;
import de.vera.next.banking.internal.notice.DirectoryChanges.Change;
import de.vera.next.banking.internal.notice.DirectoryChanges.Field;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Notices to the administrators about the bank directory (007 T052, FR-017, risk R-20). */
class BankDirectoryNoticeIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String NOTICES = "/api/admin/bank-directory/notices";

  private static final DirectoryVersion MARCH =
      new DirectoryVersion(
          LocalDate.of(2027, 3, 8),
          LocalDate.of(2027, 6, 6),
          "b".repeat(64),
          Origin.DOWNLOADED,
          Map.of());

  @Autowired private BankDirectoryNotices notices;

  private Administrator admin;

  /** Every test starts with an empty database and a logged in administrator. */
  @BeforeEach
  void emptyDatabase() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * Hinweis nach Vertrag: geänderte Einträge mit altem und neuem Wert.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Hinweis nach Vertrag: geänderte Einträge mit altem und neuem Wert")
  void showsChangedEntries() throws Exception {
    notices.changed(
        MARCH,
        new DirectoryChanges(
            21, List.of(new Change("10000000", Field.BIC, "MARKDEF1100", "EVILDEFFXXX"))));

    JsonNode notice = pending(admin).path("notices").get(0);

    assertThat(notice.path("id").asString()).matches("[0-9a-f]{24}");
    assertThat(notice.path("kind").asString()).isEqualTo("CHANGED");
    assertThat(notice.path("occurrences").asInt()).isEqualTo(1);
    assertThat(notice.path("reason").isNull()).isTrue();
    assertThat(notice.path("validFrom").asString()).isEqualTo("2027-03-08");
    assertThat(notice.path("validUntil").asString()).isEqualTo("2027-06-06");
    assertThat(notice.path("changedCount").asInt()).isEqualTo(21);
    JsonNode change = notice.path("changes").get(0);
    assertThat(change.path("bankCode").asString()).isEqualTo("10000000");
    assertThat(change.path("field").asString()).isEqualTo("BIC");
    assertThat(change.path("before").asString()).isEqualTo("MARKDEF1100");
    assertThat(change.path("after").asString()).isEqualTo("EVILDEFFXXX");
  }

  /**
   * Ohne Änderung und bei UNREACHABLE kein Hinweis; dieselbe Ablehnung zählt hoch.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne Änderung und bei UNREACHABLE kein Hinweis; dieselbe Ablehnung zählt hoch")
  void repeatsCountUp() throws Exception {
    notices.changed(MARCH, new DirectoryChanges(0, List.of()));
    notices.rejected("UNREACHABLE");
    assertThat(pending(admin).path("notices")).isEmpty();

    notices.rejected("PAGE_CHANGED");
    clock.advance(Duration.ofMinutes(1));
    notices.rejected("PAGE_CHANGED");

    JsonNode list = pending(admin).path("notices");
    assertThat(list).hasSize(1);
    assertThat(list.get(0).path("kind").asString()).isEqualTo("REJECTED");
    assertThat(list.get(0).path("reason").asString()).isEqualTo("PAGE_CHANGED");
    assertThat(list.get(0).path("occurrences").asInt()).isEqualTo(2);
    assertThat(list.get(0).path("changes")).isEmpty();
    assertThat(list.get(0).path("lastOccurredAt").asString())
        .isNotEqualTo(list.get(0).path("createdAt").asString());

    clock.advance(Duration.ofSeconds(1));
    notices.rejected("TOO_FEW_BANKS");
    clock.advance(Duration.ofSeconds(1));
    notices.rejected("PAGE_CHANGED");
    assertThat(pending(admin).path("notices"))
        .extracting(n -> n.path("reason").asString())
        .containsExactly("PAGE_CHANGED", "TOO_FEW_BANKS", "PAGE_CHANGED");
  }

  /**
   * Bestätigung je Administrator bis einschließlich; ältere Bestätigung senkt nicht.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Bestätigung je Administrator bis einschließlich; ältere Bestätigung senkt nicht")
  void confirmationPerAdministrator() throws Exception {
    notices.rejected("PAGE_CHANGED");
    clock.advance(Duration.ofSeconds(1));
    notices.rejected("INVALID_FILE");
    Administrator other = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    JsonNode list = pending(admin).path("notices");
    String newest = list.get(0).path("id").asString();
    String older = list.get(1).path("id").asString();

    assertThat(review(admin, newest).getResponse().getStatus()).isEqualTo(204);
    assertThat(review(admin, older).getResponse().getStatus()).isEqualTo(204);

    assertThat(pending(admin).path("notices")).isEmpty();
    assertThat(pending(other).path("notices")).hasSize(2);

    clock.advance(Duration.ofSeconds(1));
    notices.rejected("TOO_LARGE");
    assertThat(pending(admin).path("notices")).hasSize(1);
  }

  /**
   * Höchstens 10 Hinweise; nach 100 Tagen nicht mehr angezeigt.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("höchstens 10 Hinweise; nach 100 Tagen nicht mehr angezeigt")
  void limitsAndExpires() throws Exception {
    for (int i = 0; i < 12; i++) {
      notices.rejected(i % 2 == 0 ? "PAGE_CHANGED" : "INVALID_FILE");
      clock.advance(Duration.ofSeconds(1));
    }
    assertThat(pending(admin).path("notices")).hasSize(BankDirectoryNotices.SHOWN);

    clock.advance(Duration.ofDays(101));
    Administrator later = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    assertThat(pending(later).path("notices")).isEmpty();
  }

  /**
   * Falsche Bestätigung: 422 ohne oder mit falscher ID, 404 für unbekannte ID.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("falsche Bestätigung: 422 ohne oder mit falscher ID, 404 für unbekannte ID")
  void refusesWrongConfirmation() throws Exception {
    assertThat(review(admin, "0123456789abcdef01234567").getResponse().getStatus()).isEqualTo(404);
    assertThat(review(admin, "<script>").getResponse().getStatus()).isEqualTo(422);
    MvcResult missing = admin.browser().sendJson(post(NOTICES + "/review"), "{}");
    assertThat(missing.getResponse().getStatus()).isEqualTo(422);
    assertThat(missing.getResponse().getContentAsString(StandardCharsets.UTF_8))
        .doesNotContain("<script>");
  }

  /** TTL-Index auf expiresAt und Index auf createdAt sind angelegt. */
  @Test
  @DisplayName("TTL-Index auf expiresAt und Index auf createdAt sind angelegt")
  void indexes() {
    List<Document> indexes =
        mongo
            .getCollection(BankDirectoryNotices.NOTICES)
            .listIndexes()
            .into(new java.util.ArrayList<>());
    assertThat(indexes)
        .anySatisfy(index -> {
          assertThat(index.get("key", Document.class)).containsKey("expiresAt");
          assertThat(index.get("expireAfterSeconds", Number.class).longValue()).isZero();
        })
        .anySatisfy(index -> assertThat(index.get("key", Document.class)).containsKey("createdAt"));
  }

  /**
   * Loads the pending notices of an administrator.
   *
   * @param administrator the administrator
   * @return the answer
   * @throws Exception if the request fails
   */
  private static JsonNode pending(Administrator administrator) throws Exception {
    MvcResult result = administrator.browser().send(get(NOTICES));
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    return JSON.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }

  /**
   * Confirms the notices up to one.
   *
   * @param administrator the administrator
   * @param upTo the ID
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult review(Administrator administrator, String upTo) throws Exception {
    return administrator
        .browser()
        .sendJson(post(NOTICES + "/review"), "{\"upTo\":\"" + upTo + "\"}");
  }
}

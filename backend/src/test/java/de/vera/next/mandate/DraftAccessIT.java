package de.vera.next.mandate;

import static de.vera.next.mandate.DraftServiceIT.editDraft;
import static de.vera.next.mandate.DraftServiceIT.idOf;
import static de.vera.next.mandate.DraftServiceIT.save;
import static de.vera.next.mandate.DraftServiceIT.saved;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Only the account that saved a draft sees it (025 FR-016, plan T-D1, T-D2); the drafts of a locked
 * account stay (FR-012).
 */
class DraftAccessIT extends MandateIntegrationTest {

  /** Value that must not appear in answers or events of others. */
  private static final String MARKER = "Zugriffsmarker0815";

  /**
   * Another trusted person reads, deletes and marks a foreign draft: the same 404 as for a missing
   * one, an event with the draft ID only, and the draft stays.
   */
  @Test
  @DisplayName("fremder Entwurf: 404 wie nicht vorhanden, Ereignis ohne Werte")
  void foreignDraft() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String mandate = createMandate(a);
    String draft = idOf(save(a, editDraft(mandate, 0, "{\"lastName\":\"" + MARKER + "\"}")));

    MvcResult read = get(b, "/api/drafts/" + draft);
    MvcResult missing = get(b, "/api/drafts/ZZZZZZZZZZZZZZZZZZZZZZ");
    MvcResult removed = b.browser().send(delete("/api/drafts/" + draft));
    MvcResult marked = saved(b, draft, "{}");
    String list = body(get(b, "/api/drafts"));

    assertThat(read.getResponse().getStatus()).isEqualTo(404);
    assertThat(body(read)).doesNotContain(MARKER);
    assertThat(body(read).replaceAll("\"correlationId\":\"[^\"]*\"", ""))
        .isEqualTo(body(missing).replaceAll("\"correlationId\":\"[^\"]*\"", ""));
    assertThat(removed.getResponse().getStatus()).isEqualTo(404);
    assertThat(marked.getResponse().getStatus()).isEqualTo(404);
    assertThat(list).doesNotContain(draft);
    assertThat(count("mandate_drafts", new Document("_id", draft))).isEqualTo(1);
    List<Document> events =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "DRAFT_NOT_ACCESSIBLE"))
            .into(new java.util.ArrayList<>());
    assertThat(events).hasSize(4);
    assertThat(events).allSatisfy(e -> assertThat(e.toJson()).doesNotContain(MARKER));
    assertThat(events.stream().filter(e -> e.toJson().contains(draft))).hasSize(3);
  }

  /** A draft of a foreign mandate is refused like a foreign mandate; nothing is stored. */
  @Test
  @DisplayName("Entwurf zu fremdem Mandat: 404, nichts gespeichert")
  void foreignMandate() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String mandate = createMandate(a);

    MvcResult refused = save(b, editDraft(mandate, 0, "{\"lastName\":\"" + MARKER + "\"}"));

    assertThat(refused.getResponse().getStatus()).isEqualTo(404);
    assertThat(count("mandate_drafts", new Document())).isZero();
    assertThat(count("security_events", new Document("type", "DRAFT_NOT_ACCESSIBLE"))).isEqualTo(1);
  }

  /** The object of a draft must belong to its mandate (FR-016). */
  @Test
  @DisplayName("Objekt eines anderen Mandats: 404")
  void objectOfOtherMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String one = createMandate(person);
    String other = createMandate(person);
    String position = addGeneralPosition(person, other, 0, "deadStock", "10.00");

    MvcResult refused =
        save(
            person,
            "{\"form\":\"POSITION\",\"mandateId\":\""
                + one
                + "\",\"objectId\":\""
                + position
                + "\",\"baseVersion\":0,\"values\":{\"title\":\"x\"}}");

    assertThat(refused.getResponse().getStatus()).isEqualTo(404);
    assertThat(count("mandate_drafts", new Document())).isZero();
  }

  /** A restricted mandate counts as not existing, also for drafts (004). */
  @Test
  @DisplayName("eingeschränktes Mandat: 404")
  void restrictedMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    storeDirectly(
        mandate,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));

    MvcResult refused = save(person, editDraft(mandate, 0, "{\"lastName\":\"x\"}"));

    assertThat(refused.getResponse().getStatus()).isEqualTo(404);
  }

  /** Locking an account leaves its drafts as they are, like its mandates (FR-012). */
  @Test
  @DisplayName("Sperren lässt die Entwürfe unverändert")
  void lockKeepsDrafts() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String draft = idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"A\"}")));
    Document before =
        mongo.getCollection("mandate_drafts").find(new Document("_id", draft)).first();

    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", person.id().value()),
            new Document(
                "$set",
                new Document(
                    "lock",
                    new Document("lockedAt", Date.from(clock.instant()))
                        .append("lockedBy", "OPERATOR")
                        .append("note", "Test"))));

    assertThat(get(person, "/api/drafts").getResponse().getStatus()).isEqualTo(401);
    assertThat(mongo.getCollection("mandate_drafts").find(new Document("_id", draft)).first())
        .isEqualTo(before);
  }
}

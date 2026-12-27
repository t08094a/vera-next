package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.LetterTestFiles;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Integration tests of the letters of terminations and revocations (030 tasks.md T026, T037; spec
 * FR-010 to FR-015, FR-020 to FR-025). Today is 2026-11-29.
 */
class MandateLettersIT extends MandateIntegrationTest {

  private static final String LETTER = "termination";
  private static final String REVOCATION = "revocation";

  @MockitoSpyBean private SecurityEventLog events;
  @MockitoSpyBean private ChangeLog changeLog;

  /** Removes injected failures. */
  @AfterEach
  void resetSpies() {
    reset(events, target(changeLog));
  }

  /**
   * The spy behind its transaction proxy; the proxy would demand a transaction for the stubbing.
   *
   * @param bean the injected bean
   * @return the spy
   */
  private static ChangeLog target(ChangeLog bean) {
    return AopTestUtils.getUltimateTargetObject(bean);
  }

  /**
   * The path of a letter.
   *
   * @param id the mandate
   * @param number the number of the termination
   * @param kind the kind
   * @return the path
   */
  private static String path(String id, int number, String kind) {
    return "/api/mandates/" + id + "/terminations/" + number + "/letters/" + kind;
  }

  /**
   * Stores a file with the declared type PDF.
   *
   * @param person the person
   * @param path the path of the letter
   * @param version the version
   * @param file the bytes
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult store(TrustedPerson person, String path, long version, byte[] file)
      throws Exception {
    return person.browser().send(storing(path, version, file));
  }

  /**
   * The request for storing a file.
   *
   * @param path the path of the letter
   * @param version the version
   * @param file the bytes
   * @return the request
   */
  private static MockHttpServletRequestBuilder storing(String path, long version, byte[] file) {
    return put(path)
        .param("version", Long.toString(version))
        .contentType(MediaType.APPLICATION_PDF)
        .content(file);
  }

  /**
   * Stores a file at an archived mandate with confirmation.
   *
   * @param person the person
   * @param path the path of the letter
   * @param version the version
   * @param file the bytes
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult storeConfirmed(
      TrustedPerson person, String path, long version, byte[] file) throws Exception {
    return person.browser().send(storing(path, version, file).param("confirmed", "true"));
  }

  /**
   * Removes a letter.
   *
   * @param person the person
   * @param path the path of the letter
   * @param version the version
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult remove(TrustedPerson person, String path, long version)
      throws Exception {
    return person.browser().send(delete(path).param("version", Long.toString(version)));
  }

  /**
   * Records a termination received on a day, warned that a receipt of last year archives at once.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param receivedOn the receipt
   * @throws Exception if the request fails or is refused
   */
  private void terminate(TrustedPerson person, String id, long version, String receivedOn)
      throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/termination",
            "{\"version\":"
                + version
                + ",\"confirmed\":true,\"archivesImmediately\":true,\"kind\":\"ORDINARY\",\"receivedOn\":\""
                + receivedOn
                + "\"}");
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * Records a revocation.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param receivedOn the receipt
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult revoke(TrustedPerson person, String id, long version, String receivedOn)
      throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/termination/revocation",
        "{\"version\":" + version + ",\"receivedOn\":\"" + receivedOn + "\"}");
  }

  /**
   * Status with code or field error of an answer.
   *
   * @param result the result
   * @return for example {@code 409 ARCHIVED} or {@code 422 letter:PAGES}
   * @throws Exception if the body cannot be read
   */
  private static String outcome(MvcResult result) throws Exception {
    int status = result.getResponse().getStatus();
    if (status == 200) {
      return "200";
    }
    if (status == 422) {
      return "422 "
          + JsonPath.<String>read(body(result), "$.errors[0].field")
          + ":"
          + JsonPath.<String>read(body(result), "$.errors[0].code");
    }
    return status + " " + JsonPath.<String>read(body(result), "$.code");
  }

  /**
   * Stored files of a mandate.
   *
   * @param id the mandate
   * @return the count
   */
  private long files(String id) {
    return count("mandate_letters", new Document("mandateId", id));
  }

  /**
   * The stored mandate.
   *
   * @param id the mandate
   * @return the document
   */
  private Document stored(String id) {
    Document found = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found;
  }

  /**
   * Counted files of the day.
   *
   * @param person the person
   * @return the count
   */
  private int counted(TrustedPerson person) {
    Document found =
        mongo
            .getCollection("usage_limits")
            .find(new Document("userId", person.id().value()).append("kind", "LETTER_CHANGE"))
            .first();
    return found == null ? 0 : found.getInteger("count");
  }

  /**
   * Change log entries of an action.
   *
   * @param id the mandate
   * @param action the action
   * @return the count
   */
  private long log(String id, String action) {
    return count("change_log", new Document("subjectId", id).append("action", action));
  }

  /** The whole life of a letter: store, open, replace, remove; old files never stay. */
  @Test
  @DisplayName("Ablegen, Öffnen, Ersetzen, Entfernen: Format erkannt, Anhang, alte Datei gelöscht")
  void life() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    String path = path(id, 1, LETTER);
    byte[] pdf = LetterTestFiles.pdf(2, "Erstes Schreiben");

    MvcResult first = store(a, path, 1, pdf);
    assertThat(outcome(first)).isEqualTo("200");
    assertThat(JsonPath.<String>read(body(first), "$.termination.letter.mediaType"))
        .isEqualTo("application/pdf");
    assertThat(JsonPath.<Integer>read(body(first), "$.termination.letter.bytes"))
        .isEqualTo(pdf.length);
    Object removable = JsonPath.read(body(first), "$.termination.letter.removableUntil");
    assertThat(removable).isNull();
    assertThat(body(first))
        .doesNotContain(
            stored(id)
                .get("termination", Document.class)
                .get("letter", Document.class)
                .getString("id"));

    long reads = count("security_events", new Document("type", "MANDATE_READ"));
    MvcResult opened = get(a, path);
    assertThat(opened.getResponse().getContentAsByteArray()).isEqualTo(pdf);
    assertThat(opened.getResponse().getContentType()).isEqualTo("application/pdf");
    assertThat(opened.getResponse().getHeader("Content-Disposition"))
        .isEqualTo(
            "attachment; filename=\"Kuendigung-"
                + stored(id).getInteger("mandateNumber")
                + "-2026-03-10.pdf\"");
    assertThat(opened.getResponse().getHeader("Cache-Control")).contains("no-store");
    assertThat(opened.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(count("security_events", new Document("type", "MANDATE_READ"))).isEqualTo(reads + 1);

    // Declared as PDF, but the content decides.
    MvcResult replaced = store(a, path, 2, LetterTestFiles.image("png"));
    assertThat(JsonPath.<String>read(body(replaced), "$.termination.letter.mediaType"))
        .isEqualTo("image/jpeg");
    assertThat(files(id)).isEqualTo(1);
    assertThat(get(a, path).getResponse().getHeader("Content-Disposition")).endsWith(".jpg\"");

    assertThat(outcome(remove(a, path, 3))).isEqualTo("200");
    assertThat(files(id)).isZero();
    assertThat(get(a, path).getResponse().getStatus()).isEqualTo(404);
    assertThat(remove(a, path, 4).getResponse().getStatus()).isEqualTo(404);
    assertThat(List.of(log(id, "LETTER_STORED"), log(id, "LETTER_REPLACED"))).containsOnly(1L);
    assertThat(log(id, "LETTER_REMOVED")).isEqualTo(1);
    assertThat(counted(a)).isEqualTo(3);
  }

  /** Letters move with their termination; corrections delete exactly their letter. */
  @Test
  @DisplayName("Schreiben früherer Kündigungen bleiben; „irrtümlich erfasst“ löscht nur das eigene")
  void earlierTerminations() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    byte[] one = LetterTestFiles.pdf(1, "Kuendigung 1");
    byte[] two = LetterTestFiles.pdf(1, "Ruecknahme 1");
    byte[] three = LetterTestFiles.pdf(1, "Kuendigung 2");
    store(a, path(id, 1, LETTER), 1, one);
    revoke(a, id, 2, "2026-04-02");
    store(a, path(id, 1, REVOCATION), 3, two);
    terminate(a, id, 4, "2026-05-01");
    assertThat(outcome(store(a, path(id, 2, LETTER), 5, three))).isEqualTo("200");

    MvcResult revocation = get(a, path(id, 1, REVOCATION));
    assertThat(revocation.getResponse().getContentAsByteArray()).isEqualTo(two);
    assertThat(revocation.getResponse().getHeader("Content-Disposition"))
        .contains("Ruecknahme-")
        .contains("-2026-04-02.pdf");
    assertThat(get(a, path(id, 1, LETTER)).getResponse().getContentAsByteArray()).isEqualTo(one);
    assertThat(get(a, path(id, 2, LETTER)).getResponse().getContentAsByteArray()).isEqualTo(three);

    String confirmed = ",\"confirmed\":true}";
    postJson(a, "/api/mandates/" + id + "/termination/error", "{\"version\":6" + confirmed);
    assertThat(files(id)).isEqualTo(2);
    MvcResult undone =
        postJson(
            a,
            "/api/mandates/" + id + "/termination/revocation/error",
            "{\"version\":7,\"archivesImmediately\":false" + confirmed);
    assertThat(outcome(undone)).isEqualTo("200");
    assertThat(files(id)).isEqualTo(1);
    assertThat(get(a, path(id, 1, LETTER)).getResponse().getContentAsByteArray()).isEqualTo(one);
    postJson(a, "/api/mandates/" + id + "/termination/error", "{\"version\":8" + confirmed);
    assertThat(files(id)).isZero();
  }

  /** Without place there is no letter; unknown and foreign ones are not accessible. */
  @Test
  @DisplayName("Ausschluss, fehlende Rücknahme, unbekannte Nummer und Art, fremdes Mandat")
  void noPlace() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createMandate(a);
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    terminate(a, id, 0, "2026-03-10");

    assertThat(outcome(store(a, path(id, 1, REVOCATION), 1, pdf)))
        .isEqualTo("409 LETTER_NOT_POSSIBLE");
    assertThat(store(a, path(id, 2, LETTER), 1, pdf).getResponse().getStatus()).isEqualTo(404);
    assertThat(store(a, path(id, 0, LETTER), 1, pdf).getResponse().getStatus()).isEqualTo(400);
    assertThat(get(a, path(id, 1, "andere")).getResponse().getStatus()).isEqualTo(404);
    assertThat(store(b, path(id, 1, LETTER), 1, pdf).getResponse().getStatus()).isEqualTo(404);

    postJson(
        a,
        "/api/mandates/" + id + "/termination",
        "{\"version\":1,\"confirmed\":true,\"archivesImmediately\":true,\"kind\":\"NON_PAYMENT\",\"endsOn\":\"2026-05-15\"}");
    assertThat(outcome(storeConfirmed(a, path(id, 2, LETTER), 2, pdf)))
        .isEqualTo("409 LETTER_NOT_POSSIBLE");
    // The replaced termination keeps its place, also at the archived mandate.
    assertThat(outcome(storeConfirmed(a, path(id, 1, LETTER), 2, pdf))).isEqualTo("200");
    assertThat(files(id)).isEqualTo(1);
    assertThat(counted(a)).isEqualTo(1);
    assertThat(counted(b)).isZero();
  }

  /** Rejected files are recorded and counted, but never stored (FR-024). */
  @Test
  @DisplayName("abgewiesene Dateien: Grund am Feld, Ereignis, gezählt, nichts gespeichert")
  void rejectedFiles() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    String path = path(id, 1, LETTER);
    long before = count("security_events", new Document("type", "INPUT_REJECTED"));

    assertThat(outcome(store(a, path, 1, new byte[] {1, 2, 3}))).isEqualTo("422 letter:FORMAT");
    assertThat(outcome(store(a, path, 1, LetterTestFiles.pdf(21, "x"))))
        .isEqualTo("422 letter:PAGES");
    assertThat(outcome(store(a, path, 1, LetterTestFiles.pdfWithScript())))
        .isEqualTo("422 letter:ACTIVE_CONTENT");
    MvcResult otherType =
        a.browser()
            .send(
                put(path).param("version", "1").contentType(MediaType.TEXT_PLAIN).content("Text"));

    assertThat(otherType.getResponse().getStatus()).isEqualTo(415);
    assertThat(counted(a)).isEqualTo(3);
    assertThat(count("security_events", new Document("type", "INPUT_REJECTED")))
        .isEqualTo(before + 4);
    assertThat(files(id)).isZero();
    assertThat(versionOf(a, id)).isEqualTo(1);
  }

  /** Nothing remains of a change that fails: no file, no reference, no entry. */
  @Test
  @DisplayName("veraltete Version und gescheiterte Transaktion hinterlassen keine Datei")
  void nothingRemains() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    byte[] pdf = LetterTestFiles.pdf(1, "x");

    assertThat(outcome(store(a, path(id, 1, LETTER), 0, pdf))).isEqualTo("409 STALE_VERSION");
    doThrow(new IllegalStateException("injected")).when(target(changeLog)).record(any());
    assertThat(store(a, path(id, 1, LETTER), 1, pdf).getResponse().getStatus()).isEqualTo(500);
    reset(target(changeLog));

    assertThat(files(id)).isZero();
    assertThat(versionOf(a, id)).isEqualTo(1);
    assertThat(log(id, "LETTER_STORED")).isZero();
  }

  /** Two changes at once: one wins, and files and references still match. */
  @Test
  @DisplayName("Rücknahme und Ablegen gleichzeitig: eine Änderung gewinnt, keine Datei übrig")
  void concurrent() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson second = logInAgain(a);
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    CountDownLatch start = new CountDownLatch(1);

    Set<Integer> statuses = new HashSet<>();
    try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
      Future<MvcResult> storing =
          threads.submit(() -> {
            start.await();
            return store(second, path(id, 1, LETTER), 1, pdf);
          });
      Future<MvcResult> revoking =
          threads.submit(() -> {
            start.await();
            return revoke(a, id, 1, "2026-04-02");
          });
      start.countDown();
      statuses.add(storing.get().getResponse().getStatus());
      statuses.add(revoking.get().getResponse().getStatus());
    }

    assertThat(statuses).containsExactlyInAnyOrder(200, 409);
    boolean referenced = stored(id).toJson().contains("\"letter\"");
    assertThat(files(id)).isEqualTo(referenced ? 1 : 0);
    assertThat(versionOf(a, id)).isEqualTo(2);
  }

  /** Without recorded read no letter is delivered (FR-022). */
  @Test
  @DisplayName("ohne Protokolleintrag 503 und kein Inhalt")
  void noLetterWithoutReadEvent() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    store(a, path(id, 1, LETTER), 1, LetterTestFiles.pdf(1, "Geheimtitel"));
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.MANDATE_READ, new IllegalStateException()))
        .when(events)
        .record(argThat(event -> event != null && event.type() == SecurityEventType.MANDATE_READ));

    MvcResult result = get(a, path(id, 1, LETTER));

    assertThat(result.getResponse().getStatus()).isEqualTo(503);
    assertThat(body(result)).doesNotContain("%PDF").doesNotContain("Geheimtitel");
  }

  /** 100 files a day, with an own counter (FR-025). */
  @Test
  @DisplayName("101. Datei des Tages wird abgewiesen, andere Änderungen bleiben möglich")
  void usageLimit() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    mongo
        .getCollection("usage_limits")
        .insertOne(
            new Document("_id", a.id() + ":LETTER_CHANGE:2026-11-29")
                .append("count", 100)
                .append("userId", a.id().value())
                .append("kind", "LETTER_CHANGE")
                .append("expireAt", Date.from(clock.instant().plus(Duration.ofDays(2)))));

    MvcResult limited = store(a, path(id, 1, LETTER), 1, LetterTestFiles.pdf(1, "x"));

    assertThat(limited.getResponse().getStatus()).isEqualTo(429);
    assertThat(files(id)).isZero();
    assertThat(outcome(revoke(a, id, 1, "2026-04-02"))).isEqualTo("200");
  }

  /**
   * Deleting a mandate deletes all letters, also those of earlier terminations (FR-030, FR-031).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Fehlanlage und Widerspruch löschen Verlauf und alle Schreiben")
  void deletion() throws Exception {
    TrustedPerson a = loggedIn();
    for (String path : List.of("deletion", "objection")) {
      String id = createHandedOver(a, "2026-11-20");
      String other = createMandate(a);
      for (String mandate : List.of(id, other)) {
        long version = versionOf(a, mandate);
        terminate(a, mandate, version, "2026-03-10");
        store(a, path(mandate, 1, LETTER), version + 1, LetterTestFiles.pdf(1, "x"));
        revoke(a, mandate, version + 2, "2026-04-02");
        store(a, path(mandate, 1, REVOCATION), version + 3, LetterTestFiles.image("jpeg"));
      }
      String receipt = "objection".equals(path) ? ",\"receivedOn\":\"2026-11-25\"" : "";

      MvcResult deleted =
          postJson(
              a,
              "/api/mandates/" + id + "/" + path,
              "{\"version\":5,\"confirmed\":true" + receipt + "}");

      assertThat(deleted.getResponse().getStatus()).as(path).isEqualTo(204);
      assertThat(files(id)).as(path).isZero();
      assertThat(stored(id)).doesNotContainKeys("termination", "pastTerminations");
      assertThat(files(other)).as(path).isEqualTo(2);
    }
  }

  /** FR-014: an archived mandate accepts a missing letter only, removable for 24 hours. */
  @Test
  @DisplayName("archiviert: nur fehlendes Schreiben mit Bestätigung, 24 Stunden entfernbar")
  void archived() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    String path = path(id, 1, LETTER);
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 4, 9, 0));
    a = logInAgain(a);

    assertThat(outcome(store(a, path, 1, pdf))).isEqualTo("422 confirmed:REQUIRED");
    assertThat(counted(a)).isZero();
    Document before = stored(id);
    MvcResult added = storeConfirmed(a, path, 1, pdf);
    assertThat(outcome(added)).isEqualTo("200");
    assertThat(JsonPath.<String>read(body(added), "$.termination.letter.removableUntil"))
        .startsWith("2027-01-05T08:00:00");
    Document after = stored(id);
    for (String changed : List.of("termination", "version", "updatedAt")) {
      before.remove(changed);
      after.remove(changed);
    }
    assertThat(after).isEqualTo(before);
    assertThat(outcome(storeConfirmed(a, path, 2, pdf))).isEqualTo("409 ARCHIVED");
    assertThat(count("security_events", new Document("type", "ARCHIVED_CHANGE_REJECTED")))
        .isEqualTo(1);

    clock.setBerlinTime(LocalDateTime.of(2027, 1, 5, 8, 59));
    a = logInAgain(a);
    assertThat(outcome(remove(a, path, 2))).isEqualTo("200");
    assertThat(files(id)).isZero();
    assertThat(outcome(storeConfirmed(a, path, 3, pdf))).isEqualTo("200");

    clock.setBerlinTime(LocalDateTime.of(2027, 1, 6, 9, 0));
    a = logInAgain(a);
    MvcResult shown = get(a, "/api/mandates/" + id);
    @Nullable Object until = JsonPath.read(body(shown), "$.termination.letter.removableUntil");
    assertThat(until).isNull();
    assertThat(outcome(remove(a, path, 4))).isEqualTo("409 ARCHIVED");
    assertThat(files(id)).isEqualTo(1);
  }

  /** A letter stored before the archiving stays for good. */
  @Test
  @DisplayName("vor der Archivierung abgelegt: danach weder ersetzbar noch entfernbar, aber lesbar")
  void storedBeforeArchiving() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    String path = path(id, 1, LETTER);
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    clock.setBerlinTime(LocalDateTime.of(2026, 12, 31, 23, 50));
    a = logInAgain(a);
    store(a, path, 1, pdf);
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 1, 0, 10));
    a = logInAgain(a);

    assertThat(outcome(remove(a, path, 2))).isEqualTo("409 ARCHIVED");
    assertThat(outcome(storeConfirmed(a, path, 2, pdf))).isEqualTo("409 ARCHIVED");
    assertThat(get(a, path).getResponse().getContentAsByteArray()).isEqualTo(pdf);
  }

  /** Letters can be added until the first deletion of the retention rules is due (31.12. X+3). */
  @Test
  @DisplayName("nachreichen bis 31.12. X+3, nicht ab 1.1. X+4 und nicht nach der Kürzung")
  void addableUntilReduction() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String reduced = createMandate(a);
    terminate(a, id, 0, "2026-03-10");
    terminate(a, reduced, 0, "2026-03-10");
    storeDirectly(
        reduced,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("reducedAt", Date.from(clock.instant()))));
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    clock.setBerlinTime(LocalDateTime.of(2030, 1, 1, 0, 10));
    a = logInAgain(a);
    MvcResult late = get(a, "/api/mandates/" + id);
    assertThat(JsonPath.<Boolean>read(body(late), "$.lettersAddable")).isFalse();
    assertThat(outcome(storeConfirmed(a, path(id, 1, LETTER), 1, pdf))).isEqualTo("409 ARCHIVED");

    clock.setBerlinTime(LocalDateTime.of(2029, 12, 31, 23, 30));
    a = logInAgain(a);
    MvcResult shown = get(a, "/api/mandates/" + id);
    assertThat(JsonPath.<Boolean>read(body(shown), "$.lettersAddable")).isTrue();
    assertThat(outcome(storeConfirmed(a, path(id, 1, LETTER), 1, pdf))).isEqualTo("200");
    assertThat(outcome(storeConfirmed(a, path(reduced, 1, LETTER), 1, pdf)))
        .isEqualTo("409 ARCHIVED");
  }

  /** A termination that archives at once can get its letter right afterwards. */
  @Test
  @DisplayName("sofort archivierte Kündigung: Schreiben danach mit Bestätigung")
  void archivedAtOnce() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, "2025-03-01");

    MvcResult added =
        storeConfirmed(a, path(id, 1, LETTER), 1, LetterTestFiles.pdf(1, "Kuendigung"));

    assertThat(outcome(added)).isEqualTo("200");
    assertThat(JsonPath.<String>read(body(added), "$.status")).isEqualTo("ARCHIVED");
    assertThat(log(id, "LETTER_STORED")).isEqualTo(1);
  }
}

package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.LetterTestFiles;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration tests of the signed documents (044 tasks.md T010, T011, T015, T018, T023, T025, T031,
 * T033, T035; spec FR-001 to FR-011, FR-020, FR-021, FR-030 to FR-037, FR-041, FR-050). Today is
 * 2026-11-29.
 */
class SignedDocumentsIT extends MandateIntegrationTest {

  private static final String COLLECTION = "signed_documents";
  private static final String CERTIFICATE = "{\"kind\":\"CERTIFICATE\",\"versionNumber\":1}";
  private static final String RECEIPT = "{\"kind\":\"RECEIPT\"}";
  private static final String CONFIRMED = "{\"kind\":\"RECEIPT\",\"confirmed\":true}";

  @MockitoSpyBean private SecurityEventLog events;
  @MockitoSpyBean private ChangeLog changeLog;
  @MockitoSpyBean private UsageLimiter limiter;
  @Autowired private SignedCertificates certificates;

  /** Removes injected failures. */
  @AfterEach
  void resetSpies() {
    reset(events, limiter, target(changeLog));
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
   * The path of the documents.
   *
   * @param id the mandate
   * @return the path
   */
  private static String path(String id) {
    return "/api/mandates/" + id + "/documents";
  }

  /**
   * Stores a file.
   *
   * @param person the person
   * @param id the mandate
   * @param details the JSON of the details
   * @param file the bytes
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult store(TrustedPerson person, String id, String details, byte[] file)
      throws Exception {
    return person.browser().send(SignedDocumentRequests.store(path(id), details, file));
  }

  /**
   * Stores a file and returns its ID.
   *
   * @param person the person
   * @param id the mandate
   * @param details the JSON of the details
   * @return the ID
   * @throws Exception if the request fails or is refused
   */
  private static String stored(TrustedPerson person, String id, String details) throws Exception {
    MvcResult result = store(person, id, details, LetterTestFiles.pdf(1, "x"));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(201);
    return JsonPath.read(body(result), "$.id");
  }

  /**
   * Removes a document.
   *
   * @param person the person
   * @param id the mandate
   * @param document the document
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult remove(TrustedPerson person, String id, String document)
      throws Exception {
    return person.browser().send(delete(path(id) + "/" + document));
  }

  /**
   * Status with code or field errors of an answer.
   *
   * @param result the result
   * @return for example {@code 409 ARCHIVED} or {@code 422 file:PAGES}
   * @throws Exception if the body cannot be read
   */
  private static String outcome(MvcResult result) throws Exception {
    int status = result.getResponse().getStatus();
    if (status < 300) {
      return Integer.toString(status);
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
   * Stored documents of a mandate.
   *
   * @param id the mandate
   * @return the count
   */
  private long documents(String id) {
    return count(COLLECTION, new Document("mandateId", id));
  }

  /**
   * Counted changes of the day.
   *
   * @param person the person
   * @return the count
   */
  private int counted(TrustedPerson person) {
    Document found =
        mongo
            .getCollection("usage_limits")
            .find(
                new Document("userId", person.id().value())
                    .append("kind", "SIGNED_DOCUMENT_CHANGE"))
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

  /**
   * Security events of a type.
   *
   * @param type the type
   * @return the count
   */
  private long events(String type) {
    return count("security_events", new Document("type", type));
  }

  /**
   * The stored mandate without the counter of its documents.
   *
   * @param id the mandate
   * @return the document
   */
  private Document mandate(String id) {
    Document found = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    found.remove("signedDocumentsRevision");
    return found;
  }

  /**
   * Terminates a mandate at the end of the year.
   *
   * @param person the person
   * @param id the mandate
   * @throws Exception if the request fails or is refused
   */
  private void terminate(TrustedPerson person, String id) throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/termination",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-10\"}");
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
  }

  /** The whole life of a document; the mandate itself never changes. */
  @Test
  @DisplayName("Ablegen, Auflisten, Öffnen, Entfernen; Mandat und Version bleiben unverändert")
  void life() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createClosedMandate(a);
    Document before = mandate(id);
    byte[] pdf = LetterTestFiles.pdf(2, "Unterschrieben");

    MvcResult added = store(a, id, CERTIFICATE, pdf);
    assertThat(added.getResponse().getStatus()).isEqualTo(201);
    String document = JsonPath.read(body(added), "$.id");
    clock.advance(Duration.ofMinutes(1));
    // Declared as PDF, but the content decides.
    MvcResult image =
        store(
            a,
            id,
            "{\"kind\":\"OTHER\",\"label\":\" Vollmacht \",\"versionNumber\":null}",
            LetterTestFiles.image("png"));
    assertThat(JsonPath.<String>read(body(image), "$.mediaType")).isEqualTo("image/jpeg");

    long reads = events("MANDATE_READ");
    String list = body(get(a, path(id)));
    assertThat(events("MANDATE_READ")).isEqualTo(reads + 1);
    assertThat(JsonPath.<Boolean>read(list, "$.addable")).isTrue();
    assertThat(JsonPath.<List<Integer>>read(list, "$.versions[*].number")).containsExactly(1);
    assertThat(JsonPath.<List<String>>read(list, "$.documents[*].kind"))
        .containsExactly("OTHER", "CERTIFICATE");
    assertThat(JsonPath.<String>read(list, "$.documents[0].label")).isEqualTo("Vollmacht");
    assertThat(JsonPath.<Integer>read(list, "$.documents[1].bytes")).isEqualTo(pdf.length);
    assertThat(JsonPath.<Boolean>read(list, "$.documents[1].removable")).isTrue();
    Object until = JsonPath.read(list, "$.documents[1].removableUntil");
    assertThat(until).isNull();
    assertThat(list).doesNotContain("geheimer-name");

    MvcResult opened = get(a, path(id) + "/" + document);
    assertThat(events("MANDATE_READ")).isEqualTo(reads + 2);
    assertThat(opened.getResponse().getContentAsByteArray()).isEqualTo(pdf);
    assertThat(opened.getResponse().getContentType()).isEqualTo("application/pdf");
    assertThat(opened.getResponse().getHeader("Content-Disposition"))
        .isEqualTo(
            "attachment; filename=\"Versicherungsschein-"
                + before.getInteger("mandateNumber")
                + "-V1.pdf\"");
    assertThat(opened.getResponse().getHeader("Cache-Control")).contains("no-store");
    assertThat(opened.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");

    assertThat(outcome(remove(a, id, document))).isEqualTo("204");
    assertThat(documents(id)).isEqualTo(1);
    assertThat(outcome(get(a, path(id) + "/" + document))).isEqualTo("404 NOT_FOUND");
    assertThat(outcome(remove(a, id, document))).isEqualTo("404 NOT_FOUND");
    assertThat(log(id, "SIGNED_DOCUMENT_STORED")).isEqualTo(2);
    assertThat(log(id, "SIGNED_DOCUMENT_REMOVED")).isEqualTo(1);
    assertThat(counted(a)).isEqualTo(3);
    assertThat(mandate(id)).isEqualTo(before);
  }

  /** Documents of others and of another own mandate are not accessible and answered alike. */
  @Test
  @DisplayName("fremdes und falsches Mandat: 404 ohne Unterschied, nichts geändert oder gezählt")
  void foreign() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createMandate(a);
    String other = createMandate(a);
    String document = stored(a, id, RECEIPT);

    for (MvcResult result :
        List.of(
            get(b, path(id)),
            get(b, path(id) + "/" + document),
            store(b, id, RECEIPT, LetterTestFiles.pdf(1, "x")),
            remove(b, id, document),
            get(a, path(other) + "/" + document),
            remove(a, other, document),
            get(a, path(id) + "/" + "x".repeat(22)),
            get(a, path("x".repeat(22))))) {
      assertThat(outcome(result)).isEqualTo("404 NOT_FOUND");
    }
    assertThat(documents(id)).isEqualTo(1);
    assertThat(counted(b)).isZero();
    assertThat(counted(a)).isEqualTo(1);
  }

  /** Malformed requests and wrong details are rejected before file and counter. */
  @Test
  @DisplayName("fehlende Teile, unbekannte Felder und Art 400; Version und Bezeichnung am Feld")
  void rejectedDetails() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    byte[] pdf = LetterTestFiles.pdf(1, "x");

    assertThat(outcome(store(a, id, "{}", pdf))).isEqualTo("400 VALIDATION_FAILED");
    for (String broken :
        List.of("{\"kind\":\"ANDERE\"}", "{\"kind\":\"RECEIPT\",\"fileName\":\"x\"}", "{", "")) {
      assertThat(outcome(store(a, id, broken, pdf))).as(broken).startsWith("400 ");
    }
    assertThat(outcome(a.browser().send(SignedDocumentRequests.withoutFile(path(id), RECEIPT))))
        .isEqualTo("400 MALFORMED_REQUEST");
    assertThat(outcome(a.browser().send(SignedDocumentRequests.withoutDetails(path(id), pdf))))
        .isEqualTo("400 MALFORMED_REQUEST");
    assertThat(outcome(postJson(a, path(id), RECEIPT))).isEqualTo("415 UNSUPPORTED_MEDIA_TYPE");
    // No version is closed yet.
    assertThat(outcome(store(a, id, CERTIFICATE, pdf))).isEqualTo("422 versionNumber:UNKNOWN");
    assertThat(outcome(store(a, id, "{\"kind\":\"OTHER\"}", pdf))).isEqualTo("422 label:REQUIRED");
    assertThat(counted(a)).isZero();
    assertThat(documents(id)).isZero();
  }

  /** Rejected files are recorded and counted, but never stored. */
  @Test
  @DisplayName("abgewiesene Dateien: Grund am Feld, Ereignis, gezählt, nichts gespeichert")
  void rejectedFiles() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    long before = events("INPUT_REJECTED");

    assertThat(outcome(store(a, id, RECEIPT, new byte[] {1, 2, 3}))).isEqualTo("422 file:FORMAT");
    assertThat(outcome(store(a, id, RECEIPT, new byte[0]))).isEqualTo("422 file:SIZE");
    assertThat(outcome(store(a, id, RECEIPT, LetterTestFiles.pdfWithScript())))
        .isEqualTo("422 file:ACTIVE_CONTENT");

    assertThat(events("INPUT_REJECTED")).isEqualTo(before + 3);
    assertThat(counted(a)).isEqualTo(3);
    assertThat(documents(id)).isZero();
    assertThat(log(id, "SIGNED_DOCUMENT_STORED")).isZero();
  }

  /** Nothing remains of a storage or removal that fails. */
  @Test
  @DisplayName("gescheiterte Transaktion: keine Datei beim Ablegen, Datei bleibt beim Entfernen")
  void nothingRemains() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String document = stored(a, id, RECEIPT);
    doThrow(new IllegalStateException("injected")).when(target(changeLog)).record(any());

    assertThat(outcome(store(a, id, RECEIPT, LetterTestFiles.pdf(1, "x"))))
        .isEqualTo("500 INTERNAL_ERROR");
    assertThat(outcome(remove(a, id, document))).isEqualTo("500 INTERNAL_ERROR");
    reset(target(changeLog));

    assertThat(documents(id)).isEqualTo(1);
    assertThat(outcome(get(a, path(id) + "/" + document))).isEqualTo("200");
  }

  /** Two documents at once are both stored; an open form of the mandate can still be saved. */
  @Test
  @DisplayName("gleichzeitiges Ablegen: beide gespeichert, die Version des Mandats bleibt")
  void concurrentStorage() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson second = logInAgain(a);
    String id = createMandate(a);
    long version = versionOf(a, id);
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    CountDownLatch start = new CountDownLatch(1);
    List<Integer> statuses = new ArrayList<>();

    try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
      List<Future<MvcResult>> results = new ArrayList<>();
      for (TrustedPerson session : List.of(a, second)) {
        results.add(
            threads.submit(() -> {
              start.await();
              return store(session, id, RECEIPT, pdf);
            }));
      }
      start.countDown();
      for (Future<MvcResult> result : results) {
        statuses.add(result.get().getResponse().getStatus());
      }
    }

    assertThat(statuses).containsExactly(201, 201);
    assertThat(documents(id)).isEqualTo(2);
    assertThat(versionOf(a, id)).isEqualTo(version);
  }

  /** Storing never refuses or loses a change of the mandate at the same time (FR-007). */
  @Test
  @DisplayName("Ablegen und Speichern des Mandats gleichzeitig: beides gelingt")
  void concurrentChange() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson second = logInAgain(a);
    String id = createMandate(a);
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    for (int round = 1; round <= 5; round++) {
      long version = versionOf(a, id);
      CountDownLatch start = new CountDownLatch(1);
      try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
        Future<MvcResult> storing =
            threads.submit(() -> {
              start.await();
              return store(second, id, RECEIPT, pdf);
            });
        Future<?> changing =
            threads.submit(() -> {
              start.await();
              updateMandate(a, id, version, MandateTestData.named("Muster " + version));
              return null;
            });
        start.countDown();
        assertThat(storing.get().getResponse().getStatus()).isEqualTo(201);
        changing.get();
      }
      assertThat(versionOf(a, id)).isEqualTo(version + 1);
      assertThat(documents(id)).isEqualTo(round);
    }
  }

  /** T-U7: whoever wins, no document remains of a deleted mandate. */
  @Test
  @DisplayName("Ablegen und Löschen des Mandats gleichzeitig: keine Datei ohne Mandat")
  void concurrentDeletion() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson second = logInAgain(a);
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    for (int round = 0; round < 5; round++) {
      String id = createMandate(a);
      CountDownLatch start = new CountDownLatch(1);
      try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
        Future<MvcResult> storing =
            threads.submit(() -> {
              start.await();
              return store(second, id, RECEIPT, pdf);
            });
        Future<MvcResult> deleting =
            threads.submit(() -> {
              start.await();
              return postJson(
                  a, "/api/mandates/" + id + "/deletion", "{\"version\":0,\"confirmed\":true}");
            });
        start.countDown();
        assertThat(storing.get().getResponse().getStatus()).isIn(201, 404);
        assertThat(deleting.get().getResponse().getStatus()).isEqualTo(204);
      }
      assertThat(documents(id)).isZero();
    }
  }

  /** Without recorded read neither list nor content is delivered. */
  @Test
  @DisplayName("ohne Protokolleintrag 503, weder Liste noch Inhalt")
  void nothingWithoutReadEvent() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String document = stored(a, id, "{\"kind\":\"OTHER\",\"label\":\"Geheimtitel\"}");
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.MANDATE_READ, new IllegalStateException()))
        .when(events)
        .record(argThat(event -> event != null && event.type() == SecurityEventType.MANDATE_READ));

    for (String path : List.of(path(id), path(id) + "/" + document)) {
      MvcResult result = get(a, path);
      assertThat(result.getResponse().getStatus()).isEqualTo(503);
      assertThat(body(result)).doesNotContain("%PDF").doesNotContain("Geheimtitel");
    }
  }

  /** 100 changes a day, 200 documents and 200 MB of a mandate. */
  @Test
  @DisplayName("101. Vorgang des Tages 429, 201. Dokument des Mandats 409")
  void limits() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String document = stored(a, id, RECEIPT);
    List<Document> many = new ArrayList<>();
    for (int i = 0; i < 199; i++) {
      many.add(new Document("_id", "d-" + i).append("mandateId", id).append("bytes", 1));
    }
    mongo.getCollection(COLLECTION).insertMany(many);
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    assertThat(outcome(store(a, id, RECEIPT, pdf))).isEqualTo("409 DOCUMENT_LIMIT");
    mongo.getCollection(COLLECTION).deleteOne(new Document("_id", "d-0"));
    assertThat(outcome(store(a, id, RECEIPT, pdf))).isEqualTo("201");

    String large = createMandate(a);
    int free = 200 * 1024 * 1024 - pdf.length;
    Document other = new Document("_id", "large").append("mandateId", large);
    mongo.getCollection(COLLECTION).insertOne(new Document(other).append("bytes", free + 1));
    assertThat(outcome(store(a, large, RECEIPT, pdf))).isEqualTo("409 DOCUMENT_LIMIT");
    mongo
        .getCollection(COLLECTION)
        .updateOne(other, new Document("$set", new Document("bytes", free)));
    assertThat(outcome(store(a, large, RECEIPT, pdf))).isEqualTo("201");

    mongo
        .getCollection("usage_limits")
        .updateOne(
            new Document("userId", a.id().value()).append("kind", "SIGNED_DOCUMENT_CHANGE"),
            new Document("$set", new Document("count", 100)));
    assertThat(outcome(store(a, id, RECEIPT, pdf))).isEqualTo("429 USAGE_LIMIT_EXCEEDED");
    assertThat(outcome(remove(a, id, document))).isEqualTo("429 USAGE_LIMIT_EXCEEDED");
    assertThat(documents(id)).isEqualTo(200);
  }

  /** An archived mandate accepts documents with confirmation, removable for 24 hours. */
  @Test
  @DisplayName("archiviert: Nachreichen mit Bestätigung, 24 Stunden entfernbar, Älteres nie")
  void archived() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String old = stored(a, id, RECEIPT);
    terminate(a, id);
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 4, 9, 0));
    a = logInAgain(a);
    byte[] pdf = LetterTestFiles.pdf(1, "x");

    assertThat(outcome(store(a, id, RECEIPT, pdf))).isEqualTo("422 confirmed:REQUIRED");
    assertThat(outcome(remove(a, id, old))).isEqualTo("409 ARCHIVED");
    assertThat(events("ARCHIVED_CHANGE_REJECTED")).isEqualTo(1);
    MvcResult added = store(a, id, CONFIRMED, pdf);
    assertThat(JsonPath.<String>read(body(added), "$.removableUntil"))
        .startsWith("2027-01-05T08:00:00");
    String list = body(get(a, path(id)));
    assertThat(JsonPath.<List<Boolean>>read(list, "$.documents[*].removable"))
        .containsExactly(true, false);

    clock.setBerlinTime(LocalDateTime.of(2027, 1, 5, 8, 59));
    a = logInAgain(a);
    assertThat(outcome(remove(a, id, JsonPath.read(body(added), "$.id")))).isEqualTo("204");
    String late = stored(a, id, CONFIRMED);
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 6, 9, 0));
    a = logInAgain(a);
    assertThat(outcome(remove(a, id, late))).isEqualTo("409 ARCHIVED");
    assertThat(documents(id)).isEqualTo(2);
    assertThat(get(a, path(id) + "/" + old).getResponse().getStatus()).isEqualTo(200);
  }

  /** A refusal inside the transaction leaves the same security event as one before it (FR-035). */
  @Test
  @DisplayName("während des Hochladens gekürzt: 409 mit Sicherheitsereignis, nichts gespeichert")
  void archivedMeanwhile() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    doAnswer(
            call -> {
              storeDirectly(
                  id,
                  new Document("status", "ARCHIVED")
                      .append("retention", new Document("reducedAt", Date.from(clock.instant()))));
              return call.callRealMethod();
            })
        .when(limiter)
        .consume(a.id(), UsageKind.SIGNED_DOCUMENT_CHANGE);

    MvcResult refused = store(a, id, RECEIPT, LetterTestFiles.pdf(1, "x"));

    assertThat(outcome(refused)).isEqualTo("409 ARCHIVED");
    assertThat(events("ARCHIVED_CHANGE_REJECTED")).isEqualTo(1);
    assertThat(documents(id)).isZero();
  }

  /** Documents can be added until the first deletion of the retention rules is due. */
  @Test
  @DisplayName("nachreichen bis 31.12. X+3, nicht ab 1.1. X+4 und nicht nach der Kürzung")
  void addableUntilReduction() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String reduced = createMandate(a);
    terminate(a, id);
    terminate(a, reduced);
    storeDirectly(
        reduced,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("reducedAt", Date.from(clock.instant()))));
    byte[] pdf = LetterTestFiles.pdf(1, "x");
    clock.setBerlinTime(LocalDateTime.of(2029, 12, 31, 23, 30));
    a = logInAgain(a);
    assertThat(JsonPath.<Boolean>read(body(get(a, path(id))), "$.addable")).isTrue();
    assertThat(outcome(store(a, id, CONFIRMED, pdf))).isEqualTo("201");
    assertThat(JsonPath.<Boolean>read(body(get(a, path(reduced))), "$.addable")).isFalse();
    assertThat(outcome(store(a, reduced, CONFIRMED, pdf))).isEqualTo("409 ARCHIVED");

    clock.setBerlinTime(LocalDateTime.of(2030, 1, 1, 0, 10));
    a = logInAgain(a);
    assertThat(JsonPath.<Boolean>read(body(get(a, path(id))), "$.addable")).isFalse();
    assertThat(outcome(store(a, id, CONFIRMED, pdf))).isEqualTo("409 ARCHIVED");
  }

  /** Deleting a mandate deletes its documents, not those of others. */
  @Test
  @DisplayName("Fehlanlage und Widerspruch löschen alle Dokumente des Mandats")
  void deletion() throws Exception {
    TrustedPerson a = loggedIn();
    for (String path : List.of("deletion", "objection")) {
      String id = createHandedOver(a, "2026-11-20");
      String other = createMandate(a);
      stored(a, id, CERTIFICATE);
      stored(a, id, RECEIPT);
      stored(a, other, RECEIPT);
      String receipt = "objection".equals(path) ? ",\"receivedOn\":\"2026-11-25\"" : "";

      MvcResult deleted =
          postJson(
              a,
              "/api/mandates/" + id + "/" + path,
              "{\"version\":" + versionOf(a, id) + ",\"confirmed\":true" + receipt + "}");

      assertThat(deleted.getResponse().getStatus()).as(path).isEqualTo(204);
      assertThat(documents(id)).as(path).isZero();
      assertThat(mongo.getCollection("mandates").find(new Document("_id", id)).first())
          .as(path)
          .doesNotContainKey("signedDocumentsRevision");
      assertThat(documents(other)).as(path).isEqualTo(1);
    }
  }

  /** Other modules get signed certificates only, and nothing of marked mandates. */
  @Test
  @DisplayName("SignedCertificates: nur Versicherungsscheine der Version, nichts nach Sperre")
  void publishedCertificates() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createClosedMandate(a);
    String certificate = stored(a, id, CERTIFICATE);
    String receipt = stored(a, id, "{\"kind\":\"RECEIPT\",\"versionNumber\":1}");

    assertThat(certificates.ofVersion(id, 1))
        .singleElement()
        .satisfies(found -> {
          assertThat(found.id()).isEqualTo(certificate);
          assertThat(found.mediaType()).isEqualTo("application/pdf");
        });
    assertThat(certificates.ofVersion(id, 2)).isEmpty();
    assertThat(certificates.ofVersion("x".repeat(22), 1)).isEmpty();
    assertThat(certificates.read(id, certificate).orElseThrow().content())
        .isEqualTo(get(a, path(id) + "/" + certificate).getResponse().getContentAsByteArray());
    assertThat(certificates.read(id, receipt)).isEmpty();
    storeDirectly(
        id, new Document("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    assertThat(certificates.ofVersion(id, 1)).isEmpty();
    assertThat(certificates.read(id, certificate)).isEmpty();
  }
}

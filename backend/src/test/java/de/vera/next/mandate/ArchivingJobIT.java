package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.ArchivingJob;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;

/** Integration tests of the archiving run (tasks.md T085; US5 scenario 4; FR-065; research R18). */
class ArchivingJobIT extends MandateIntegrationTest {

  @Autowired private ArchivingJob job;

  /**
   * Creates a mandate terminated with receipt on 1 March 2026, ending on 31 December 2026.
   *
   * @param person the person
   * @return the public ID
   * @throws Exception if a request fails
   */
  private String terminated(TrustedPerson person) throws Exception {
    String id = createMandate(person);
    int status =
        person
            .browser()
            .send(
                post("/api/mandates/" + id + "/termination")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"version\":0,\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}"))
            .getResponse()
            .getStatus();
    assertThat(status).isEqualTo(200);
    return id;
  }

  /**
   * Stored status of a mandate.
   *
   * @param id the mandate
   * @return the status
   */
  private String storedStatus(String id) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    return mandate.getString("status");
  }

  /** Scenario 4: from 1 January the mandate is archived, also before the run; the run stores it. */
  @Test
  @DisplayName("ab 1.1. wirksam archiviert, auch ohne Lauf; Lauf speichert mit Auslöser System")
  void archivesAfterTurnOfYear() throws Exception {
    TrustedPerson a = loggedIn();
    String id = terminated(a);
    String notDue = createMandate(a);
    assertThat(job.run()).isZero();

    clock.setBerlinTime(LocalDateTime.of(2027, 1, 1, 0, 30));
    TrustedPerson again = logInAgain(a);
    String before = body(get(again, "/api/mandates/" + id));

    assertThat((String) JsonPath.read(before, "$.status")).isEqualTo("ARCHIVED");
    assertThat(storedStatus(id)).isEqualTo("ACTIVE");
    assertThat(job.run()).isEqualTo(1);
    assertThat(storedStatus(id)).isEqualTo("ARCHIVED");
    assertThat(storedStatus(notDue)).isEqualTo("ACTIVE");
    Document entry =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "ARCHIVED"))
            .first();
    assertThat(entry).isNotNull();
    assertThat(entry.containsKey("actorId")).isFalse();
    assertThat(entry.getList("fields", String.class)).containsExactly("status");
  }

  /**
   * Mandates of a locked account stay unchanged by the lock and are archived by the run as before
   * (003 tasks.md T023, US1-3, SC-004).
   */
  @Test
  @DisplayName("Mandate gesperrter Konten bleiben erhalten und werden weiter archiviert")
  void archivesMandatesOfLockedAccounts() throws Exception {
    TrustedPerson a = loggedIn();
    String id = terminated(a);
    Document before = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", a.id().value()),
            new Document(
                "$set",
                new Document(
                    "lock",
                    new Document("lockedAt", java.util.Date.from(clock.instant()))
                        .append("lockedBy", "OPERATOR")
                        .append("note", "Verdacht"))));
    assertThat(mongo.getCollection("mandates").find(new Document("_id", id)).first())
        .isEqualTo(before);

    clock.setBerlinTime(LocalDateTime.of(2027, 1, 1, 0, 30));

    assertThat(job.run()).isEqualTo(1);
    assertThat(storedStatus(id)).isEqualTo("ARCHIVED");
  }

  /** The run is idempotent. */
  @Test
  @DisplayName("wiederholter Lauf ändert nichts mehr")
  void idempotent() throws Exception {
    TrustedPerson a = loggedIn();
    String id = terminated(a);
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 2, 3, 0));

    assertThat(job.run()).isEqualTo(1);
    assertThat(job.run()).isZero();
    assertThat(count("change_log", new Document("subjectId", id).append("action", "ARCHIVED")))
        .isEqualTo(1);
  }

  /** Two instances running at the same time archive each mandate once. */
  @Test
  @DisplayName("gleichzeitig auf zwei Instanzen ohne Doppeleintrag")
  void parallelRuns() throws Exception {
    TrustedPerson a = loggedIn();
    List<String> ids = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      ids.add(terminated(a));
    }
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 1, 1, 0));
    List<Callable<Integer>> runs = List.of(job::run, job::run);

    int archived = 0;
    try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
      for (Future<Integer> run : pool.invokeAll(runs)) {
        archived += run.get();
      }
    }

    assertThat(archived).isEqualTo(5);
    assertThat(count("change_log", new Document("action", "ARCHIVED"))).isEqualTo(5);
    assertThat(ids).allMatch(id -> storedStatus(id).equals("ARCHIVED"));
  }

  /**
   * The run starts with the application and then every hour.
   *
   * @throws Exception if the methods are missing
   */
  @Test
  @DisplayName("Lauf beim Start und stündlich")
  void scheduled() throws Exception {
    Method atStart = ArchivingJob.class.getDeclaredMethod("atStart");
    Method hourly = ArchivingJob.class.getDeclaredMethod("hourly");

    assertThat(atStart.getAnnotation(EventListener.class).value())
        .containsExactly(ApplicationReadyEvent.class);
    assertThat(hourly.getAnnotation(Scheduled.class).cron()).isEqualTo("0 5 * * * *");
  }
}

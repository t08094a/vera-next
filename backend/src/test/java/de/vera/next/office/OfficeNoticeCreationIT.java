package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.util.AopTestUtils.getUltimateTargetObject;

import de.vera.next.audit.ChangeLog;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.VersionClosed;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

/** Closing a version reports it to the office (046 FR-005, FR-008, SC-001; plan T-G5). */
@Import(OfficeNoticeCreationIT.FailingListener.class)
class OfficeNoticeCreationIT extends OfficeIntegrationTest {

  @MockitoSpyBean private ChangeLog changeLog;
  @Autowired private FailingListener listener;

  /** One notice per closed version with its kind. */
  @Test
  @DisplayName("je Abschluss genau eine Meldung: neu, Erhöhung, Reduzierung, Datenänderung")
  void onePerClosing() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    assertThat(stored()).isEmpty();
    closeVersion(person, id);

    openVersion(person, id);
    String position = addGeneralPosition(person, id, versionOf(person, id), "deadStock", "1000.00");
    assertThat(stored()).as("Öffnen und Bearbeiten melden nichts").hasSize(1);
    closeVersion(person, id);
    openVersion(person, id);
    removePosition(person, id, position, versionOf(person, id));
    closeVersion(person, id);
    openVersion(person, id);
    updateMandate(person, id, versionOf(person, id), MandateTestData.named("Umbenannt-Testhof"));
    closeVersion(person, id);

    assertThat(kinds()).containsExactly("NEW_MANDATE", "INCREASE", "DECREASE", "DATA_CHANGE");
    assertThat(stored().stream().map(notice -> notice.getInteger("versionNumber")))
        .containsExactly(1, 2, 3, 4);
    assertThat(stored()).allMatch(notice -> id.equals(notice.getString("mandateId")));
    assertThat(stored()).allMatch(notice -> "NEW".equals(notice.getString("status")));
  }

  /** Version 1 of a mandate of the old system has a kind of its own. */
  @Test
  @DisplayName("Übernahme aus dem Altsystem heißt nicht „Neues Mandat“")
  void takenOver() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    storeDirectly(id, new Document("openVersion.takenOver", true));

    MvcResult closed =
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":" + versionOf(person, id) + "}");

    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
    assertThat(kinds()).containsExactly("TAKEN_OVER");
  }

  /** A notice holds only the reference and its state (FR-008). */
  @Test
  @DisplayName("die Meldung speichert keine Mandatsinhalte")
  void noContents() throws Exception {
    TrustedPerson person = loggedIn();
    createClosedMandate(person);

    assertThat(stored().getFirst().keySet())
        .containsExactlyInAnyOrder(
            "_id", "mandateId", "versionNumber", "kind", "occurredAt", "status");
  }

  /** A failed closing leaves no notice. */
  @Test
  @DisplayName("scheitert der Abschluss, gibt es keine Meldung")
  void noNoticeWithoutVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    long version = versionOf(person, id);
    ChangeLog target = getUltimateTargetObject(changeLog);

    doThrow(new IllegalStateException("injected")).when(target).record(any());
    MvcResult failed = close(person, id, version);
    reset(target);

    assertThat(failed.getResponse().getStatus()).isEqualTo(500);
    assertThat(stored()).isEmpty();
    assertThat(count("mandate_versions", new Document("mandateId", id))).isZero();
  }

  /** A closing that cannot be reported does not happen. */
  @Test
  @DisplayName("scheitert die Meldung, gibt es keine Version")
  void noVersionWithoutNotice() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    long version = versionOf(person, id);

    listener.failing = true;
    MvcResult failed;
    try {
      failed = close(person, id, version);
    } finally {
      listener.failing = false;
    }

    assertThat(failed.getResponse().getStatus()).isEqualTo(500);
    assertThat(stored()).isEmpty();
    assertThat(count("mandate_versions", new Document("mandateId", id))).isZero();
    assertThat(close(person, id, version).getResponse().getStatus()).isEqualTo(200);
    assertThat(kinds()).isEqualTo(List.of("NEW_MANDATE"));
  }

  /**
   * Closes version 1.
   *
   * @param person the owner
   * @param id the mandate
   * @param version the version of the mandate
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  private MvcResult close(TrustedPerson person, String id, long version) throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/versions/open/close",
        "{\"version\":%d,\"documentsHandedOverOn\":\"%s\"}".formatted(version, berlinToday()));
  }

  /** Fails like a store that cannot be reached, in the transaction of the closing. */
  @TestConfiguration
  static class FailingListener {

    private volatile boolean failing;

    /**
     * Fails if asked to.
     *
     * @param closed the event
     */
    @EventListener
    void on(VersionClosed closed) {
      if (failing) {
        throw new IllegalStateException("injected");
      }
    }
  }
}

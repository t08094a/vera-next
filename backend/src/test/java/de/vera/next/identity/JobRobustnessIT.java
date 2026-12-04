package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.identity.internal.invitation.InvitationAttemptLimit;
import de.vera.next.identity.internal.registration.ApprovalService;
import de.vera.next.identity.internal.registration.RegistrationExpiryJob;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Robustness of the hourly job of the account creation (second code review of 2026-12-04, findings
 * 5 and 6).
 */
class JobRobustnessIT extends RegistrationIntegrationTest {

  @MockitoSpyBean private ApprovalService approvalsSpy;

  @MockitoSpyBean private InvitationAttemptLimit attemptLimitSpy;

  @MockitoSpyBean private SecurityEvents eventsSpy;

  @Autowired private RegistrationExpiryJob job;

  /** A failing step does not stop the following ones, and the job does not throw. */
  @Test
  @DisplayName("ein scheiternder Schritt hält die folgenden nicht auf")
  void failingStepDoesNotStopOthers() {
    doThrow(new IllegalStateException("broken")).when(approvalsSpy).rejectOverdue();

    assertThatCode(job::run).doesNotThrowAnyException();

    verify(attemptLimitSpy).summarizeEndedWindows();
  }

  /** A summary that could not be recorded is written by a later run. */
  @Test
  @DisplayName("nicht geschriebene Zusammenfassung der Bremse wird nachgeholt")
  void lostSummaryIsRetried() {
    mongo
        .getCollection("invitation_attempts")
        .insertOne(
            new Document("_id", "2000-01-01T00")
                .append("limitReported", true)
                .append("rejectedDuringLimit", 3));
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.INVITATION_INSTANCE_LIMIT_ENDED, new RuntimeException("down")))
        .doCallRealMethod()
        .when(eventsSpy)
        .require(
            eq(SecurityEventType.INVITATION_INSTANCE_LIMIT_ENDED),
            any(),
            anyList(),
            anyMap(),
            any(),
            any());

    assertThat(attemptLimitSpy.summarizeEndedWindows()).isZero();
    assertThat(attemptLimitSpy.summarizeEndedWindows()).isEqualTo(1);
    assertThat(events("INVITATION_INSTANCE_LIMIT_ENDED")).isEqualTo(1);
  }

  /**
   * A limit event that could not be written is written by the next wrong code, and the hour is
   * summarized even without it (review of PR #3).
   */
  @Test
  @DisplayName("nicht geschriebenes Ereignis der Obergrenze wird nachgeholt")
  void lostLimitEventIsRetried() {
    String hour =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH")
            .format(ZonedDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
    mongo
        .getCollection("invitation_attempts")
        .insertOne(new Document("_id", hour).append("failures", 99));
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.INVITATION_INSTANCE_LIMIT_REACHED, new RuntimeException("down")))
        .doCallRealMethod()
        .when(eventsSpy)
        .require(
            eq(SecurityEventType.INVITATION_INSTANCE_LIMIT_REACHED),
            any(),
            anyList(),
            anyMap(),
            any(),
            any());

    attemptLimitSpy.wrongCode();
    assertThat(events("INVITATION_INSTANCE_LIMIT_REACHED")).isZero();
    attemptLimitSpy.wrongCode();

    assertThat(events("INVITATION_INSTANCE_LIMIT_REACHED")).isEqualTo(1);
  }
}

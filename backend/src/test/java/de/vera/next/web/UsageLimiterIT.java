package de.vera.next.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;

import de.vera.next.ApplicationConfiguration;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimitExceededException;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.TestClock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Usage limits per trusted person (tasks.md T029, FR-056, data-model.md: usage_limits), as module
 * test of {@code web} with {@link SecurityEventLog} replaced (constitution VII).
 */
@ApplicationModuleTest
@Import(ApplicationConfiguration.class)
class UsageLimiterIT {

  @Autowired private UsageLimiter limiter;

  @Autowired private TestClock clock;

  @Autowired private TransactionTemplate transactions;

  @Autowired private MongoTemplate mongo;

  @MockitoBean private SecurityEventLog events;

  private final UserId user = UserId.random();

  /**
   * Connects the context to the test database as the restricted application user.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /**
   * Starts each test on 29 November 2030, 10:00 in Berlin (after the real time, so TTL does not
   * remove counters), with an empty database.
   */
  @BeforeEach
  void reset() {
    MongoTestSupport.resetDatabase();
    clock.setBerlinTime(LocalDateTime.of(2030, 11, 29, 10, 0));
  }

  /** Ten manual creations per calendar day; the eleventh is rejected and recorded. */
  @Test
  @DisplayName("10 Anlagen je Tag, die 11. abgewiesen mit Ereignis")
  void limitsCreationsPerDay() {
    consumeCommitted(UsageKind.MANDATE_CREATE, 10);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.MANDATE_CREATE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    verify(events)
        .record(
            argThat(event ->
                event.type() == SecurityEventType.USAGE_LIMIT_EXCEEDED
                    && user.equals(event.userId())));
  }

  /**
   * Ten invitation codes per administrator and calendar day in Berlin, revoked ones included (002
   * FR-007); the next day counts anew. Runs after the real date, because the TTL monitor of the
   * database removes counters by real time.
   */
  @Test
  @DisplayName("10 Einladungscodes je Kalendertag, der 11. abgewiesen, am Folgetag wieder möglich")
  void limitsInvitationCodesPerCalendarDay() {
    clock.setBerlinTime(LocalDateTime.of(2030, 3, 4, 23, 30));
    consumeCommitted(UsageKind.INVITATION_CREATE, 10);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.INVITATION_CREATE, 1))
        .isInstanceOf(UsageLimitExceededException.class);

    clock.setBerlinTime(LocalDateTime.of(2030, 3, 5, 0, 1));
    consumeCommitted(UsageKind.INVITATION_CREATE, 1);
  }

  /** Ten reset codes and ten locks per administrator and calendar day (003 FR-015). */
  @Test
  @DisplayName(
      "je 10 Rücksetzcodes und Sperren je Kalendertag, getrennt gezählt, am Folgetag wieder möglich")
  void limitsResetCodesAndLocksPerCalendarDay() {
    clock.setBerlinTime(LocalDateTime.of(2030, 3, 4, 23, 30));
    consumeCommitted(UsageKind.RESET_CODE_CREATE, 10);
    consumeCommitted(UsageKind.ACCOUNT_LOCK, 10);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.RESET_CODE_CREATE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    assertThatThrownBy(() -> consumeCommitted(UsageKind.ACCOUNT_LOCK, 1))
        .isInstanceOf(UsageLimitExceededException.class);

    clock.setBerlinTime(LocalDateTime.of(2030, 3, 5, 0, 1));
    consumeCommitted(UsageKind.RESET_CODE_CREATE, 1);
    consumeCommitted(UsageKind.ACCOUNT_LOCK, 1);
  }

  /** 500 changes of the catalog of position templates per calendar day (037 FR-019). */
  @Test
  @DisplayName("037: 500 Änderungen am Katalog der Vorlagen je Tag, die 501. abgewiesen")
  void limitsTemplateChanges() {
    consumeCommitted(UsageKind.TEMPLATE_CHANGE, 500);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.TEMPLATE_CHANGE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    consumeCommitted(UsageKind.POSITION_CHANGE, 1);
  }

  /** 50 publications of texts of the annexes per calendar day (041 FR-013). */
  @Test
  @DisplayName("041: 50 Veröffentlichungen von Anlagentexten je Tag, die 51. abgewiesen")
  void limitsAnnexTexts() {
    consumeCommitted(UsageKind.ANNEX_TEXT_PUBLISH, 50);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.ANNEX_TEXT_PUBLISH, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    consumeCommitted(UsageKind.TEMPLATE_CHANGE, 1);
  }

  /**
   * A hundred changes of letters per calendar day, counted apart from the changes of the mandate
   * (030 FR-025).
   */
  @Test
  @DisplayName("030: 100 Änderungen an Schreiben je Tag, die 101. abgewiesen, Änderungen unberührt")
  void limitsLetterChanges() {
    consumeCommitted(UsageKind.LETTER_CHANGE, 100);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.LETTER_CHANGE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    verify(events).record(argThat(event -> event.type() == SecurityEventType.USAGE_LIMIT_EXCEEDED));
    consumeCommitted(UsageKind.MANDATE_CHANGE, 20);

    clock.setBerlinTime(LocalDateTime.of(2030, 11, 30, 0, 1));
    consumeCommitted(UsageKind.LETTER_CHANGE, 1);
  }

  /**
   * A hundred changes of signed documents per calendar day, apart from the letters (044 FR-036).
   */
  @Test
  @DisplayName("044: 100 Vorgänge an Dokumenten je Tag, der 101. abgewiesen, Schreiben unberührt")
  void limitsSignedDocumentChanges() {
    consumeCommitted(UsageKind.SIGNED_DOCUMENT_CHANGE, 100);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.SIGNED_DOCUMENT_CHANGE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    consumeCommitted(UsageKind.LETTER_CHANGE, 1);

    clock.setBerlinTime(LocalDateTime.of(2030, 11, 30, 0, 1));
    consumeCommitted(UsageKind.SIGNED_DOCUMENT_CHANGE, 1);
  }

  /**
   * Sixty searches per 10 minutes, counted apart from the reads (026 FR-017); a new window counts
   * anew.
   */
  @Test
  @DisplayName("026: 60 Suchen je 10 Minuten, die 61. abgewiesen mit Ereignis, Abrufe unberührt")
  void limitsPositionSearches() {
    consumeCommitted(UsageKind.POSITION_SEARCH, 60);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.POSITION_SEARCH, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    verify(events).record(argThat(event -> event.type() == SecurityEventType.USAGE_LIMIT_EXCEEDED));
    consumeCommitted(UsageKind.MANDATE_READ, 300);

    clock.advance(Duration.ofMinutes(10));
    consumeCommitted(UsageKind.POSITION_SEARCH, 1);
  }

  /** 300 lists per 10 minutes, counted apart from the opened mandates (028 FR-018). */
  @Test
  @DisplayName("028: 300 Listen je 10 Minuten, die 301. abgewiesen mit Ereignis, Öffnen unberührt")
  void limitsMandateLists() {
    consumeCommitted(UsageKind.MANDATE_LIST, 300);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.MANDATE_LIST, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    verify(events).record(argThat(event -> event.type() == SecurityEventType.USAGE_LIMIT_EXCEEDED));
    consumeCommitted(UsageKind.MANDATE_READ, 300);
    assertThatThrownBy(() -> consumeCommitted(UsageKind.MANDATE_READ, 1))
        .isInstanceOf(UsageLimitExceededException.class);

    clock.advance(Duration.ofMinutes(10));
    consumeCommitted(UsageKind.MANDATE_LIST, 1);
  }

  /** 600 reads of the office per 10 minutes, 500 changes and 100 answers per day (046 FR-017). */
  @Test
  @DisplayName("046: 600 Abrufe je 10 Minuten, 500 Änderungen und 100 Antworten je Tag")
  void limitsOffice() {
    consumeCommitted(UsageKind.OFFICE_READ, 600);
    consumeCommitted(UsageKind.OFFICE_CHANGE, 500);
    consumeCommitted(UsageKind.QUERY_ANSWER, 100);

    for (UsageKind kind :
        java.util.List.of(UsageKind.OFFICE_READ, UsageKind.OFFICE_CHANGE, UsageKind.QUERY_ANSWER)) {
      assertThatThrownBy(() -> consumeCommitted(kind, 1))
          .isInstanceOf(UsageLimitExceededException.class);
    }
    clock.advance(Duration.ofMinutes(10));
    consumeCommitted(UsageKind.OFFICE_READ, 1);
    assertThatThrownBy(() -> consumeCommitted(UsageKind.OFFICE_CHANGE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
  }

  /** 300 checks of certificates and 20 failed ones per 10 minutes (047 FR-017). */
  @Test
  @DisplayName("047: 300 Prüfungen und 20 nicht passende je 10 Minuten")
  void limitsCertificateChecks() {
    consumeCommitted(UsageKind.CERTIFICATE_CHECK, 300);
    consumeCommitted(UsageKind.CERTIFICATE_CHECK_FAILED, 20);

    for (UsageKind kind :
        java.util.List.of(UsageKind.CERTIFICATE_CHECK, UsageKind.CERTIFICATE_CHECK_FAILED)) {
      assertThatThrownBy(() -> consumeCommitted(kind, 1))
          .isInstanceOf(UsageLimitExceededException.class);
    }
    clock.advance(Duration.ofMinutes(10));
    consumeCommitted(UsageKind.CERTIFICATE_CHECK, 1);
    consumeCommitted(UsageKind.CERTIFICATE_CHECK_FAILED, 1);
  }

  /** 50 proposals per day and 60 evaluations per 10 minutes (048 FR-003, FR-024). */
  @Test
  @DisplayName("048: 50 Vorschläge je Tag, 60 Auswertungen je 10 Minuten")
  void limitsProposals() {
    consumeCommitted(UsageKind.TEMPLATE_PROPOSAL, 50);
    consumeCommitted(UsageKind.OTHER_POSITIONS_READ, 60);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.OTHER_POSITIONS_READ, 1))
        .isInstanceOf(UsageLimitExceededException.class);
    clock.advance(Duration.ofMinutes(10));
    consumeCommitted(UsageKind.OTHER_POSITIONS_READ, 1);
    assertThatThrownBy(() -> consumeCommitted(UsageKind.TEMPLATE_PROPOSAL, 1))
        .isInstanceOf(UsageLimitExceededException.class);
  }

  /** 50 changes of transfers per day and 300 reads per 10 minutes (049 FR-021). */
  @Test
  @DisplayName("049: 50 Änderungen an Übergaben je Tag und 300 Abrufe je 10 Minuten")
  void limitsTransfers() {
    consumeCommitted(UsageKind.TRANSFER_CHANGE, 50);
    consumeCommitted(UsageKind.TRANSFER_READ, 300);

    for (UsageKind kind : java.util.List.of(UsageKind.TRANSFER_CHANGE, UsageKind.TRANSFER_READ)) {
      assertThatThrownBy(() -> consumeCommitted(kind, 1))
          .isInstanceOf(UsageLimitExceededException.class);
    }
    clock.advance(Duration.ofMinutes(10));
    consumeCommitted(UsageKind.TRANSFER_READ, 1);
    assertThatThrownBy(() -> consumeCommitted(UsageKind.TRANSFER_CHANGE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
  }

  /** 20 questions and 100 replies per day and 300 reads per 10 minutes (050 FR-021). */
  @Test
  @DisplayName("050: 20 Fragen und 100 Beiträge je Tag, 300 Abrufe je 10 Minuten")
  void limitsQuestions() {
    consumeCommitted(UsageKind.QUESTION_ASK, 20);
    consumeCommitted(UsageKind.QUESTION_REPLY, 100);
    consumeCommitted(UsageKind.QUESTION_READ, 300);

    for (UsageKind kind :
        java.util.List.of(
            UsageKind.QUESTION_ASK, UsageKind.QUESTION_REPLY, UsageKind.QUESTION_READ)) {
      assertThatThrownBy(() -> consumeCommitted(kind, 1))
          .isInstanceOf(UsageLimitExceededException.class);
    }
    clock.advance(Duration.ofMinutes(10));
    consumeCommitted(UsageKind.QUESTION_READ, 1);
    assertThatThrownBy(() -> consumeCommitted(UsageKind.QUESTION_ASK, 1))
        .isInstanceOf(UsageLimitExceededException.class);
  }

  /** Twenty changes per calendar day. */
  @Test
  @DisplayName("20 Änderungen je Tag")
  void limitsChangesPerDay() {
    consumeCommitted(UsageKind.MANDATE_CHANGE, 20);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.MANDATE_CHANGE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
  }

  /** 300 reads per 10 minutes; the next window starts fresh. */
  @Test
  @DisplayName("300 Abrufe je 10 Minuten, danach neues Zeitfenster")
  void limitsReadsPerTenMinutes() {
    for (int i = 0; i < 300; i++) {
      limiter.consume(user, UsageKind.MANDATE_READ);
    }

    assertThatThrownBy(() -> limiter.consume(user, UsageKind.MANDATE_READ))
        .isInstanceOf(UsageLimitExceededException.class);
    clock.advance(Duration.ofMinutes(10));
    limiter.consume(user, UsageKind.MANDATE_READ);
  }

  /** A day is the calendar day in Europe/Berlin, also around midnight UTC. */
  @Test
  @DisplayName("Kalendertag Europe/Berlin")
  void usesBerlinCalendarDay() {
    clock.setBerlinTime(LocalDateTime.of(2030, 11, 29, 23, 59));
    consumeCommitted(UsageKind.MANDATE_CREATE, 10);

    clock.setBerlinTime(LocalDateTime.of(2030, 11, 30, 0, 1));
    consumeCommitted(UsageKind.MANDATE_CREATE, 10);

    assertThatThrownBy(() -> consumeCommitted(UsageKind.MANDATE_CREATE, 1))
        .isInstanceOf(UsageLimitExceededException.class);
  }

  /** Uses in a rolled back transaction do not count (only effective changes count). */
  @Test
  @DisplayName("nur wirksam gespeicherte Vorgänge zählen")
  void countsOnlyCommittedUses() {
    for (int i = 0; i < 15; i++) {
      try {
        transactions.executeWithoutResult(status -> {
          limiter.consume(user, UsageKind.MANDATE_CREATE);
          throw new IllegalStateException("simulated failure of the change");
        });
      } catch (IllegalStateException expected) {
        // the business change failed, so the use must not count
      }
    }

    consumeCommitted(UsageKind.MANDATE_CREATE, 10);
  }

  /** The rejected use itself changes nothing. */
  @Test
  @DisplayName("abgewiesener Vorgang ändert nichts")
  void rejectionChangesNothing() {
    consumeCommitted(UsageKind.MANDATE_CREATE, 10);
    long before = counterValue();

    assertThatThrownBy(() -> consumeCommitted(UsageKind.MANDATE_CREATE, 1))
        .isInstanceOf(UsageLimitExceededException.class);

    assertThat(counterValue()).isEqualTo(before);
  }

  /** The check before a creation counts nothing and rejects only at the limit (research R8). */
  @Test
  @DisplayName("Vorabprüfung zählt nicht und weist erst an der Grenze ab")
  void checksWithoutCounting() {
    limiter.requireAvailable(user, UsageKind.MANDATE_CREATE);
    consumeCommitted(UsageKind.MANDATE_CREATE, 9);
    limiter.requireAvailable(user, UsageKind.MANDATE_CREATE);
    assertThat(counterValue()).isEqualTo(9);

    consumeCommitted(UsageKind.MANDATE_CREATE, 1);

    assertThatThrownBy(() -> limiter.requireAvailable(user, UsageKind.MANDATE_CREATE))
        .isInstanceOf(UsageLimitExceededException.class);
    assertThat(counterValue()).isEqualTo(10);
  }

  /** Limits are per trusted person. */
  @Test
  @DisplayName("Grenzen gelten je Vertrauensperson")
  void limitsPerPerson() {
    consumeCommitted(UsageKind.MANDATE_CREATE, 10);

    transactions.executeWithoutResult(
        status -> limiter.consume(UserId.random(), UsageKind.MANDATE_CREATE));
  }

  /** Counters expire by themselves (TTL index). */
  @Test
  @DisplayName("Zähler laufen per TTL ab")
  void countersExpire() {
    consumeCommitted(UsageKind.MANDATE_CREATE, 1);

    List<Document> ttl = new ArrayList<>();
    mongo
        .getCollection("usage_limits")
        .listIndexes()
        .forEach(index -> {
          if (index.containsKey("expireAfterSeconds")) {
            ttl.add(index);
          }
        });
    Document counter = mongo.getCollection("usage_limits").find().first();

    assertThat(ttl).isNotEmpty();
    assertThat(counter).isNotNull();
    assertThat(counter.get("expireAt")).isNotNull();
  }

  /**
   * Counts uses, each in its own committed transaction.
   *
   * @param kind the kind of use
   * @param times how often
   */
  private void consumeCommitted(UsageKind kind, int times) {
    for (int i = 0; i < times; i++) {
      transactions.executeWithoutResult(status -> limiter.consume(user, kind));
    }
  }

  /**
   * Reads the stored count of the only counter.
   *
   * @return the count
   */
  private long counterValue() {
    Document counter = mongo.getCollection("usage_limits").find().first();
    assertThat(counter).isNotNull();
    return counter.get("count", Number.class).longValue();
  }

  /** Adjustable clock instead of the system clock. */
  @TestConfiguration
  static class Time {

    /**
     * The adjustable clock.
     *
     * @return the clock
     */
    @Bean
    @Primary
    TestClock testClock() {
      return TestClock.atBerlinTime(LocalDateTime.of(2030, 11, 29, 10, 0));
    }
  }

  /** A use given back after midnight is taken from the day it was counted on (review of PR #3). */
  @Test
  @DisplayName("Rückgabe nach Mitternacht trifft den Tag der Zählung")
  void releasesTheCountedDay() {
    clock.setBerlinTime(LocalDateTime.of(2030, 11, 29, 23, 59, 59));
    Instant counted = limiter.consume(user, UsageKind.INVITATION_CREATE);
    clock.advance(Duration.ofSeconds(2));
    limiter.consume(user, UsageKind.INVITATION_CREATE);

    limiter.release(user, UsageKind.INVITATION_CREATE, counted);

    assertThat(count("2030-11-29")).isZero();
    assertThat(count("2030-11-30")).isEqualTo(1);
  }

  /**
   * Reads a daily counter of the invitation codes.
   *
   * @param day the calendar day
   * @return the count, 0 without counter
   */
  private int count(String day) {
    Document counter =
        mongo
            .getCollection("usage_limits")
            .find(new Document("_id", user + ":INVITATION_CREATE:" + day))
            .first();
    return counter == null ? 0 : counter.get("count", Number.class).intValue();
  }
}

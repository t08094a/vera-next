package de.vera.next.question.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.RequestOrigin;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Security events of the questions (050 FR-018, data-model.md „Sicherheitsereignisse“). They name
 * accounts, questions and mandates by ID only.
 */
@Component
class QuestionEvents {

  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param events log of security events
   * @param clock time source
   */
  QuestionEvents(SecurityEventLog events, Clock clock) {
    this.events = events;
    this.clock = clock;
  }

  /** What happened to a question. */
  enum Action {
    /** It was asked. */
    ASKED,
    /** The trusted person wrote again. */
    REPLIED,
    /** The office wrote. */
    ANSWERED,
    /** It was closed. */
    CLOSED
  }

  /**
   * Records that the office reads questions, before anything is returned.
   *
   * @param reader who reads
   * @param questions the questions
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if it is not recorded
   */
  void read(UserId reader, List<Question> questions) {
    events.record(event(reader, SecurityEventType.QUESTIONS_READ, questions, Map.of()));
  }

  /**
   * Records a change in its transaction.
   *
   * @param by who acts
   * @param action what happened
   * @param question the question
   */
  void changed(UserId by, Action action, Question question) {
    events.recordInTransaction(
        event(
            by,
            SecurityEventType.QUESTION_CHANGED,
            List.of(question),
            Map.of(SecurityEvent.DETAIL_ACTION, action.name())));
  }

  /**
   * Builds an event.
   *
   * @param user who acts
   * @param type the type
   * @param questions the questions, named together with their mandates
   * @param details constants only
   * @return the event
   */
  private SecurityEvent event(
      UserId user, SecurityEventType type, List<Question> questions, Map<String, String> details) {
    return new SecurityEvent(
        clock.instant(),
        type,
        user,
        RequestOrigin.sourceAddress(),
        CorrelationIds.current(),
        questions.stream().flatMap(QuestionEvents::subjects).distinct().toList(),
        null,
        details,
        null);
  }

  /**
   * The IDs of a question and its mandate.
   *
   * @param question the question
   * @return the IDs
   */
  private static Stream<String> subjects(Question question) {
    Question.Mandate mandate = question.mandate();
    return mandate == null ? Stream.of(question.id()) : Stream.of(question.id(), mandate.id());
  }
}

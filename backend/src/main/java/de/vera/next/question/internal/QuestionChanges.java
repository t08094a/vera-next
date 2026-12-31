package de.vera.next.question.internal;

import de.vera.next.protection.WrappedDataKey;
import de.vera.next.question.internal.QuestionEvents.Action;
import de.vera.next.question.internal.QuestionInput.NewEntry;
import de.vera.next.question.internal.QuestionInput.NewQuestion;
import de.vera.next.shared.RandomIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Stores questions, entries and closings, each with its security event in one transaction or not at
 * all (050 FR-015, FR-018). Checks neither role nor input; {@link OwnQuestions} and {@link
 * OfficeQuestions} do both first.
 */
@Component
@ConditionalOnWebApplication
class QuestionChanges {

  private final QuestionStore questions;
  private final QuestionTexts texts;
  private final MandateReferences mandates;
  private final QuestionEvents events;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param questions the questions
   * @param texts encryption of the texts
   * @param mandates checks the mandate of a new question
   * @param events security events
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  QuestionChanges(
      QuestionStore questions,
      QuestionTexts texts,
      MandateReferences mandates,
      QuestionEvents events,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.questions = questions;
    this.texts = texts;
    this.mandates = mandates;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Stores a new question; its mandate is checked in the same transaction.
   *
   * @param by the trusted person
   * @param input the checked texts
   * @param mandateId the entered mandate, or {@code null}
   * @return the stored question
   * @throws de.vera.next.shared.ValidationFailedException field {@code mandateId}
   */
  Question ask(UserId by, NewQuestion input, @Nullable String mandateId) {
    return inTransaction(() -> {
      String id = RandomIds.create();
      WrappedDataKey key = texts.newKey();
      Instant now = clock.instant();
      Question question =
          new Question(
              id,
              by,
              mandates.check(by, mandateId),
              QuestionStatus.WAITING,
              key,
              texts.encryptSubject(input.subject(), key, id),
              List.of(
                  new Question.Entry(by, false, now, texts.encryptEntry(input.text(), key, id, 0))),
              now,
              now,
              now,
              false);
      questions.insert(question);
      events.changed(by, Action.ASKED, question);
      return question;
    });
  }

  /**
   * Adds an entry.
   *
   * @param id the question
   * @param accessible which questions the person may change
   * @param by who writes
   * @param office whether for the office
   * @param input the checked entry
   * @return the changed question
   * @throws ResourceNotAccessibleException if there is no such question for the person
   * @throws de.vera.next.shared.StateConflictException {@code QUESTION_CLOSED}, {@code
   *     QUESTION_CHANGED} or {@code TOO_MANY_ENTRIES}
   */
  Question write(
      String id, Predicate<Question> accessible, UserId by, boolean office, NewEntry input) {
    return change(
        id,
        accessible,
        input.seenEntries(),
        by,
        office ? Action.ANSWERED : Action.REPLIED,
        question ->
            question.with(
                new Question.Entry(
                    by,
                    office,
                    clock.instant(),
                    texts.encryptEntry(
                        input.text(), question.dataKey(), id, question.entries().size()))));
  }

  /**
   * Closes a question.
   *
   * @param id the question
   * @param accessible which questions the person may change
   * @param by who closes it
   * @param office whether for the office
   * @param seenEntries how many entries the person saw
   * @return the closed question
   * @throws ResourceNotAccessibleException if there is no such question for the person
   * @throws de.vera.next.shared.StateConflictException {@code QUESTION_CLOSED}, {@code
   *     QUESTION_CHANGED} or {@code QUESTION_UNANSWERED}
   */
  Question close(
      String id, Predicate<Question> accessible, UserId by, boolean office, int seenEntries) {
    return change(
        id,
        accessible,
        seenEntries,
        by,
        Action.CLOSED,
        question -> question.closed(office, clock.instant()));
  }

  /**
   * Changes a question, starting from its state in the transaction.
   *
   * @param id the question
   * @param accessible which questions the person may change
   * @param seenEntries how many entries the person saw
   * @param by who acts
   * @param action the recorded action
   * @param step the change
   * @return the changed question
   */
  private Question change(
      String id,
      Predicate<Question> accessible,
      int seenEntries,
      UserId by,
      Action action,
      UnaryOperator<Question> step) {
    if (!RandomIds.wellFormed(id)) {
      throw new ResourceNotAccessibleException();
    }
    return inTransaction(() -> {
      Question found =
          questions.find(id).filter(accessible).orElseThrow(ResourceNotAccessibleException::new);
      found.requireOpenAndSeen(seenEntries);
      Question changed = step.apply(found);
      questions.replace(changed);
      events.changed(by, action, changed);
      return changed;
    });
  }

  /**
   * Runs a change; repeats it after a write conflict with a concurrent one.
   *
   * @param change the change
   * @return the question afterwards
   */
  private Question inTransaction(Supplier<Question> change) {
    return Objects.requireNonNull(
        TransactionRetries.run(() -> transactions.execute(status -> change.get())));
  }
}

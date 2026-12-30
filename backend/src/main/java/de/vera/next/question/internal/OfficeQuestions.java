package de.vera.next.question.internal;

import de.vera.next.shared.RandomIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;

/**
 * All questions for the logged in member of the office (050 US1, US2). Every operation checks the
 * role and counts towards a limit; reads are recorded before anything is returned (FR-018).
 */
@Service
@ConditionalOnWebApplication
public class OfficeQuestions {

  private final QuestionStore questions;
  private final QuestionChanges changes;
  private final QuestionViews views;
  private final QuestionEvents events;
  private final UsageLimiter limiter;

  /**
   * Creates the service.
   *
   * @param questions the questions
   * @param changes stores changes
   * @param views what is shown
   * @param events security events
   * @param limiter usage limits
   */
  OfficeQuestions(
      QuestionStore questions,
      QuestionChanges changes,
      QuestionViews views,
      QuestionEvents events,
      UsageLimiter limiter) {
    this.questions = questions;
    this.changes = changes;
    this.views = views;
    this.events = events;
    this.limiter = limiter;
  }

  /**
   * Lists the questions with a status (FR-006).
   *
   * @param status the status
   * @param page the page, starting at 0; the last one if it lies behind the end
   * @return the page
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws de.vera.next.shared.ValidationFailedException field {@code page}
   * @throws de.vera.next.shared.UsageLimitExceededException after 600 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public QuestionView.Page<QuestionView.Office> list(QuestionStatus status, int page) {
    UserId reader = readerWithinLimit();
    QuestionInput.page(page);
    long total = questions.countIn(status);
    int shown = OwnQuestions.shownPage(page, total);
    List<Question> found = questions.pageIn(status, shown, OwnQuestions.PAGE_SIZE);
    events.read(reader, found);
    return new QuestionView.Page<>(views.office(found), shown, OwnQuestions.PAGE_SIZE, total);
  }

  /**
   * Counts the waiting questions for the menu (FR-009). Names none and is not recorded as a read.
   *
   * @return the number
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws de.vera.next.shared.UsageLimitExceededException after 600 reads in 10 minutes
   */
  public long countWaiting() {
    readerWithinLimit();
    return questions.countIn(QuestionStatus.WAITING);
  }

  /**
   * Opens a question (FR-007).
   *
   * @param id the question
   * @return question, phone number and entries
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws ResourceNotAccessibleException if there is no such question
   * @throws de.vera.next.shared.UsageLimitExceededException after 600 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public QuestionView.OfficeDetails open(String id) {
    UserId reader = readerWithinLimit();
    if (!RandomIds.wellFormed(id)) {
      throw new ResourceNotAccessibleException();
    }
    Question question = questions.find(id).orElseThrow(ResourceNotAccessibleException::new);
    events.read(reader, List.of(question));
    return views.officeDetails(question);
  }

  /**
   * Answers a question or asks back (FR-008, FR-011).
   *
   * @param id the question
   * @param text the entered text
   * @param seenEntries how many entries the person saw
   * @return the question with the new entry
   * @throws org.springframework.security.access.AccessDeniedException if not of the office
   * @throws de.vera.next.shared.ValidationFailedException fields {@code text}, {@code seenEntries}
   * @throws ResourceNotAccessibleException if there is no such question
   * @throws de.vera.next.shared.StateConflictException {@code QUESTION_CLOSED}, {@code
   *     QUESTION_CHANGED} or {@code TOO_MANY_ENTRIES}
   * @throws de.vera.next.shared.UsageLimitExceededException after 500 changes of the day
   */
  public QuestionView.OfficeDetails answer(
      String id, @Nullable String text, @Nullable Integer seenEntries) {
    UserId member = Participants.office();
    QuestionInput.NewEntry input = QuestionInput.entry(text, seenEntries);
    limiter.consume(member, UsageKind.OFFICE_CHANGE);
    return views.officeDetails(changes.write(id, question -> true, member, true, input));
  }

  /**
   * Closes an answered question for good (FR-013).
   *
   * @param id the question
   * @param seenEntries how many entries the person saw
   * @return the closed question
   * @throws org.springframework.security.access.AccessDeniedException if not of the office
   * @throws de.vera.next.shared.ValidationFailedException field {@code seenEntries}
   * @throws ResourceNotAccessibleException if there is no such question
   * @throws de.vera.next.shared.StateConflictException {@code QUESTION_CLOSED}, {@code
   *     QUESTION_CHANGED} or {@code QUESTION_UNANSWERED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 500 changes of the day
   */
  public QuestionView.OfficeDetails close(String id, @Nullable Integer seenEntries) {
    UserId member = Participants.office();
    int seen = QuestionInput.seenEntries(seenEntries);
    limiter.consume(member, UsageKind.OFFICE_CHANGE);
    return views.officeDetails(changes.close(id, question -> true, member, true, seen));
  }

  /**
   * The caller, after counting a read.
   *
   * @return the account
   */
  private UserId readerWithinLimit() {
    UserId reader = Participants.office();
    limiter.consume(reader, UsageKind.OFFICE_READ);
    return reader;
  }
}

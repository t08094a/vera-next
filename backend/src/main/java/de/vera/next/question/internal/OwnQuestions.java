package de.vera.next.question.internal;

import de.vera.next.shared.RandomIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import java.util.List;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;

/**
 * The questions of the logged in trusted person (050 US1 to US3). Every operation checks the role
 * and counts towards a limit; questions of others behave like unknown ones (FR-004, FR-021).
 */
@Service
@ConditionalOnWebApplication
public class OwnQuestions {

  /** Questions per page. */
  static final int PAGE_SIZE = 50;

  private final QuestionStore questions;
  private final QuestionChanges changes;
  private final QuestionViews views;
  private final UsageLimiter limiter;

  /**
   * Creates the service.
   *
   * @param questions the questions
   * @param changes stores changes
   * @param views what is shown
   * @param limiter usage limits
   */
  OwnQuestions(
      QuestionStore questions, QuestionChanges changes, QuestionViews views, UsageLimiter limiter) {
    this.questions = questions;
    this.changes = changes;
    this.views = views;
    this.limiter = limiter;
  }

  /**
   * Lists the own questions, the last changed first (FR-004).
   *
   * @param page the page, starting at 0; the last one if it lies behind the end
   * @return the page
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ValidationFailedException field {@code page}
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   */
  public QuestionView.Page<QuestionView> list(int page) {
    UserId person = readerWithinLimit();
    QuestionInput.page(page);
    long total = questions.countOf(person);
    int shown = shownPage(page, total);
    List<QuestionView> rows =
        questions.pageOf(person, shown, PAGE_SIZE).stream().map(views::own).toList();
    return new QuestionView.Page<>(rows, shown, PAGE_SIZE, total);
  }

  /**
   * Counts the own questions with news from the office (FR-014).
   *
   * @return the number
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   */
  public long countUnread() {
    return questions.countUnread(readerWithinLimit());
  }

  /**
   * Opens an own question; it then counts as read (FR-014).
   *
   * @param id the question
   * @return question and entries
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if she asked no such question
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   */
  public QuestionView.Details open(String id) {
    UserId person = readerWithinLimit();
    if (!RandomIds.wellFormed(id)) {
      throw new ResourceNotAccessibleException();
    }
    return views.ownDetails(
        questions.open(id, person).orElseThrow(ResourceNotAccessibleException::new));
  }

  /**
   * Asks the office (FR-001 to FR-005).
   *
   * @param subject the entered subject
   * @param text the entered text
   * @param mandateId the chosen mandate, or {@code null}
   * @return the stored question
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ValidationFailedException fields {@code subject}, {@code text} or
   *     {@code mandateId}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 questions of the day
   */
  public QuestionView.Details ask(
      @Nullable String subject, @Nullable String text, @Nullable String mandateId) {
    UserId person = Participants.trustedPerson();
    QuestionInput.NewQuestion input = QuestionInput.question(subject, text);
    limiter.consume(person, UsageKind.QUESTION_ASK);
    return views.ownDetails(changes.ask(person, input, mandateId));
  }

  /**
   * Writes again to an own question (FR-011).
   *
   * @param id the question
   * @param text the entered text
   * @param seenEntries how many entries she saw
   * @return the question with the new entry
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ValidationFailedException fields {@code text}, {@code seenEntries}
   * @throws ResourceNotAccessibleException if she asked no such question
   * @throws de.vera.next.shared.StateConflictException {@code QUESTION_CLOSED}, {@code
   *     QUESTION_CHANGED} or {@code TOO_MANY_ENTRIES}
   * @throws de.vera.next.shared.UsageLimitExceededException after 100 changes of the day
   */
  public QuestionView.Details reply(
      String id, @Nullable String text, @Nullable Integer seenEntries) {
    UserId person = Participants.trustedPerson();
    QuestionInput.NewEntry input = QuestionInput.entry(text, seenEntries);
    limiter.consume(person, UsageKind.QUESTION_REPLY);
    return views.ownDetails(changes.write(id, askedBy(person), person, false, input));
  }

  /**
   * Closes an own question for good (FR-013).
   *
   * @param id the question
   * @param seenEntries how many entries she saw
   * @return the closed question
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ValidationFailedException field {@code seenEntries}
   * @throws ResourceNotAccessibleException if she asked no such question
   * @throws de.vera.next.shared.StateConflictException {@code QUESTION_CLOSED} or {@code
   *     QUESTION_CHANGED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 100 changes of the day
   */
  public QuestionView.Details close(String id, @Nullable Integer seenEntries) {
    UserId person = Participants.trustedPerson();
    int seen = QuestionInput.seenEntries(seenEntries);
    limiter.consume(person, UsageKind.QUESTION_REPLY);
    return views.ownDetails(changes.close(id, askedBy(person), person, false, seen));
  }

  /**
   * The page that is shown for a requested one.
   *
   * @param page the requested page
   * @param total the number of all rows
   * @return the page, or the last one if it lies behind the end
   */
  static int shownPage(int page, long total) {
    return (int) Math.min(page, Math.max(0, total - 1) / PAGE_SIZE);
  }

  /**
   * The caller, after counting a read.
   *
   * @return the account
   */
  private UserId readerWithinLimit() {
    UserId person = Participants.trustedPerson();
    limiter.consume(person, UsageKind.QUESTION_READ);
    return person;
  }

  /**
   * Accepts only the questions of a person.
   *
   * @param person the account
   * @return the condition
   */
  private static Predicate<Question> askedBy(UserId person) {
    return question -> question.askedBy().equals(person);
  }
}

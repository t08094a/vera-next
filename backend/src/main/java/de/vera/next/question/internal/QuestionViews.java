package de.vera.next.question.internal;

import de.vera.next.identity.AccountDirectory;
import de.vera.next.question.internal.QuestionView.Entry;
import de.vera.next.question.internal.QuestionView.Side;
import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.TrustedPersonContact;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Turns stored questions into what each side sees (050 FR-004, FR-006, FR-007, FR-016): decrypts
 * the texts and names the people for the office. Checks no rights and records nothing.
 */
@Component
@ConditionalOnWebApplication
class QuestionViews {

  private final QuestionTexts texts;
  private final AccountDirectory accounts;
  private final TrustedPersonContact trustedPersons;

  /**
   * Creates the component.
   *
   * @param texts decryption of the texts
   * @param accounts user names
   * @param trustedPersons names and phone numbers of the trusted persons
   */
  QuestionViews(
      QuestionTexts texts, AccountDirectory accounts, TrustedPersonContact trustedPersons) {
    this.texts = texts;
    this.accounts = accounts;
    this.trustedPersons = trustedPersons;
  }

  /**
   * An own question in a list.
   *
   * @param question the question
   * @return the row
   */
  QuestionView own(Question question) {
    return new QuestionView(
        question.id(),
        texts.subject(question),
        mandateNumber(question),
        question.status(),
        question.askedAt(),
        question.since(),
        question.changedAt(),
        question.unread());
  }

  /**
   * An opened own question; it never names who answered (FR-016).
   *
   * @param question the question
   * @return question and entries
   */
  QuestionView.Details ownDetails(Question question) {
    return new QuestionView.Details(own(question), entries(question, Map.of()));
  }

  /**
   * Rows of a list of the office.
   *
   * @param questions the questions
   * @return a row for each, in the same order
   */
  List<QuestionView.Office> office(List<Question> questions) {
    Map<UserId, String> names = new HashMap<>();
    return questions.stream()
        .map(question ->
            office(
                question,
                names.computeIfAbsent(
                    question.askedBy(), id -> name(id, trustedPersons.contact(id)))))
        .toList();
  }

  /**
   * A question opened by the office.
   *
   * @param question the question
   * @return question, phone number and entries
   */
  QuestionView.OfficeDetails officeDetails(Question question) {
    Optional<TrustedPersonLine> contact = trustedPersons.contact(question.askedBy());
    Map<UserId, String> authors =
        accounts.usernames(
            question.entries().stream()
                .filter(Question.Entry::office)
                .map(Question.Entry::by)
                .collect(Collectors.toSet()));
    return new QuestionView.OfficeDetails(
        office(question, name(question.askedBy(), contact)),
        contact.map(TrustedPersonLine::phone).orElse(null),
        entries(question, authors));
  }

  /**
   * A row for the office.
   *
   * @param question the question
   * @param trustedPerson name of who asked
   * @return the row
   */
  private QuestionView.Office office(Question question, String trustedPerson) {
    return new QuestionView.Office(
        question.id(),
        texts.subject(question),
        mandateNumber(question),
        question.status(),
        question.askedAt(),
        question.since(),
        question.changedAt(),
        trustedPerson);
  }

  /**
   * The name of a trusted person, or her user name while she has not stored one.
   *
   * @param id the account
   * @param contact her details, if complete
   * @return the name
   */
  private String name(UserId id, Optional<TrustedPersonLine> contact) {
    return contact
        .map(TrustedPersonLine::name)
        .orElseGet(() -> accounts.usernames(Set.of(id)).getOrDefault(id, "–"));
  }

  /**
   * The entries of a question.
   *
   * @param question the question
   * @param authors user names of the office that may be shown
   * @return the entries
   */
  private List<Entry> entries(Question question, Map<UserId, String> authors) {
    return IntStream.range(0, question.entries().size())
        .mapToObj(index -> {
          Question.Entry entry = question.entries().get(index);
          return new Entry(
              entry.office() ? Side.OFFICE : Side.TRUSTED_PERSON,
              entry.office() ? authors.get(entry.by()) : null,
              entry.at(),
              texts.entry(question, index));
        })
        .toList();
  }

  /**
   * The number of the mandate a question is about.
   *
   * @param question the question
   * @return the number, or {@code null}
   */
  private static @Nullable Integer mandateNumber(Question question) {
    Question.Mandate mandate = question.mandate();
    return mandate == null ? null : mandate.number();
  }
}

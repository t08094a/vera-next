package de.vera.next.question.internal;

import de.vera.next.shared.TextCharacters;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import org.jspecify.annotations.Nullable;

/**
 * Checks what is entered in a question (050 data-model.md „Eingaben“). Texts are trimmed, otherwise
 * nothing is corrected silently.
 */
final class QuestionInput {

  /** Shortest subject. */
  private static final int SUBJECT_MIN = 3;

  /** Longest subject. */
  private static final int SUBJECT_MAX = 120;

  /** Longest text. */
  private static final int TEXT_MAX = 2000;

  /** Highest page number that is accepted; a technical limit. */
  private static final int MAX_PAGE = 100_000;

  private static final String REQUIRED = "REQUIRED";
  private static final String OUT_OF_RANGE = "OUT_OF_RANGE";

  private final List<FieldError> errors = new ArrayList<>();

  /**
   * A checked new question.
   *
   * @param subject the subject
   * @param text the text
   */
  record NewQuestion(String subject, String text) {

    @Override
    public String toString() {
      return "NewQuestion[redacted]";
    }
  }

  /**
   * A checked entry.
   *
   * @param text the text
   * @param seenEntries how many entries the person saw
   */
  record NewEntry(String text, int seenEntries) {

    @Override
    public String toString() {
      return "NewEntry[redacted]";
    }
  }

  /**
   * Checks a new question.
   *
   * @param subject the entered subject
   * @param text the entered text
   * @return the checked question
   * @throws ValidationFailedException with all field errors
   */
  static NewQuestion question(@Nullable String subject, @Nullable String text) {
    QuestionInput input = new QuestionInput();
    String checkedSubject =
        input.text("subject", subject, SUBJECT_MIN, SUBJECT_MAX, TextCharacters::printable);
    String checkedText = input.multiline(text);
    if (checkedSubject == null || checkedText == null) {
      throw new ValidationFailedException(input.errors);
    }
    return new NewQuestion(checkedSubject, checkedText);
  }

  /**
   * Checks an entry.
   *
   * @param text the entered text
   * @param seenEntries the number the client sent
   * @return the checked entry
   * @throws ValidationFailedException with all field errors
   */
  static NewEntry entry(@Nullable String text, @Nullable Integer seenEntries) {
    QuestionInput input = new QuestionInput();
    String checkedText = input.multiline(text);
    Integer checkedSeen = input.seen(seenEntries);
    if (checkedText == null || checkedSeen == null) {
      throw new ValidationFailedException(input.errors);
    }
    return new NewEntry(checkedText, checkedSeen);
  }

  /**
   * Checks the number of seen entries alone.
   *
   * @param seenEntries the number the client sent
   * @return the number
   * @throws ValidationFailedException field {@code seenEntries}
   */
  static int seenEntries(@Nullable Integer seenEntries) {
    QuestionInput input = new QuestionInput();
    Integer checked = input.seen(seenEntries);
    if (checked == null) {
      throw new ValidationFailedException(input.errors);
    }
    return checked;
  }

  /**
   * Checks a page number.
   *
   * @param page the page, starting at 0
   * @throws ValidationFailedException field {@code page}
   */
  static void page(int page) {
    if (page < 0 || page > MAX_PAGE) {
      throw new ValidationFailedException(List.of(new FieldError("page", OUT_OF_RANGE)));
    }
  }

  /**
   * Checks a text of several lines.
   *
   * @param value the entered text
   * @return the trimmed text, or {@code null} with an error
   */
  private @Nullable String multiline(@Nullable String value) {
    return text(
        "text",
        value,
        1,
        TEXT_MAX,
        character -> character == '\n' || character == '\r' || TextCharacters.printable(character));
  }

  /**
   * Checks a text.
   *
   * @param field the field
   * @param value the entered text
   * @param min shortest length in characters
   * @param max longest length in characters
   * @param allowed which characters it may have
   * @return the trimmed text, or {@code null} with an error
   */
  private @Nullable String text(
      String field, @Nullable String value, int min, int max, IntPredicate allowed) {
    String text = value == null ? "" : value.strip();
    int length = text.codePointCount(0, text.length());
    String error = null;
    if (length == 0) {
      error = REQUIRED;
    } else if (!text.codePoints().allMatch(allowed)) {
      error = "INVALID_CHARACTERS";
    } else if (length < min || length > max) {
      error = "LENGTH";
    }
    if (error != null) {
      errors.add(new FieldError(field, error));
      return null;
    }
    return text;
  }

  /**
   * Checks how many entries were seen.
   *
   * @param value the number the client sent
   * @return the number, or {@code null} with an error
   */
  private @Nullable Integer seen(@Nullable Integer value) {
    if (value != null && value >= 1 && value <= Question.MAX_ENTRIES) {
      return value;
    }
    errors.add(new FieldError("seenEntries", value == null ? REQUIRED : OUT_OF_RANGE));
    return null;
  }
}

package de.vera.next.organisation.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Checks the frequently asked questions of an administrator (038 FR-006, FR-007, plan T-F4): at
 * most {@value #MAX_ENTRIES} entries with together {@value #MAX_TOTAL} characters, each question
 * only once per topic, no invisible characters. Invalid input is refused with one code per field;
 * only blanks and empty lines at both ends are dropped. The limits are technical: they keep the
 * request below the general limit of 64 KB.
 */
public final class FaqValidation {

  /** Most entries. */
  static final int MAX_ENTRIES = 50;

  /** Most characters of all entries together. */
  static final int MAX_TOTAL = 20_000;

  /** Character types that are invisible, change the direction of writing or break lines. */
  private static final Set<Integer> INVISIBLE =
      Set.of(
          (int) Character.CONTROL,
          (int) Character.FORMAT,
          (int) Character.LINE_SEPARATOR,
          (int) Character.PARAGRAPH_SEPARATOR,
          (int) Character.SURROGATE);

  /** Utility class. */
  private FaqValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the entries in the given order
   * @throws ValidationFailedException with one code per invalid field
   */
  public static List<FaqEntry> forChange(FaqInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    List<FaqEntry> entries = entries(input.entries(), errors);
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return entries;
  }

  /**
   * Checks the entries.
   *
   * @param inputs the entries, may be missing
   * @param errors list to add errors to
   * @return the valid entries
   */
  private static List<FaqEntry> entries(
      @Nullable List<FaqInput.@Nullable EntryInput> inputs, List<FieldError> errors) {
    if (inputs == null) {
      errors.add(new FieldError("entries", "REQUIRED"));
      return List.of();
    }
    if (inputs.size() > MAX_ENTRIES) {
      errors.add(new FieldError("entries", "TOO_MANY"));
      return List.of();
    }
    List<FaqEntry> entries = new ArrayList<>();
    Set<List<String>> questions = new HashSet<>();
    for (int index = 0; index < inputs.size(); index++) {
      String path = "entries[" + index + "]";
      FaqInput.EntryInput input = inputs.get(index);
      if (input == null) {
        errors.add(new FieldError(path, "REQUIRED"));
        continue;
      }
      String topic = Field.TOPIC.check(path, input.topic(), errors);
      String question = Field.QUESTION.check(path, input.question(), errors);
      String answer = Field.ANSWER.check(path, input.answer(), errors);
      if (topic != null && question != null && !questions.add(List.of(topic, question))) {
        errors.add(new FieldError(path + ".question", "DUPLICATE"));
      }
      if (topic != null && question != null && answer != null) {
        entries.add(new FaqEntry(topic, question, answer));
      }
    }
    if (entries.stream().mapToInt(FaqEntry::length).sum() > MAX_TOTAL) {
      errors.add(new FieldError("entries", "TOTAL_TOO_LONG"));
    }
    return List.copyOf(entries);
  }

  /** The fields of an entry with their limits. */
  private enum Field {
    /** The topic. */
    TOPIC("topic", 2, 60, false),
    /** The question. */
    QUESTION("question", 3, 200, false),
    /** The answer. */
    ANSWER("answer", 3, 3000, true);

    private final String key;
    private final int min;
    private final int max;
    private final boolean lines;

    /**
     * Creates a field.
     *
     * @param key the name in the request
     * @param min fewest characters
     * @param max most characters
     * @param lines whether line breaks are allowed
     */
    Field(String key, int min, int max, boolean lines) {
      this.key = key;
      this.min = min;
      this.max = max;
      this.lines = lines;
    }

    /**
     * Checks a value. Invisible characters are looked for in the value as sent, so that none is
     * dropped silently at an end.
     *
     * @param path the path of the entry
     * @param value the value
     * @param errors list to add errors to
     * @return the value without blanks at both ends, or {@code null} if invalid
     */
    private @Nullable String check(String path, @Nullable String value, List<FieldError> errors) {
      if (value == null || value.codePoints().allMatch(Field::blank)) {
        errors.add(new FieldError(path + "." + key, "REQUIRED"));
        return null;
      }
      String text = value.strip();
      String code = null;
      if (value.codePoints().anyMatch(this::forbidden)) {
        code = "INVALID_CHARACTERS";
      } else if (text.length() < min) {
        code = "TOO_SHORT";
      } else if (text.length() > max) {
        code = "TOO_LONG";
      }
      if (code != null) {
        errors.add(new FieldError(path + "." + key, code));
        return null;
      }
      return text;
    }

    /**
     * Whether a character may not stand in this field.
     *
     * @param c the code point
     * @return {@code true} if forbidden
     */
    private boolean forbidden(int c) {
      return !(lines && c == '\n') && INVISIBLE.contains(Character.getType(c));
    }

    /**
     * Whether a character shows nothing, including the no-break space.
     *
     * @param c the code point
     * @return {@code true} for blanks
     */
    private static boolean blank(int c) {
      return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }
  }
}

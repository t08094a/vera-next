package de.vera.next.question.internal.web;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Bodies of the requests of both sides (050 contracts/api.md). Missing and wrong values are
 * answered by the services at their fields; only what is far too long is refused here.
 */
final class QuestionBodies {

  /** Longest text accepted at all; a technical limit above the 2,000 characters of a text. */
  private static final int MAX_RAW_TEXT = 8000;

  /** Longest short value accepted at all; a technical limit. */
  private static final int MAX_RAW_VALUE = 500;

  /** Not instantiable. */
  private QuestionBodies() {}

  /**
   * A new question.
   *
   * @param subject the subject
   * @param text the text
   * @param mandateId the chosen mandate, or {@code null}
   */
  record NewQuestion(
      @Nullable @Size(max = MAX_RAW_VALUE) String subject,
      @Nullable @Size(max = MAX_RAW_TEXT) String text,
      @Nullable @Size(max = MAX_RAW_VALUE) String mandateId) {

    /**
     * Hides the contents.
     *
     * @return the name only
     */
    @Override
    public String toString() {
      return "NewQuestion[redacted]";
    }
  }

  /**
   * A further entry.
   *
   * @param text the text
   * @param seenEntries how many entries the person saw
   */
  record NewEntry(@Nullable @Size(max = MAX_RAW_TEXT) String text, @Nullable Integer seenEntries) {

    /**
     * Hides the text.
     *
     * @return the name only
     */
    @Override
    public String toString() {
      return "NewEntry[redacted]";
    }
  }

  /**
   * A closing.
   *
   * @param seenEntries how many entries the person saw
   */
  record Closing(@Nullable Integer seenEntries) {}
}

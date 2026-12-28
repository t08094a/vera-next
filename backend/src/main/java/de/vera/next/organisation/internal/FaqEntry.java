package de.vera.next.organisation.internal;

/**
 * A frequently asked question with its answer (038 data-model.md). Plain text; only the answer has
 * line breaks.
 *
 * @param topic heading under which the question stands
 * @param question the question
 * @param answer the answer
 */
public record FaqEntry(String topic, String question, String answer) {

  /**
   * Length of all texts, counted like the browser in UTF-16 units (038 research R5).
   *
   * @return the number of characters
   */
  int length() {
    return topic.length() + question.length() + answer.length();
  }

  /**
   * The entry as line of the change history.
   *
   * @return topic, question and answer
   */
  String summary() {
    return topic + " – " + question + ": " + answer;
  }
}

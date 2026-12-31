package de.vera.next.question.internal;

/** Where a question stands (050 FR-012, FR-013). */
public enum QuestionStatus {
  /** The trusted person wrote last; the office has to answer. */
  WAITING,
  /** The office wrote last. */
  ANSWERED,
  /** Closed by one of both; final. */
  CLOSED
}

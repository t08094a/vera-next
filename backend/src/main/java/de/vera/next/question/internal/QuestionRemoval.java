package de.vera.next.question.internal;

import de.vera.next.mandate.MandateRemoved;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Removes the questions about a mandate that is deleted after an objection or as an erroneous
 * creation, synchronously in the transaction that deletes it (050 FR-020).
 */
@Component
@ConditionalOnWebApplication
class QuestionRemoval {

  private final QuestionStore questions;

  /**
   * Creates the component.
   *
   * @param questions the questions
   */
  QuestionRemoval(QuestionStore questions) {
    this.questions = questions;
  }

  /**
   * Removes the questions.
   *
   * @param removed the event
   */
  @EventListener
  void on(MandateRemoved removed) {
    questions.removeAllAbout(removed.mandateId());
  }
}

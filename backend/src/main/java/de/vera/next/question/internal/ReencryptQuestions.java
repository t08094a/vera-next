package de.vera.next.question.internal;

import de.vera.next.protection.DataProtectionException;
import de.vera.next.question.QuestionKeyMaintenance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Implementation of {@link QuestionKeyMaintenance}: each question in a transaction of its own. One
 * that is changed at the same time or cannot be read is skipped and counted, so the run never stops
 * halfway and can be repeated (050 plan T-Q11).
 */
@Component
class ReencryptQuestions implements QuestionKeyMaintenance {

  private static final Logger LOG = LoggerFactory.getLogger(ReencryptQuestions.class);

  private final QuestionStore questions;
  private final QuestionTexts texts;
  private final TransactionTemplate transactions;

  /**
   * Creates the component.
   *
   * @param questions the questions
   * @param texts encryption of the texts
   * @param transactionManager the MongoDB transaction manager
   */
  ReencryptQuestions(
      QuestionStore questions, QuestionTexts texts, PlatformTransactionManager transactionManager) {
    this.questions = questions;
    this.texts = texts;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  @Override
  public Report reencryptAll() {
    int reencrypted = 0;
    int skipped = 0;
    for (String id : questions.ids()) {
      try {
        transactions.executeWithoutResult(
            status -> questions.find(id).map(texts::reencrypted).ifPresent(questions::replace));
        reencrypted++;
      } catch (DataAccessException | TransactionException | DataProtectionException failure) {
        LOG.warn(
            "question_key_skipped questionId={} cause={}", id, failure.getClass().getSimpleName());
        skipped++;
      }
    }
    LOG.info("questions_reencrypted count={} skipped={}", reencrypted, skipped);
    return new Report(reencrypted, skipped);
  }
}

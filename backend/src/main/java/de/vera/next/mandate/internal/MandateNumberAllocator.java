package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.organisation.MandateLimits;
import de.vera.next.shared.StateConflictException;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Hands out mandate numbers from 10000 to 99999 (FR-020, data-model.md: sequences, research R8).
 *
 * <p>An atomic counter outside the transaction of the creation, so concurrent creations do not
 * conflict; a number is never handed out twice. Gaps are allowed: a number whose creation fails is
 * lost. The unique index on {@code mandates.mandateNumber} is a second safeguard.
 */
@Component
class MandateNumberAllocator {

  /** Name of the collection. */
  static final String COLLECTION = "sequences";

  /** ID of the counter document. */
  private static final String COUNTER = "mandateNumber";

  /** Last mandate number. */
  static final int LAST = 99999;

  private final MongoTemplate mongo;
  private final MandateLimits limits;

  /**
   * Creates the allocator.
   *
   * @param mongo the template
   * @param limits the first number of new mandates from the check limits (024)
   */
  MandateNumberAllocator(MongoTemplate mongo, MandateLimits limits) {
    this.mongo = mongo;
    this.limits = limits;
  }

  /**
   * Hands out the next number.
   *
   * @return the number
   * @throws StateConflictException with {@code MANDATE_NUMBERS_EXHAUSTED} after 99999
   */
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  public int next() {
    // New numbers start at the number set by the administrators (024); a counter above stays.
    reserveThrough(limits.firstMandateNumber() - 1);
    Integer number = take();
    if (number == null) {
      createCounter();
      number = take();
    }
    if (number == null) {
      throw new StateConflictException("MANDATE_NUMBERS_EXHAUSTED");
    }
    return number;
  }

  /**
   * Raises the counter so that no new number repeats a number taken over from the old system (024
   * research R7); a counter above it stays.
   *
   * @param taken a number taken over
   */
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  public void reserveThrough(int taken) {
    mongo.upsert(
        Query.query(where("_id").is(COUNTER)), new Update().max("next", taken + 1), COLLECTION);
  }

  /**
   * Takes the current value of the counter if it is still in range.
   *
   * @return the number, or null if the counter is missing or exhausted
   */
  private @Nullable Integer take() {
    Document before =
        mongo.findAndModify(
            Query.query(where("_id").is(COUNTER).and("next").lte(LAST)),
            new Update().inc("next", 1),
            FindAndModifyOptions.options().returnNew(false),
            Document.class,
            COLLECTION);
    return before == null ? null : before.getInteger("next");
  }

  /** Creates the counter with the first number if it does not exist yet. */
  private void createCounter() {
    try {
      mongo.insert(
          new Document("_id", COUNTER).append("next", limits.firstMandateNumber()), COLLECTION);
    } catch (DuplicateKeyException exists) {
      // Created concurrently or already exhausted; take() decides.
    }
  }
}

package de.vera.next.retention.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guard against a deletion hold slipping past a deletion (research R5a, plan T-L2, SC-002).
 *
 * <p>MongoDB transactions read a snapshot. Without a common write a hold set during a deletion
 * could be missed (write skew). Every transaction that sets a hold, approves, confirms or deletes
 * therefore increments the sequence of the guard document (data-model.md:
 * retention_state.guard.seq); two such transactions run into a write conflict, and the loser is
 * repeated and reads the new state.
 */
@Component
public class HoldGuard {

  private final MongoTemplate mongo;

  /**
   * Creates the guard.
   *
   * @param mongo database access
   */
  HoldGuard(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Increments the guard in the running transaction. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void touch() {
    mongo.findAndModify(
        Query.query(where("_id").is(RetentionCollections.GUARD)),
        new Update().inc("seq", 1L),
        FindAndModifyOptions.options().upsert(true),
        org.bson.Document.class,
        RetentionCollections.STATE);
  }

  /**
   * Tells whether a hold for the instance or for the mandate number exists, lifted or not: a hold
   * works until the run has removed it (FR-011).
   *
   * @param mandateNumber the mandate number
   * @return whether the mandate is held
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean held(int mandateNumber) {
    return mongo.exists(
        Query.query(
            where("_id")
                .in(
                    RetentionCollections.INSTANCE_HOLD,
                    RetentionCollections.mandateHold(mandateNumber))),
        RetentionCollections.HOLDS);
  }

  /**
   * Reads all holds in the running transaction: whether the instance is held and which mandate
   * numbers are held. Lifted holds count until the run has removed them (FR-011).
   *
   * @return the held scope
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public HeldScope heldScope() {
    boolean instance = false;
    java.util.Set<Integer> numbers = new java.util.HashSet<>();
    Query all = new Query();
    all.fields().include("_id");
    for (org.bson.Document hold :
        mongo.find(all, org.bson.Document.class, RetentionCollections.HOLDS)) {
      String id = hold.getString("_id");
      if (RetentionCollections.INSTANCE_HOLD.equals(id)) {
        instance = true;
      } else if (id.startsWith("M-")) {
        numbers.add(Integer.valueOf(id.substring(2)));
      }
    }
    return new HeldScope(instance, java.util.Set.copyOf(numbers));
  }

  /**
   * The holds at one moment.
   *
   * @param instance whether the whole instance is held
   * @param mandateNumbers the held mandate numbers
   */
  public record HeldScope(boolean instance, java.util.Set<Integer> mandateNumbers) {

    /**
     * Tells whether a mandate number is held.
     *
     * @param mandateNumber the number
     * @return whether held by the instance or its own hold
     */
    public boolean holds(int mandateNumber) {
      return instance || mandateNumbers.contains(mandateNumber);
    }
  }
}

package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeLogExport;
import java.util.List;
import java.util.Set;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Marks mandates taken over from the old system before feature 033 whose version 1 is still open,
 * so that it closes without handover like the one of a mandate taken over today (033 FR-013,
 * research R3a). They are recognized by the entry {@code IMPORTED} that every import has written to
 * the change log. A mandate entered here and replaced by a file before 033 has only an entry {@code
 * UPDATED} and stays without the mark; the stricter rule applies to it.
 *
 * <p>Repeatable: marked mandates and later versions are left alone. The mark is technical, so
 * neither the version of the mandate nor the change log changes. Should a change saved at the same
 * moment overwrite it, the next start sets it again.
 */
@ConditionalOnWebApplication
@Component
class TakenOverBootstrap {

  private static final Logger LOG = LoggerFactory.getLogger(TakenOverBootstrap.class);

  private static final String ID = "_id";
  private static final String MARK = "openVersion.takenOver";

  private final MongoTemplate mongo;
  private final ChangeLogExport changeLog;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param changeLog the change log, only asked for the kind of entries
   */
  TakenOverBootstrap(MongoTemplate mongo, ChangeLogExport changeLog) {
    this.mongo = mongo;
    this.changeLog = changeLog;
  }

  /** Runs once the application is ready. */
  @EventListener(ApplicationReadyEvent.class)
  void atStart() {
    run();
  }

  /**
   * Marks every imported mandate whose version 1 is open and unmarked.
   *
   * @return the number of mandates marked by this run
   */
  int run() {
    Query unmarked = Query.query(firstVersionUnmarked());
    unmarked.fields().include(ID);
    List<String> candidates =
        mongo.find(unmarked, Document.class, MandateRepository.COLLECTION).stream()
            .map(found -> found.getString(ID))
            .toList();
    if (candidates.isEmpty()) {
      return 0;
    }
    Set<String> imported = changeLog.subjectsWith(ChangeAction.IMPORTED, candidates);
    if (imported.isEmpty()) {
      return 0;
    }
    // The condition is checked again: version 1 may have been closed since the list was read.
    long marked =
        mongo
            .updateMulti(
                Query.query(firstVersionUnmarked().and(ID).in(imported)),
                new Update().set(MARK, true),
                MandateRepository.COLLECTION)
            .getModifiedCount();
    LOG.info("taken_over_bootstrap marked={}", marked);
    return Math.toIntExact(marked);
  }

  /**
   * Mandates with open version 1 without the mark.
   *
   * @return the condition
   */
  private static Criteria firstVersionUnmarked() {
    return where("openVersion.number").is(1).and(MARK).exists(false);
  }
}

package de.vera.next.retention.internal.run;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.DueMandate;
import de.vera.next.mandate.DueRule;
import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionCommand;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Approvals of retention runs, the side of the run (spec 004 FR-005a; data-model.md:
 * retention_approvals; research R11): requests an approval with counts only, executes exactly the
 * approved mandates with the rule shown in the approval and marks the approval executed after a
 * successful run. A mandate due for another rule by then needs a new approval.
 */
@Component
@ConditionalOnProperty(name = RetentionCommand.PROCESS, havingValue = "true")
class RetentionApprovals {

  /** Approvals and runs are removed after this time. */
  static final Duration KEPT = Duration.ofDays(400);

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  RetentionApprovals(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Returns the approved, not yet executed approval.
   *
   * @return the approval, or {@code null}
   */
  @Nullable Approved approved() {
    Document approval =
        mongo.findOne(
            Query.query(where("status").is("APPROVED")),
            Document.class,
            RetentionCollections.APPROVALS);
    if (approval == null) {
      return null;
    }
    return new Approved(approval.getString("_id"), items(approval));
  }

  /**
   * Marks an approval as executed after a successful run.
   *
   * @param id the approval
   */
  void executed(String id) {
    mongo.updateFirst(
        Query.query(where("_id").is(id).and("status").is("APPROVED")),
        new Update().set("status", "EXECUTED"),
        RetentionCollections.APPROVALS);
  }

  /**
   * Marks an approval as superseded because none of its mandates is due with the approved rule any
   * more; the run asks for a new one.
   *
   * @param id the approval
   */
  void superseded(String id) {
    mongo.updateFirst(
        Query.query(where("_id").is(id).and("status").is("APPROVED")),
        new Update().set("status", "SUPERSEDED"),
        RetentionCollections.APPROVALS);
  }

  /**
   * Requests an approval for the due mandates. An open approval for exactly the same mandates
   * stays; any other open one is superseded.
   *
   * @param due the due mandates without holds
   * @param firstRun whether no approval was executed yet
   * @param now the time
   * @return the counts, and whether a new approval was created
   */
  Request request(List<DueMandate> due, boolean firstRun, Instant now) {
    Set<String> items =
        due.stream().map(Approved::item).collect(Collectors.toCollection(TreeSet::new));
    Counts counts = Counts.of(due);
    Document open =
        mongo.findOne(
            Query.query(where("status").is("PENDING")),
            Document.class,
            RetentionCollections.APPROVALS);
    if (open != null && items(open).equals(items)) {
      return new Request(counts, false);
    }
    mongo.updateMulti(
        Query.query(where("status").is("PENDING")),
        new Update().set("status", "SUPERSEDED"),
        RetentionCollections.APPROVALS);
    mongo.insert(
        new Document("_id", UUID.randomUUID().toString())
            .append("status", "PENDING")
            .append("createdAt", Date.from(now))
            .append("counts", counts.toBson())
            .append("items", List.copyOf(items))
            .append("firstRun", firstRun),
        RetentionCollections.APPROVALS);
    return new Request(counts, true);
  }

  /**
   * Returns the age of the open approval, for the overview of the operator.
   *
   * @param now the time
   * @return the age, or {@code null} without open approval
   */
  @Nullable Duration openSince(Instant now) {
    Document open =
        mongo.findOne(
            Query.query(where("status").in("PENDING", "APPROVED")),
            Document.class,
            RetentionCollections.APPROVALS);
    return open == null ? null : Duration.between(open.getDate("createdAt").toInstant(), now);
  }

  /**
   * Removes approvals older than {@link #KEPT}.
   *
   * @param now the time
   */
  void removeOld(Instant now) {
    mongo.remove(
        Query.query(
            where("createdAt")
                .lt(Date.from(now.minus(KEPT)))
                .and("status")
                .nin("PENDING", "APPROVED")),
        RetentionCollections.APPROVALS);
  }

  /**
   * The approved items of a stored approval.
   *
   * @param approval the stored approval
   * @return rule and mandate of each approved item
   */
  private static Set<String> items(Document approval) {
    List<String> items = approval.getList("items", String.class);
    return items == null ? Set.of() : Set.copyOf(items);
  }

  /**
   * An approval ready for execution.
   *
   * @param id the approval
   * @param items rule and mandate of each approved item; never given out
   */
  record Approved(String id, Set<String> items) {

    /**
     * The stored form of an item: rule and mandate ID.
     *
     * @param mandate the due mandate
     * @return {@code RULE:mandateId}
     */
    static String item(DueMandate mandate) {
      return mandate.rule().name() + ":" + mandate.mandateId();
    }

    /**
     * Tells whether the approval covers a due mandate with exactly its rule.
     *
     * @param mandate the due mandate
     * @return whether approved
     */
    boolean covers(DueMandate mandate) {
      return items.contains(item(mandate));
    }
  }

  /**
   * A requested approval.
   *
   * @param counts the counts shown to administrators
   * @param created whether a new approval was created
   */
  record Request(Counts counts, boolean created) {}

  /**
   * Counts of an approval (data-model.md: retention_approvals.counts).
   *
   * @param mandates mandates, each once
   * @param byRule mandates per rule
   */
  record Counts(int mandates, Map<DueRule, Integer> byRule) {

    /**
     * Counts due mandates.
     *
     * @param due the due mandates
     * @return the counts
     */
    static Counts of(List<DueMandate> due) {
      Map<DueRule, Integer> byRule = new EnumMap<>(DueRule.class);
      for (DueRule rule : DueRule.values()) {
        byRule.put(rule, 0);
      }
      due.forEach(mandate -> byRule.merge(mandate.rule(), 1, Integer::sum));
      int mandates = (int) due.stream().map(DueMandate::mandateId).distinct().count();
      return new Counts(mandates, Map.copyOf(byRule));
    }

    /**
     * Converts to the stored form.
     *
     * @return the document
     */
    Document toBson() {
      return new Document("mandates", mandates)
          .append("reduce", byRule.get(DueRule.REDUCE))
          .append("restrict", byRule.get(DueRule.RESTRICT))
          .append("erase", byRule.get(DueRule.ERASE))
          .append("eraseResidue", byRule.get(DueRule.ERASE_RESIDUE));
    }
  }
}

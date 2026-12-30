package de.vera.next.catalog.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * The templates that positions were assigned to later (048 data-model.md: position_assignments;
 * research R1). Lies beside the mandates, so that an assignment changes none of them (FR-018), and
 * holds only IDs.
 */
@Component
class AssignmentStore {

  /** Collection of the assignments. */
  static final String COLLECTION = "position_assignments";

  /** Field of the mandate. */
  static final String MANDATE_ID = "mandateId";

  /** Field of the template. */
  private static final String TEMPLATE_ID = "templateId";

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  AssignmentStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * A position to assign.
   *
   * @param mandateId the mandate
   * @param positionId the position
   */
  record Target(String mandateId, String positionId) {}

  /**
   * Assigns positions that have no assignment yet.
   *
   * @param targets the positions
   * @param templateId the template
   * @param now the time
   * @throws org.springframework.dao.DuplicateKeyException if one was assigned in the meantime
   */
  void insert(Collection<Target> targets, String templateId, Instant now) {
    mongo.insert(
        targets.stream().map(target -> document(target, templateId, now)).toList(), COLLECTION);
  }

  /**
   * Assigns a position, whether or not it has an assignment (FR-009).
   *
   * @param target the position
   * @param templateId the template
   * @param now the time
   */
  void put(Target target, String templateId, Instant now) {
    mongo.save(document(target, templateId, now), COLLECTION);
  }

  /**
   * Reads all assignments.
   *
   * @return position ID to template ID
   */
  Map<String, String> all() {
    return map(new Query());
  }

  /**
   * Reads the assignments of positions.
   *
   * @param positionIds the positions
   * @return position ID to template ID; positions without an assignment are missing
   */
  Map<String, String> of(Collection<String> positionIds) {
    return positionIds.isEmpty() ? Map.of() : map(Query.query(where("_id").in(positionIds)));
  }

  /**
   * Removes the assignments of positions to a template.
   *
   * @param positionIds the positions
   * @param templateId the template
   * @return the number of assignments removed
   */
  int remove(Collection<String> positionIds, String templateId) {
    Query query = Query.query(where("_id").in(positionIds).and(TEMPLATE_ID).is(templateId));
    return Math.toIntExact(mongo.remove(query, COLLECTION).getDeletedCount());
  }

  /**
   * Lists the mandates with assignments.
   *
   * @return their IDs
   */
  List<String> mandates() {
    return mongo.findDistinct(new Query(), MANDATE_ID, COLLECTION, String.class);
  }

  /**
   * Removes the assignments of mandates.
   *
   * @param mandateIds the mandates
   * @return the number of assignments removed
   */
  long removeMandates(Collection<String> mandateIds) {
    return mongo
        .remove(Query.query(where(MANDATE_ID).in(mandateIds)), COLLECTION)
        .getDeletedCount();
  }

  /**
   * Reads assignments.
   *
   * @param query the query
   * @return position ID to template ID
   */
  private Map<String, String> map(Query query) {
    return mongo.find(query, Document.class, COLLECTION).stream()
        .collect(
            Collectors.toMap(
                found -> found.getString("_id"), found -> found.getString(TEMPLATE_ID)));
  }

  /**
   * The document of an assignment.
   *
   * @param target the position
   * @param templateId the template
   * @param now the time
   * @return the document
   */
  private static Document document(Target target, String templateId, Instant now) {
    return new Document("_id", target.positionId())
        .append(MANDATE_ID, target.mandateId())
        .append(TEMPLATE_ID, templateId)
        .append("assignedAt", Date.from(now));
  }
}

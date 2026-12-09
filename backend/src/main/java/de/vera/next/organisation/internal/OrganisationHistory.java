package de.vera.next.organisation.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Reads the change history for administrators (006 US3, FR-013; contracts/openapi.yaml:
 * HistoryEntry). The history holds old and new values; it is never shown without the role
 * administrator.
 */
@Component
public class OrganisationHistory {

  /** Most entries in one answer. */
  static final int MAX_ENTRIES = 100;

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  OrganisationHistory(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Lists the newest entries.
   *
   * @return at most {@value #MAX_ENTRIES} entries, newest first
   */
  public List<Map<String, Object>> newest() {
    Query query = new Query().with(Sort.by(Sort.Direction.DESC, "occurredAt")).limit(MAX_ENTRIES);
    return mongo.find(query, Document.class, OrganisationCollections.HISTORY).stream()
        .map(OrganisationHistory::view)
        .toList();
  }

  /**
   * Builds the view of one entry.
   *
   * @param entry the stored entry
   * @return the entry for the answer
   */
  private static Map<String, Object> view(Document entry) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("occurredAt", entry.getDate("occurredAt").toInstant().toString());
    view.put("userName", entry.getString("userName"));
    view.put("action", entry.getString("action"));
    List<Map<String, Object>> changes = new ArrayList<>();
    for (Document change : entry.getList("changes", Document.class)) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("field", change.getString("field"));
      item.put("before", change.getString("before"));
      item.put("after", change.getString("after"));
      changes.add(item);
    }
    view.put("changes", changes);
    return view;
  }
}

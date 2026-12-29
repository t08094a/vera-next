package de.vera.next.catalog.internal;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * The history of the changes of the catalog (037 FR-014; data-model.md: position_template_history),
 * append-only and only for administrators.
 */
@Component
public class TemplateHistory {

  /** Collection of the entries. */
  static final String COLLECTION = "position_template_history";

  /** Lifetime of an entry, like the history of the organisation (006 FR-016). */
  static final Duration LIFETIME = Duration.ofDays(731);

  /** Most entries in one answer. */
  static final int MAX_ENTRIES = 100;

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  TemplateHistory(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** What was done; the name is stored and shown. */
  enum Action {
    /** A new template. */
    CREATED,
    /** Changed properties. */
    CHANGED,
    /** No longer offered. */
    WITHDRAWN,
    /** Offered again. */
    RESTORED,
    /** The templates of the old system, as one entry with their number. */
    LEGACY_LIST_ADOPTED,
    /** A new template from a proposal of a trusted person (048). */
    PROPOSAL_ACCEPTED,
    /** A proposal answered with a template that existed already (048). */
    PROPOSAL_MERGED,
    /** A refused proposal; the entry names neither its title nor the reason (048 FR-022). */
    PROPOSAL_REJECTED,
    /** Positions without a template assigned to one, with their number (048). */
    POSITIONS_ASSIGNED,
    /** Assignments of positions removed, with their number (048). */
    ASSIGNMENTS_REMOVED
  }

  /**
   * Writes the entry of one template; belongs to the running transaction.
   *
   * @param author the administrator
   * @param now time of the change
   * @param action what was done
   * @param before the template before, or {@code null} for a new one
   * @param after the template after the change
   * @return the ID of the entry
   */
  String write(
      Author author,
      Instant now,
      Action action,
      @Nullable StoredTemplate before,
      StoredTemplate after) {
    Document entry = entry(author, now, action);
    entry.append("title", after.properties().title()).append("changes", changes(before, after));
    return insert(entry);
  }

  /**
   * Writes the entry of the adopted list of the old system; belongs to the running transaction.
   *
   * @param author the administrator
   * @param now time of the change
   * @param count the number of new templates
   * @return the ID of the entry
   */
  String writeAdoption(Author author, Instant now, int count) {
    return insert(
        entry(author, now, Action.LEGACY_LIST_ADOPTED)
            .append("count", count)
            .append("changes", List.of()));
  }

  /**
   * Writes an entry about proposals or positions; belongs to the running transaction (048 FR-022).
   *
   * @param author the Geschäftsführer or administrator
   * @param now time of the change
   * @param action what was done
   * @param title the title of the template, or {@code null} if there is none; never the title of a
   *     position
   * @param count the number of positions, or {@code null}
   * @return the ID of the entry
   */
  String write(
      Author author, Instant now, Action action, @Nullable String title, @Nullable Integer count) {
    Document entry = entry(author, now, action);
    if (title != null) {
      entry.append("title", title);
    }
    if (count != null) {
      entry.append("count", count);
    }
    return insert(entry.append("changes", List.of()));
  }

  /**
   * Lists the newest entries.
   *
   * @return at most {@value #MAX_ENTRIES} entries, newest first
   */
  public List<Map<String, @Nullable Object>> newest() {
    Query query = new Query().with(Sort.by(Sort.Direction.DESC, "occurredAt")).limit(MAX_ENTRIES);
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(TemplateHistory::view)
        .toList();
  }

  /**
   * The common fields of an entry.
   *
   * @param author the administrator
   * @param now time of the change
   * @param action what was done
   * @return the document
   */
  private static Document entry(Author author, Instant now, Action action) {
    return new Document("_id", UUID.randomUUID().toString())
        .append("occurredAt", Date.from(now))
        .append("userId", author.id().value())
        .append("userName", author.name())
        .append("action", action.name())
        .append("expiresAt", Date.from(now.plus(LIFETIME)));
  }

  /**
   * Stores an entry.
   *
   * @param entry the entry
   * @return its ID
   */
  private String insert(Document entry) {
    mongo.insert(entry, COLLECTION);
    return entry.getString("_id");
  }

  /**
   * The properties that differ.
   *
   * @param before the template before, or {@code null} for a new one
   * @param after the template after the change
   * @return field, old and new value of each difference
   */
  private static List<Document> changes(@Nullable StoredTemplate before, StoredTemplate after) {
    Map<String, @Nullable String> old =
        before == null ? Map.of() : TemplateFields.of(before.properties());
    return TemplateFields.of(after.properties()).entrySet().stream()
        .filter(field -> !java.util.Objects.equals(old.get(field.getKey()), field.getValue()))
        .map(field ->
            new Document("field", field.getKey())
                .append("before", old.get(field.getKey()))
                .append("after", field.getValue()))
        .toList();
  }

  /**
   * Builds the view of one entry, without the account ID.
   *
   * @param entry the stored entry
   * @return the entry for the answer
   */
  private static Map<String, @Nullable Object> view(Document entry) {
    Map<String, @Nullable Object> view = new LinkedHashMap<>();
    view.put("occurredAt", entry.getDate("occurredAt").toInstant().toString());
    view.put("userName", entry.getString("userName"));
    view.put("action", entry.getString("action"));
    for (String optional : List.of("title", "count")) {
      if (entry.containsKey(optional)) {
        view.put(optional, entry.get(optional));
      }
    }
    view.put("changes", entry.getList("changes", Document.class));
    return view;
  }
}

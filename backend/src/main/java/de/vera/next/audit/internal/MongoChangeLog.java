package de.vera.next.audit.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeLogEntryValues;
import de.vera.next.audit.ChangeLogExport;
import de.vera.next.audit.ChangeLogMaintenance;
import de.vera.next.audit.ChangeLogRetention;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Change log in MongoDB collection {@code change_log} (data-model.md, research R9, R20).
 *
 * <p>Entries are only ever inserted. The values are serialized as JSON and encrypted with the data
 * key of the mandate, bound to the entry ID; field names stay readable, so the log remains
 * evaluable after the data key has been removed (FR-067).
 */
@Component
class MongoChangeLog
    implements ChangeLog, ChangeLogMaintenance, ChangeLogRetention, ChangeLogExport {

  /** Collection of the change log. */
  static final String COLLECTION = "change_log";

  /** JSON without any special configuration; only lists of strings are written. */
  private static final ObjectMapper JSON = JsonMapper.builder().build();

  private final MongoTemplate mongo;
  private final DataProtector protector;

  /**
   * Creates the change log.
   *
   * @param mongo database access
   * @param protector encryption of the values
   */
  MongoChangeLog(MongoTemplate mongo, DataProtector protector) {
    this.mongo = mongo;
    this.protector = protector;
  }

  /**
   * Inserts the entry within the running transaction.
   *
   * @param record the entry
   */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void record(ChangeRecord record) {
    UUID id = UUID.randomUUID();
    Document entry =
        new Document("_id", id)
            .append("occurredAt", Date.from(record.occurredAt()))
            .append("subjectType", record.subjectType())
            .append("subjectId", record.subjectId())
            .append("action", record.action().name())
            .append("fields", record.fieldNames());
    if (record.actor().userId() != null) {
      entry.append("actorId", record.actor().userId().value());
    }
    if (record.hasValues()) {
      WrappedDataKey key = Objects.requireNonNull(record.valueKey(), "valueKey");
      byte[] ciphertext =
          protector.encrypt(
              JSON.writeValueAsBytes(values(record.changes())),
              key,
              new ProtectionContext(COLLECTION, id.toString()));
      entry.append("changes", new Binary(ciphertext));
    }
    if (!record.details().isEmpty()) {
      entry.append("details", new Document(record.details()));
    }
    mongo.insert(entry, COLLECTION);
  }

  /**
   * Converts the field changes into plain maps for JSON.
   *
   * @param changes the field changes
   * @return one map per change with field, old and new value
   */
  private static List<Map<String, Object>> values(List<FieldChange> changes) {
    List<Map<String, Object>> values = new ArrayList<>();
    for (FieldChange change : changes) {
      Map<String, Object> value = new LinkedHashMap<>();
      value.put("field", change.field());
      value.put("oldValue", change.oldValue());
      value.put("newValue", change.newValue());
      values.add(value);
    }
    return values;
  }

  /**
   * Re-encrypts the values of all entries of one subject and checks them for equality.
   *
   * @param subjectId the mandate ID
   * @param from the data key the values are encrypted with
   * @param to the new data key
   * @return the number of re-encrypted entries
   */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public int reencryptValues(String subjectId, WrappedDataKey from, WrappedDataKey to) {
    int count = 0;
    for (Document entry :
        mongo.find(
            Query.query(where("subjectId").is(subjectId).and("changes").exists(true)),
            Document.class,
            COLLECTION)) {
      UUID entryId = Objects.requireNonNull(entry.get("_id", UUID.class), "_id");
      ProtectionContext context = new ProtectionContext(COLLECTION, entryId.toString());
      byte[] plaintext =
          protector.decrypt(entry.get("changes", Binary.class).getData(), from, context);
      byte[] ciphertext = protector.encrypt(plaintext, to, context);
      if (!Arrays.equals(protector.decrypt(ciphertext, to, context), plaintext)) {
        throw new IllegalStateException("Change log values differ after re-encryption");
      }
      mongo.updateFirst(
          Query.query(where("_id").is(entryId)),
          new Update().set("changes", new Binary(ciphertext)),
          COLLECTION);
      count++;
    }
    return count;
  }

  /**
   * Removes the changes of fields without retention duty from the values (spec 004 FR-003).
   *
   * @param subjectId the mandate ID
   * @param fields tells the field paths to remove
   * @param key the data key of the mandate
   * @return the number of changed entries
   */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public int stripValues(String subjectId, Predicate<String> fields, WrappedDataKey key) {
    int count = 0;
    for (Document entry :
        mongo.find(
            Query.query(where("subjectId").is(subjectId).and("changes").exists(true)),
            Document.class,
            COLLECTION)) {
      UUID entryId = Objects.requireNonNull(entry.get("_id", UUID.class), "_id");
      ProtectionContext context = new ProtectionContext(COLLECTION, entryId.toString());
      List<Map<String, Object>> changes =
          JSON.readValue(
              protector.decrypt(entry.get("changes", Binary.class).getData(), key, context),
              new TypeReference<List<Map<String, Object>>>() {});
      List<Map<String, Object>> kept =
          changes.stream()
              .filter(change -> !(change.get("field") instanceof String f && fields.test(f)))
              .toList();
      if (kept.size() == changes.size()) {
        continue;
      }
      Update update;
      if (kept.isEmpty()) {
        update = new Update().unset("changes");
      } else {
        byte[] plaintext = JSON.writeValueAsBytes(kept);
        byte[] ciphertext = protector.encrypt(plaintext, key, context);
        if (!Arrays.equals(protector.decrypt(ciphertext, key, context), plaintext)) {
          throw new IllegalStateException("Change log values differ after re-encryption");
        }
        update = new Update().set("changes", new Binary(ciphertext));
      }
      mongo.updateFirst(Query.query(where("_id").is(entryId)), update, COLLECTION);
      count++;
    }
    return count;
  }

  /**
   * Removes all entries of a subject (spec 004 FR-006, FR-012).
   *
   * @param subjectId the mandate ID
   * @return the number of removed entries
   */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public int removeAll(String subjectId) {
    return Math.toIntExact(
        mongo.remove(Query.query(where("subjectId").is(subjectId)), COLLECTION).getDeletedCount());
  }

  /**
   * Returns the entries of a mandate up to a time, oldest first, with decrypted values (005
   * FR-006). Entries whose values were removed (004, 001 FR-067) are marked and carry no values.
   *
   * @param subjectId the mandate ID
   * @param key the data key of the mandate
   * @param until the last time to include
   * @return the entries
   */
  @Override
  public List<ChangeLogEntryValues> entries(String subjectId, WrappedDataKey key, Instant until) {
    Query query =
        Query.query(where("subjectId").is(subjectId).and("occurredAt").lte(Date.from(until)))
            .with(Sort.by("occurredAt", "_id"));
    return read(query, key);
  }

  /**
   * Returns the newest entries of a subject before a time, newest first (023 FR-009). Entries of
   * one subject are written one per transaction, so two of them never share a millisecond in
   * practice; the page boundary by time therefore loses none.
   *
   * @param subjectId the subject ID
   * @param key the data key of the subject
   * @param before only entries strictly before this time, or {@code null}
   * @param limit the maximum number of entries
   * @return the entries
   */
  @Override
  public List<ChangeLogEntryValues> newest(
      String subjectId,
      WrappedDataKey key,
      @org.jspecify.annotations.Nullable Instant before,
      int limit) {
    Criteria criteria = where("subjectId").is(subjectId);
    if (before != null) {
      criteria = criteria.and("occurredAt").lt(Date.from(before));
    }
    Query query =
        Query.query(criteria).with(Sort.by(Sort.Direction.DESC, "occurredAt", "_id")).limit(limit);
    return read(query, key);
  }

  /**
   * Tells which subjects have at least one entry with an action (033 FR-013); reads no values.
   *
   * @param action the action
   * @param subjectIds the subjects in question
   * @return those of them with such an entry
   */
  @Override
  public Set<String> subjectsWith(ChangeAction action, Collection<String> subjectIds) {
    Query query = Query.query(where("subjectId").in(subjectIds).and("action").is(action.name()));
    return Set.copyOf(mongo.findDistinct(query, "subjectId", COLLECTION, String.class));
  }

  /**
   * Reads entries and decrypts their values. Entries whose values were removed (004, 001 FR-067)
   * are marked and carry no values.
   *
   * @param query the query
   * @param key the data key of the subject
   * @return the entries in the order of the query
   */
  private List<ChangeLogEntryValues> read(Query query, WrappedDataKey key) {
    List<ChangeLogEntryValues> entries = new ArrayList<>();
    for (Document entry : mongo.find(query, Document.class, COLLECTION)) {
      UUID entryId = Objects.requireNonNull(entry.get("_id", UUID.class), "_id");
      Binary values = entry.get("changes", Binary.class);
      List<FieldChange> changes = new ArrayList<>();
      if (values != null) {
        List<Map<String, Object>> decrypted =
            JSON.readValue(
                protector.decrypt(
                    values.getData(), key, new ProtectionContext(COLLECTION, entryId.toString())),
                new TypeReference<List<Map<String, Object>>>() {});
        for (Map<String, Object> change : decrypted) {
          changes.add(
              new FieldChange(
                  String.valueOf(change.get("field")),
                  text(change.get("oldValue")),
                  text(change.get("newValue"))));
        }
      }
      entries.add(
          new ChangeLogEntryValues(
              entryId,
              entry.getDate("occurredAt").toInstant(),
              ChangeAction.valueOf(entry.getString("action")),
              changes,
              values == null));
    }
    return entries;
  }

  /**
   * A stored value as text.
   *
   * @param value the value, or null
   * @return the text, or null
   */
  private static @org.jspecify.annotations.Nullable String text(
      @org.jspecify.annotations.Nullable Object value) {
    return value == null ? null : value.toString();
  }
}

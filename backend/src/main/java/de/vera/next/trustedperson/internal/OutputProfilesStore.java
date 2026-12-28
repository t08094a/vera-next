package de.vera.next.trustedperson.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.internal.OutputProfileSettings.OwnProfile;
import de.vera.next.trustedperson.internal.OutputProfileSettings.ProfileList;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The collection {@code trusted_person_output_profiles} (036 data-model.md, research R5): one
 * document per account, created with the first change. Not encrypted, because profiles contain
 * neither mandate data nor data about the person. Writes are conditional on the version read before
 * (FR-032).
 */
@Component
class OutputProfilesStore {

  /** The collection. */
  static final String COLLECTION = "trusted_person_output_profiles";

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  OutputProfilesStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Reads the settings of an account.
   *
   * @param account the account
   * @return the stored settings, or the initial ones
   */
  OutputProfileSettings find(UserId account) {
    Document found =
        mongo.findOne(Query.query(where("_id").is(id(account))), Document.class, COLLECTION);
    if (found == null) {
      return OutputProfileSettings.initial();
    }
    return new OutputProfileSettings(
        found.get("version", Number.class).longValue(),
        list(found.get("print", Document.class)),
        list(found.get("pdf", Document.class)));
  }

  /**
   * Stores settings if the version is still the one read before.
   *
   * @param account the account
   * @param settings the settings with the version read before
   * @param now the time of the change
   * @return whether they were stored; {@code false} if changed concurrently
   */
  boolean save(UserId account, OutputProfileSettings settings, Instant now) {
    if (settings.version() == 0) {
      return insert(account, settings, now);
    }
    return mongo
            .updateFirst(
                Query.query(where("_id").is(id(account)).and("version").is(settings.version())),
                new Update()
                    .set("version", settings.version() + 1)
                    .set("print", document(settings.print()))
                    .set("pdf", document(settings.pdf()))
                    .set("updatedAt", Date.from(now)),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Inserts the first settings of an account with version 1.
   *
   * @param account the account
   * @param settings the settings
   * @param now the time
   * @return whether they were stored; {@code false} if others were stored concurrently
   */
  private boolean insert(UserId account, OutputProfileSettings settings, Instant now) {
    try {
      mongo.insert(
          new Document("_id", id(account))
              .append("version", 1L)
              .append("print", document(settings.print()))
              .append("pdf", document(settings.pdf()))
              .append("updatedAt", Date.from(now)),
          COLLECTION);
      return true;
    } catch (DuplicateKeyException concurrent) {
      return false;
    }
  }

  /**
   * The ID of the document of an account.
   *
   * @param account the account
   * @return the account ID as text
   */
  private static String id(UserId account) {
    return account.value().toString();
  }

  /**
   * Writes a list.
   *
   * @param list the list
   * @return the BSON document
   */
  private static Document document(ProfileList list) {
    return new Document("favouriteId", list.favouriteId())
        .append("blankPages", list.blankPages())
        .append("own", list.own().stream().map(OutputProfilesStore::document).toList());
  }

  /**
   * Writes an own profile.
   *
   * @param profile the profile
   * @return the BSON document
   */
  private static Document document(OwnProfile profile) {
    List<Document> parts =
        profile.parts().stream()
            .map(part ->
                new Document("document", part.document().name()).append("copies", part.copies()))
            .toList();
    return new Document("id", profile.id())
        .append("name", profile.name())
        .append("blankPages", profile.blankPages())
        .append("parts", parts);
  }

  /**
   * Reads a list.
   *
   * @param stored the BSON document
   * @return the list
   */
  private static ProfileList list(Document stored) {
    return new ProfileList(
        stored.getString("favouriteId"),
        List.copyOf(stored.getList("blankPages", String.class)),
        stored.getList("own", Document.class).stream().map(OutputProfilesStore::profile).toList());
  }

  /**
   * Reads an own profile.
   *
   * @param stored the BSON document
   * @return the profile
   */
  private static OwnProfile profile(Document stored) {
    List<OutputPart> parts =
        stored.getList("parts", Document.class).stream()
            .map(part ->
                new OutputPart(
                    OutputDocument.valueOf(part.getString("document")), part.getInteger("copies")))
            .toList();
    return new OwnProfile(
        stored.getString("id"), stored.getString("name"), stored.getBoolean("blankPages"), parts);
  }
}

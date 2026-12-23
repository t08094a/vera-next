package de.vera.next.organisation.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.organisation.LegacyImportSetting;
import de.vera.next.organisation.internal.OrganisationStore.StoredLegacyImport;
import de.vera.next.shared.StateConflictException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * The switch of the import from the old system (024 FR-001, research R6): off by default, changed
 * by administrators with renewed login, with history and security event. Of the key of the old
 * system this module only learns whether it is configured; the key itself stays in the import.
 */
@Service
public class LegacyImportSettingService implements LegacyImportSetting {

  /** Field of the history and kind of the security event (024 data-model.md). */
  static final String LEGACY_IMPORT = "LEGACY_IMPORT";

  /** Conflict: the import cannot be switched on without a configured key (024 FR-001). */
  public static final String KEY_MISSING = "KEY_MISSING";

  private final OrganisationStore store;
  private final OrganisationService organisation;
  private final MongoTemplate mongo;
  private final Clock clock;
  private final boolean keyConfigured;

  /**
   * Creates the service.
   *
   * @param store reading the switch
   * @param organisation renewed login, history, security events and transactions
   * @param mongo the database
   * @param clock the clock
   * @param key the configured key of the old system, read only to learn whether it is set
   */
  LegacyImportSettingService(
      OrganisationStore store,
      OrganisationService organisation,
      MongoTemplate mongo,
      Clock clock,
      @Value("${vera.legacy-import.key:}") String key) {
    this.store = store;
    this.organisation = organisation;
    this.mongo = mongo;
    this.clock = clock;
    this.keyConfigured = !key.isBlank();
  }

  /**
   * Whether the import is available: switched on and with a configured key.
   *
   * @return {@code true} if trusted persons may import now
   */
  @Override
  public boolean enabled() {
    return keyConfigured && store.legacyImport().enabled();
  }

  /**
   * Whether the operator configured a key; never the key itself.
   *
   * @return {@code true} if a key is set
   */
  public boolean keyConfigured() {
    return keyConfigured;
  }

  /**
   * The stored switch.
   *
   * @return switch, version and last change
   */
  public StoredLegacyImport current() {
    return store.legacyImport();
  }

  /**
   * Switches the import on or off (024 FR-001).
   *
   * @param enabled the new state
   * @param version the version read before; 0 while the default applies
   * @param request the request, for the renewed login and the source address
   * @return the stored switch
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated, {@code
   *     KEY_MISSING} when switching on without key
   */
  public StoredLegacyImport change(boolean enabled, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    organisation.requireReauthentication(admin, request);
    StoredLegacyImport current = store.legacyImport();
    if (current.version() != version) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
    if (enabled && !keyConfigured) {
      throw new StateConflictException(KEY_MISSING);
    }
    if (current.enabled() == enabled) {
      return current;
    }
    Instant now = clock.instant();
    List<Document> changes = new ArrayList<>();
    OrganisationService.addChange(
        changes, LEGACY_IMPORT, current.enabled() ? "an" : "aus", enabled ? "an" : "aus");
    Document fields =
        new Document("enabled", enabled)
            .append("lastChangedAt", Date.from(now))
            .append("lastChangedBy", admin.id().value())
            .append("lastChangedByName", admin.name());
    try {
      organisation.inTransaction(() -> {
        upsert(version, fields);
        String entry = organisation.writeHistory(admin, now, "CHANGED", changes);
        organisation.record(SecurityEventType.ORGANISATION_CHANGED, admin, entry, LEGACY_IMPORT);
      });
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
    return store.legacyImport();
  }

  /**
   * Inserts the document at version 0, otherwise updates it if the version is unchanged.
   *
   * @param version the version read before
   * @param fields the changed fields
   * @throws StateConflictException {@code STALE_VERSION} if another change came first
   */
  private void upsert(long version, Document fields) {
    if (version == 0L) {
      Document created =
          new Document("_id", OrganisationCollections.LEGACY_IMPORT_ID).append("version", 1L);
      created.putAll(fields);
      mongo.insert(created, OrganisationCollections.ORGANISATION);
      return;
    }
    Update update = new Update().inc("version", 1L);
    fields.forEach(update::set);
    long modified =
        mongo
            .updateFirst(
                Query.query(
                    where("_id")
                        .is(OrganisationCollections.LEGACY_IMPORT_ID)
                        .and("version")
                        .is(version)),
                update,
                OrganisationCollections.ORGANISATION)
            .getModifiedCount();
    if (modified != 1) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
  }
}

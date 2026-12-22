package de.vera.next.organisation.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.organisation.LogoImage;
import de.vera.next.organisation.OrganisationLogo;
import de.vera.next.organisation.internal.OrganisationService.ReauthenticationRequiredException;
import de.vera.next.organisation.internal.OrganisationStore.StoredLogo;
import de.vera.next.organisation.internal.OrganisationStore.StoredLogoSettings;
import de.vera.next.organisation.internal.logo.LogoChecks;
import de.vera.next.organisation.internal.logo.LogoRejectedException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Logos of the organisation (022 FR-001 to FR-012): check without storing, store, remove, and the
 * maximum size. Like every change of the organisation: renewed login, the version read before,
 * document, history entry and security event in one transaction (006). Every check, sample with a
 * selected file and storage counts towards the usage limit of 60 per hour (FR-012), before the file
 * is processed.
 */
@Service
public class LogoService implements OrganisationLogo {

  /** Conflict code: logos only after the organisation (022 spec, Edge Cases). */
  static final String ORGANISATION_MISSING = "ORGANISATION_MISSING";

  /** History field of the maximum size (022 FR-008). */
  static final String LOGO_MAX_BYTES = "LOGO_MAX_BYTES";

  /** Bytes per kilobyte in the history (decimal, like the maximum size). */
  private static final int KILOBYTE = 1_000;

  private final MongoTemplate mongo;
  private final OrganisationStore store;
  private final OrganisationService organisation;
  private final UsageLimiter limiter;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param store reading the stored logos
   * @param organisation renewed login, transaction, history, event and the check of the head
   * @param limiter the usage limit
   * @param clock time source
   */
  LogoService(
      MongoTemplate mongo,
      OrganisationStore store,
      OrganisationService organisation,
      UsageLimiter limiter,
      Clock clock) {
    this.mongo = mongo;
    this.store = store;
    this.organisation = organisation;
    this.limiter = limiter;
    this.clock = clock;
  }

  /**
   * Returns the stored logo of the insurance certificate (022 FR-010).
   *
   * @return the logo, or empty
   */
  @Override
  public Optional<LogoImage> certificate() {
    return Optional.ofNullable(store.logo(LogoUsage.CERTIFICATE).image());
  }

  /**
   * Checks a selected file without storing it (022 FR-001); for the certificate also whether the
   * head fits (FR-005).
   *
   * @param usage program or certificate
   * @param upload the bytes
   * @return the checked logo
   * @throws ValidationFailedException at {@code logo} with the reason
   */
  public LogoImage check(LogoUsage usage, byte[] upload) {
    Administrator admin = Administrator.current();
    limiter.consume(admin.id(), UsageKind.LOGO_UPLOAD);
    LogoImage logo = checked(upload, "logo");
    if (usage == LogoUsage.CERTIFICATE) {
      organisation.requireLogoFits(logo, "logo");
    }
    return logo;
  }

  /**
   * Checks the selected logo of a sample certificate (022 FR-004); whether the head fits is shown
   * by the sample itself.
   *
   * @param declared the type the browser names
   * @param content the bytes
   * @return the checked logo
   * @throws ValidationFailedException at {@code certificateLogo} with the reason
   */
  public LogoImage checkSelected(LogoImage.Type declared, byte[] content) {
    Administrator admin = Administrator.current();
    limiter.consume(admin.id(), UsageKind.LOGO_UPLOAD);
    LogoImage logo = checked(content, "certificateLogo");
    if (logo.type() != declared) {
      throw rejected("certificateLogo", LogoRejectedException.UNSUPPORTED_TYPE);
    }
    return logo;
  }

  /**
   * Checks and stores a logo (022 FR-001); the file is checked again, no earlier answer is trusted.
   *
   * @param usage program or certificate
   * @param upload the bytes
   * @param version the version read before; 0 before the first storage
   * @param request the request, for the renewed login and the source address
   * @return the stored logo
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code ORGANISATION_MISSING} or {@code STALE_VERSION}
   * @throws ValidationFailedException at {@code logo} with the reason
   */
  public StoredLogo save(LogoUsage usage, byte[] upload, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    organisation.requireReauthentication(admin, request);
    if (!store.present()) {
      throw new StateConflictException(ORGANISATION_MISSING);
    }
    limiter.consume(admin.id(), UsageKind.LOGO_UPLOAD);
    LogoImage logo = checked(upload, "logo");
    if (usage == LogoUsage.CERTIFICATE) {
      organisation.requireLogoFits(logo, "logo");
    }
    StoredLogo current = store.logo(usage);
    requireVersion(current.version(), version);
    if (current.image() != null && current.image().sha256().equals(logo.sha256())) {
      return current;
    }
    Instant now = clock.instant();
    Update update =
        new Update()
            .set("type", logo.type().name())
            .set("content", new Binary(logo.content()))
            .set("width", logo.width())
            .set("height", logo.height())
            .set("bytes", logo.content().length)
            .set("sha256", logo.sha256());
    write(usage, version, update, admin, now, summary(current.image()), summary(logo));
    return store.logo(usage);
  }

  /**
   * Removes a logo; the image is deleted completely (022 FR-001).
   *
   * @param usage program or certificate
   * @param version the version read before
   * @param request the request, for the renewed login and the source address
   * @return the logo state after removal
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredLogo remove(LogoUsage usage, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    organisation.requireReauthentication(admin, request);
    StoredLogo current = store.logo(usage);
    requireVersion(current.version(), version);
    if (current.image() == null) {
      return current;
    }
    Update update =
        new Update()
            .unset("type")
            .unset("content")
            .unset("width")
            .unset("height")
            .unset("bytes")
            .unset("sha256");
    write(usage, version, update, admin, clock.instant(), summary(current.image()), null);
    return store.logo(usage);
  }

  /**
   * Changes the maximum size of logos (022 FR-008).
   *
   * @param maxBytes the checked maximum size
   * @param version the version read before; 0 while the default applies
   * @param request the request, for the renewed login and the source address
   * @return the stored setting
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredLogoSettings changeSettings(
      long maxBytes, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    organisation.requireReauthentication(admin, request);
    StoredLogoSettings current = store.logoSettings();
    requireVersion(current.version(), version);
    if (current.maxBytes() == maxBytes) {
      return current;
    }
    Instant now = clock.instant();
    List<Document> changes = new ArrayList<>();
    OrganisationService.addChange(
        changes, LOGO_MAX_BYTES, Long.toString(current.maxBytes()), Long.toString(maxBytes));
    Document fields =
        new Document("maxBytes", maxBytes)
            .append("lastChangedAt", Date.from(now))
            .append("lastChangedBy", admin.id().value())
            .append("lastChangedByName", admin.name());
    try {
      organisation.inTransaction(() -> {
        upsertVersioned(OrganisationCollections.LOGO_SETTINGS_ID, version, fields, new Update());
        String entry = organisation.writeHistory(admin, now, "CHANGED", changes);
        organisation.record(SecurityEventType.ORGANISATION_CHANGED, admin, entry, LOGO_MAX_BYTES);
      });
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
    return store.logoSettings();
  }

  /**
   * Checks an entered maximum size (022 FR-008).
   *
   * @param maxBytes the value
   * @param version the version read before
   * @return the checked value
   */
  public static long validMaxBytes(@Nullable Long maxBytes, @Nullable Long version) {
    return LogoSettingsValidation.forChange(maxBytes, version);
  }

  /**
   * Writes a logo document, its history entry and the security event in one transaction.
   *
   * @param usage the usage
   * @param version the version read before
   * @param update the changed fields of the image
   * @param admin the administrator
   * @param now the time
   * @param before the summary before, or {@code null}
   * @param after the summary after, or {@code null}
   */
  private void write(
      LogoUsage usage,
      long version,
      Update update,
      Administrator admin,
      Instant now,
      @Nullable String before,
      @Nullable String after) {
    List<Document> changes = new ArrayList<>();
    OrganisationService.addChange(changes, usage.historyField(), before, after);
    Document fields =
        new Document("lastChangedAt", Date.from(now))
            .append("lastChangedBy", admin.id().value())
            .append("lastChangedByName", admin.name());
    try {
      organisation.inTransaction(() -> {
        upsertVersioned(usage.documentId(), version, fields, update);
        String entry = organisation.writeHistory(admin, now, "CHANGED", changes);
        organisation.record(
            SecurityEventType.ORGANISATION_CHANGED, admin, entry, usage.historyField());
      });
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
  }

  /**
   * Creates the document with version 1 or updates it on the version read before.
   *
   * @param id the document ID
   * @param version the version read before; 0 creates
   * @param fields fields to set
   * @param update further changes (set or unset)
   */
  private void upsertVersioned(String id, long version, Document fields, Update update) {
    if (version == 0L) {
      Document created = new Document("_id", id).append("version", 1L);
      created.putAll(fields);
      Document set = update.getUpdateObject().get("$set", Document.class);
      if (set != null) {
        created.putAll(set);
      }
      mongo.insert(created, OrganisationCollections.ORGANISATION);
      return;
    }
    update.inc("version", 1L);
    fields.forEach(update::set);
    long modified =
        mongo
            .updateFirst(
                Query.query(where("_id").is(id).and("version").is(version)),
                update,
                OrganisationCollections.ORGANISATION)
            .getModifiedCount();
    if (modified != 1) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
  }

  /**
   * Checks a file against the maximum size in force.
   *
   * @param upload the bytes
   * @param field the field of an error
   * @return the checked logo
   */
  private LogoImage checked(byte[] upload, String field) {
    try {
      return LogoChecks.check(upload, store.logoSettings().maxBytes());
    } catch (LogoRejectedException refused) {
      throw rejected(field, refused.code());
    }
  }

  /**
   * The field error of a refused logo.
   *
   * @param field the field
   * @param code the reason
   * @return the exception
   */
  private static ValidationFailedException rejected(String field, String code) {
    return new ValidationFailedException(List.of(new FieldError(field, code)));
  }

  /**
   * Requires the version read before.
   *
   * @param stored the stored version
   * @param read the version the change is based on
   */
  private static void requireVersion(long stored, long read) {
    if (stored != read) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
  }

  /**
   * The value of the history for a logo: type, size and checksum, never the image (FR-001).
   *
   * @param logo the logo, or {@code null}
   * @return for example {@code PNG, 34 KB, sha256:…}, or {@code null}
   */
  static @Nullable String summary(@Nullable LogoImage logo) {
    if (logo == null) {
      return null;
    }
    int bytes = logo.content().length;
    long kilobytes = (bytes + KILOBYTE - 1L) / KILOBYTE;
    return logo.type().name() + ", " + kilobytes + " KB, sha256:" + logo.sha256();
  }
}

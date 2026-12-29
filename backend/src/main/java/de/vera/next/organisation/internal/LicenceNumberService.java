package de.vera.next.organisation.internal;

import de.vera.next.organisation.InsurerLicence;
import de.vera.next.shared.StateConflictException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * The licence number of the association as insurer (043 FR-020 to FR-022). Administrators maintain
 * it with renewed login, history and security event; the event never contains the number (plan
 * T-S7).
 */
@Service
public class LicenceNumberService implements InsurerLicence {

  /** Field of the history and kind of the security event (043 data-model.md). */
  static final String LICENCE_NUMBER = "LICENCE_NUMBER";

  /** The list with at most one entry, as {@link OrganisationService#replaceSetting} stores it. */
  private static final String ENTRIES = "entries";

  private static final String NUMBER = "number";

  private final MongoTemplate mongo;
  private final OrganisationService organisation;

  /**
   * Creates the service.
   *
   * @param mongo the database
   * @param organisation renewed login, history, security event and transaction
   */
  LicenceNumberService(MongoTemplate mongo, OrganisationService organisation) {
    this.mongo = mongo;
    this.organisation = organisation;
  }

  @Override
  public Optional<String> number() {
    return Optional.ofNullable(current().number());
  }

  /**
   * Reads the number.
   *
   * @return the number with version and last change
   */
  public StoredLicence current() {
    Document document =
        mongo.findById(
            OrganisationCollections.LICENCE_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredLicence(null, 0L, null, null);
    }
    List<Document> entries = document.getList(ENTRIES, Document.class);
    return new StoredLicence(
        entries.isEmpty() ? null : entries.getFirst().getString(NUMBER),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Replaces the number (FR-022): document, history entry and security event in one transaction;
   * without a difference nothing is written.
   *
   * @param number the checked number, or {@code null} for none
   * @param version the version the change is based on; 0 before the first change
   * @param request the request, for the renewed login and the source address
   * @return the stored number
   * @throws OrganisationService.ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredLicence change(@Nullable String number, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    organisation.requireReauthentication(admin, request);
    StoredLicence current = current();
    if (current.version() != version) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
    if (Objects.equals(current.number(), number)) {
      return current;
    }
    List<Document> changes = new ArrayList<>();
    OrganisationService.addChange(changes, LICENCE_NUMBER, current.number(), number);
    organisation.replaceSetting(
        OrganisationCollections.LICENCE_ID,
        version,
        ENTRIES,
        number == null ? List.of() : List.of(new Document(NUMBER, number)),
        admin,
        LICENCE_NUMBER,
        changes);
    return current();
  }

  /**
   * The number with version and last change.
   *
   * @param number the number, or {@code null} without
   * @param version version for changes; 0 before the first change
   * @param lastChangedAt time of the last change, or {@code null}
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredLicence(
      @Nullable String number,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}
}

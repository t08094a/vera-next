package de.vera.next.organisation.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.mongodb.MongoException;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.organisation.AccessContact;
import de.vera.next.organisation.internal.OrganisationStore.StoredOrganisation;
import de.vera.next.organisation.internal.OrganisationStore.StoredSingleItemRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredSumLimits;
import de.vera.next.organisation.internal.OrganisationStore.StoredVatRates;
import de.vera.next.organisation.internal.OrganisationValidation.ValidDetails;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Creation and change of the organisation (006 US1, US3; FR-001 to FR-014; research R3, R4).
 *
 * <p>Security assumptions: the filter chain lets only administrators with both factors call these
 * operations (FR-002); the input was checked by {@link OrganisationValidation}. Both operations
 * need a renewed login of at most 5 minutes (FR-011). The document, the entry of the change history
 * and the security event are written in one transaction; if any of them fails, nothing is stored
 * (FR-013). Values of the organisation never go into security events or logs (plan T-O8).
 */
@Service
public class OrganisationService {

  /** Lifetime of a history entry, like security events (004: 731 days; 006 FR-016). */
  static final Duration HISTORY_LIFETIME = Duration.ofDays(731);

  /** Conflict code for a second organisation. */
  static final String ORGANISATION_EXISTS = "ORGANISATION_EXISTS";

  /** Conflict code for a change based on an outdated version. */
  static final String STALE_VERSION = "STALE_VERSION";

  /** Most attempts of a transaction after write conflicts. */
  static final int MAX_ATTEMPTS = 5;

  /** Reason of a refused change without renewed login. */
  static final String REAUTHENTICATION_REQUIRED = "REAUTHENTICATION_REQUIRED";

  /** Field of the history and kind of the security event for the clearance share (013 FR-011). */
  static final String CLEARANCE_LIMIT = "CLEARANCE_LIMIT";

  /** History field of the range of the clearance work in sum 1 (014 research R5). */
  static final String HARVEST_CLEARANCE_RANGE = "HARVEST_CLEARANCE_RANGE";

  /** Field of the history: months for the valid-from date of a version (020 FR-019). */
  static final String VERSION_VALID_FROM_MONTHS = "VERSION_VALID_FROM_MONTHS";

  /** History field of the rules for single items (019 FR-014). */
  static final String SINGLE_ITEM_RULES = "SINGLE_ITEM_RULES";

  private final MongoTemplate mongo;
  private final OrganisationStore store;
  private final SecurityEventLog events;
  private final RecentReauthentication reauthentication;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param store reading the organisation
   * @param events security events
   * @param reauthentication check of the renewed login
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   */
  OrganisationService(
      MongoTemplate mongo,
      OrganisationStore store,
      SecurityEventLog events,
      RecentReauthentication reauthentication,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.mongo = mongo;
    this.store = store;
    this.events = events;
    this.reauthentication = reauthentication;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Creates the organisation.
   *
   * @param details the checked details
   * @param request the request, for the renewed login and the source address
   * @return the stored organisation
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code ORGANISATION_EXISTS} if it already exists
   */
  public StoredOrganisation create(ValidDetails details, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    Instant now = clock.instant();
    Document organisation =
        detailsDocument(details)
            .append("_id", OrganisationCollections.ID)
            .append("version", 0L)
            .append("createdAt", Date.from(now))
            .append("createdBy", admin.id().value())
            .append("createdByName", admin.name())
            .append("lastChangedAt", Date.from(now))
            .append("lastChangedBy", admin.id().value())
            .append("lastChangedByName", admin.name());
    List<Document> changes = new ArrayList<>();
    for (Field field : Field.values()) {
      addChange(changes, field, null, field.value(details));
    }
    try {
      inTransaction(() -> {
        mongo.insert(organisation, OrganisationCollections.ORGANISATION);
        String entry = writeHistory(admin, now, "CREATED", changes);
        record(SecurityEventType.ORGANISATION_CREATED, admin, entry, "ALL");
      });
    } catch (DuplicateKeyException exists) {
      throw new StateConflictException(ORGANISATION_EXISTS);
    }
    return stored();
  }

  /**
   * Changes the organisation.
   *
   * @param details the checked details
   * @param version the version the change is based on
   * @param request the request, for the renewed login and the source address
   * @return the stored organisation; unchanged if no detail differs
   * @throws ReauthenticationRequiredException without renewed login
   * @throws ResourceNotAccessibleException without organisation
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredOrganisation change(ValidDetails details, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    StoredOrganisation current = store.stored().orElseThrow(ResourceNotAccessibleException::new);
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    ValidDetails before =
        new ValidDetails(
            current.details().name(),
            current.details().shortName(),
            current.details().accessContact());
    List<Document> changes = new ArrayList<>();
    List<String> groups = new ArrayList<>();
    for (Field field : Field.values()) {
      if (addChange(changes, field, field.value(before), field.value(details))
          && !groups.contains(field.group)) {
        groups.add(field.group);
      }
    }
    if (changes.isEmpty()) {
      return current;
    }
    Instant now = clock.instant();
    Update update = new Update().inc("version", 1L);
    // Replaces the whole contact, so a removed e-mail or telephone number disappears.
    detailsDocument(details).forEach(update::set);
    update
        .set("lastChangedAt", Date.from(now))
        .set("lastChangedBy", admin.id().value())
        .set("lastChangedByName", admin.name());
    inTransaction(() -> {
      long modified =
          mongo
              .updateFirst(
                  Query.query(
                      where("_id").is(OrganisationCollections.ID).and("version").is(version)),
                  update,
                  OrganisationCollections.ORGANISATION)
              .getModifiedCount();
      if (modified != 1) {
        throw new StateConflictException(STALE_VERSION);
      }
      String entry = writeHistory(admin, now, "CHANGED", changes);
      record(SecurityEventType.ORGANISATION_CHANGED, admin, entry, String.join("_", groups));
    });
    return stored();
  }

  /**
   * Replaces the VAT rates (008 FR-012, FR-013). Like a change of the organisation: renewed login,
   * the version read before, document, history entry and security event in one transaction; without
   * a difference nothing is written. The first change creates the document.
   *
   * @param kinds the checked kinds of rates with their periods
   * @param version the version the change is based on; 0 while the legal defaults apply
   * @param request the request, for the renewed login and the source address
   * @return the stored rates
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredVatRates changeVatRates(
      List<VatRateKind> kinds, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    StoredVatRates current = store.vatRates();
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    if (current.kinds().equals(kinds)) {
      return current;
    }
    Instant now = clock.instant();
    List<Document> kindDocuments = kinds.stream().map(OrganisationService::kindDocument).toList();
    List<Document> changes = new ArrayList<>();
    addChange(
        changes, "VAT_RATES", VatRateKind.summary(current.kinds()), VatRateKind.summary(kinds));
    try {
      inTransaction(() -> {
        if (version == 0L) {
          mongo.insert(
              new Document("_id", OrganisationCollections.VAT_RATES_ID)
                  .append("version", 1L)
                  .append("kinds", kindDocuments)
                  .append("lastChangedAt", Date.from(now))
                  .append("lastChangedBy", admin.id().value())
                  .append("lastChangedByName", admin.name()),
              OrganisationCollections.ORGANISATION);
        } else {
          long modified =
              mongo
                  .updateFirst(
                      Query.query(
                          where("_id")
                              .is(OrganisationCollections.VAT_RATES_ID)
                              .and("version")
                              .is(version)),
                      new Update()
                          .inc("version", 1L)
                          .set("kinds", kindDocuments)
                          .set("lastChangedAt", Date.from(now))
                          .set("lastChangedBy", admin.id().value())
                          .set("lastChangedByName", admin.name()),
                      OrganisationCollections.ORGANISATION)
                  .getModifiedCount();
          if (modified != 1) {
            throw new StateConflictException(STALE_VERSION);
          }
        }
        String entry = writeHistory(admin, now, "CHANGED", changes);
        record(SecurityEventType.ORGANISATION_CHANGED, admin, entry, "VAT_RATES");
      });
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(STALE_VERSION);
    }
    return store.vatRates();
  }

  /**
   * Replaces the rules for single items (019 FR-014, FR-015). Like a change of the VAT rates:
   * renewed login, the version read before, document, history entry with old and new state and
   * security event in one transaction; without a difference nothing is written. Running plans keep
   * the version valid on their first depreciation (FR-011).
   *
   * @param periods the checked periods by first day
   * @param version the version the change is based on; 0 while the default applies
   * @param request the request, for the renewed login and the source address
   * @return the stored rules
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredSingleItemRules changeSingleItemRules(
      List<SingleItemRulesPeriod> periods, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    StoredSingleItemRules current = store.singleItemRules();
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    String before = SingleItemRulesPeriod.summary(current.periods());
    String after = SingleItemRulesPeriod.summary(periods);
    if (before.equals(after)) {
      return current;
    }
    Instant now = clock.instant();
    List<Document> periodDocuments =
        periods.stream().map(OrganisationService::periodDocument).toList();
    List<Document> changes = new ArrayList<>();
    addChange(changes, SINGLE_ITEM_RULES, before, after);
    try {
      inTransaction(() -> {
        if (version == 0L) {
          mongo.insert(
              new Document("_id", OrganisationCollections.SINGLE_ITEM_RULES_ID)
                  .append("version", 1L)
                  .append("periods", periodDocuments)
                  .append("lastChangedAt", Date.from(now))
                  .append("lastChangedBy", admin.id().value())
                  .append("lastChangedByName", admin.name()),
              OrganisationCollections.ORGANISATION);
        } else {
          long modified =
              mongo
                  .updateFirst(
                      Query.query(
                          where("_id")
                              .is(OrganisationCollections.SINGLE_ITEM_RULES_ID)
                              .and("version")
                              .is(version)),
                      new Update()
                          .inc("version", 1L)
                          .set("periods", periodDocuments)
                          .set("lastChangedAt", Date.from(now))
                          .set("lastChangedBy", admin.id().value())
                          .set("lastChangedByName", admin.name()),
                      OrganisationCollections.ORGANISATION)
                  .getModifiedCount();
          if (modified != 1) {
            throw new StateConflictException(STALE_VERSION);
          }
        }
        String entry = writeHistory(admin, now, "CHANGED", changes);
        record(SecurityEventType.ORGANISATION_CHANGED, admin, entry, SINGLE_ITEM_RULES);
      });
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(STALE_VERSION);
    }
    return store.singleItemRules();
  }

  /**
   * Builds the stored form of a period of the rules for single items; days as {@code yyyy-MM-dd},
   * numbers as plain decimal text, an open end without {@code validUntil}.
   *
   * @param period the period
   * @return the document
   */
  private static Document periodDocument(SingleItemRulesPeriod period) {
    Document document =
        new Document("validFrom", period.validFrom().toString())
            .append("valueLimit", period.values().valueLimit().toPlainString())
            .append("outsideSharePercent", period.values().outsideSharePercent().toPlainString())
            .append("depreciationPercent", period.values().depreciationPercent().toPlainString())
            .append("floor", period.values().floor().toPlainString());
    if (period.validUntil() != null) {
      document.append("validUntil", period.validUntil().toString());
    }
    return document;
  }

  /**
   * Changes the check limits: the highest share of the clearance costs (013 FR-010, FR-011) and the
   * range of the clearance work in sum 1 (014 FR-012). Without difference nothing is stored or
   * logged.
   *
   * @param limits the checked values without trailing zeros
   * @param version the version the change is based on; 0 while the default applies
   * @param request the request, for the renewed login and the source address
   * @return the stored share
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredSumLimits changeSumLimits(
      ClearanceLimitValidation.SumLimits limits, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    StoredSumLimits current = store.sumLimits();
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    String percent = limits.clearanceMaxPercent();
    String low = limits.harvestClearanceMinPercent();
    String high = limits.harvestClearanceMaxPercent();
    Integer entered = limits.versionValidFromMonths();
    int months = entered == null ? current.versionValidFromMonths() : entered;
    List<Document> changes = new ArrayList<>();
    addChange(changes, CLEARANCE_LIMIT, current.clearanceMaxPercent(), percent);
    addChange(
        changes,
        HARVEST_CLEARANCE_RANGE,
        range(current.harvestClearanceMinPercent(), current.harvestClearanceMaxPercent()),
        range(low, high));
    addChange(
        changes,
        VERSION_VALID_FROM_MONTHS,
        Integer.toString(current.versionValidFromMonths()),
        Integer.toString(months));
    if (changes.isEmpty()) {
      return current;
    }
    Instant now = clock.instant();
    String kind = changes.getFirst().getString("field");
    try {
      inTransaction(() -> {
        if (version == 0L) {
          mongo.insert(
              new Document("_id", OrganisationCollections.SUM_LIMITS_ID)
                  .append("version", 1L)
                  .append("clearanceMaxPercent", percent)
                  .append("harvestClearanceMinPercent", low)
                  .append("harvestClearanceMaxPercent", high)
                  .append("versionValidFromMonths", months)
                  .append("lastChangedAt", Date.from(now))
                  .append("lastChangedBy", admin.id().value())
                  .append("lastChangedByName", admin.name()),
              OrganisationCollections.ORGANISATION);
        } else {
          long modified =
              mongo
                  .updateFirst(
                      Query.query(
                          where("_id")
                              .is(OrganisationCollections.SUM_LIMITS_ID)
                              .and("version")
                              .is(version)),
                      new Update()
                          .inc("version", 1L)
                          .set("clearanceMaxPercent", percent)
                          .set("harvestClearanceMinPercent", low)
                          .set("harvestClearanceMaxPercent", high)
                          .set("versionValidFromMonths", months)
                          .set("lastChangedAt", Date.from(now))
                          .set("lastChangedBy", admin.id().value())
                          .set("lastChangedByName", admin.name()),
                      OrganisationCollections.ORGANISATION)
                  .getModifiedCount();
          if (modified != 1) {
            throw new StateConflictException(STALE_VERSION);
          }
        }
        String entry = writeHistory(admin, now, "CHANGED", changes);
        record(SecurityEventType.ORGANISATION_CHANGED, admin, entry, kind);
      });
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(STALE_VERSION);
    }
    return store.sumLimits();
  }

  /**
   * The range of the clearance work as the history shows it, for example {@code 7,5–30}.
   *
   * @param low the lower bound
   * @param high the upper bound
   * @return the text
   */
  private static String range(String low, String high) {
    return low.replace('.', ',') + "–" + high.replace('.', ',');
  }

  /**
   * Builds the stored form of a kind of rates; days as {@code yyyy-MM-dd}, an open end without
   * {@code validUntil}.
   *
   * @param kind the kind
   * @return the document
   */
  private static Document kindDocument(VatRateKind kind) {
    List<Document> periods = new ArrayList<>();
    for (VatRatePeriod period : kind.periods()) {
      Document document =
          new Document("rate", period.rate()).append("validFrom", period.validFrom().toString());
      if (period.validUntil() != null) {
        document.append("validUntil", period.validUntil().toString());
      }
      periods.add(document);
    }
    Document document =
        new Document("label", kind.label()).append("preselected", kind.preselected());
    if (kind.note() != null) {
      document.append("note", kind.note());
    }
    return document.append("periods", periods);
  }

  /**
   * Runs a step in a transaction and repeats it after a write conflict of concurrent transactions,
   * so that the loser of two changes on the same version sees {@code STALE_VERSION} (FR-012).
   *
   * @param step the step
   */
  private void inTransaction(Runnable step) {
    for (int attempt = 1; ; attempt++) {
      try {
        transactions.executeWithoutResult(status -> step.run());
        return;
      } catch (DataAccessException | TransactionException failure) {
        if (attempt >= MAX_ATTEMPTS || !retryable(failure)) {
          throw failure;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * Tells whether MongoDB labelled a failure as transient.
   *
   * @param failure the failure
   * @return {@code true} if the transaction may be repeated
   */
  private static boolean retryable(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof MongoException mongo
          && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Refuses the operation without renewed login and records the refusal.
   *
   * @param admin the administrator
   * @param request the request
   */
  private void requireReauthentication(Administrator admin, HttpServletRequest request) {
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      events.record(
          event(
              SecurityEventType.ACCESS_DENIED,
              admin,
              List.of(),
              Map.of(SecurityEvent.DETAIL_REASON, REAUTHENTICATION_REQUIRED),
              null));
      throw new ReauthenticationRequiredException();
    }
  }

  /**
   * Writes an entry of the change history in the running transaction.
   *
   * @param admin the administrator
   * @param now the time
   * @param action {@code CREATED} or {@code CHANGED}
   * @param changes changed fields with old and new values
   * @return the ID of the entry
   */
  private String writeHistory(
      Administrator admin, Instant now, String action, List<Document> changes) {
    String id = UUID.randomUUID().toString();
    mongo.insert(
        new Document("_id", id)
            .append("occurredAt", Date.from(now))
            .append("userId", admin.id().value())
            .append("userName", admin.name())
            .append("action", action)
            .append("changes", changes)
            .append("expiresAt", Date.from(now.plus(HISTORY_LIFETIME))),
        OrganisationCollections.HISTORY);
    return id;
  }

  /**
   * Records a security event in the running transaction.
   *
   * @param type the type
   * @param admin the administrator
   * @param entry ID of the history entry
   * @param kind changed field groups as constant
   */
  private void record(SecurityEventType type, Administrator admin, String entry, String kind) {
    events.recordInTransaction(
        event(type, admin, List.of(entry), Map.of(SecurityEvent.DETAIL_KIND, kind), null));
  }

  /**
   * Builds a security event of the administrator.
   *
   * @param type the type
   * @param admin the administrator
   * @param subjects affected IDs
   * @param details constant details
   * @param expiresAt end of the event, or {@code null} for the general period
   * @return the event
   */
  private SecurityEvent event(
      SecurityEventType type,
      Administrator admin,
      List<String> subjects,
      Map<String, String> details,
      @Nullable Instant expiresAt) {
    return new SecurityEvent(
        clock.instant(),
        type,
        admin.id(),
        sourceAddress(),
        CorrelationIds.current(),
        subjects,
        null,
        details,
        expiresAt);
  }

  /**
   * Returns the source address of the current request.
   *
   * @return the address, or {@code null} outside a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }

  /**
   * Reads the organisation after a write.
   *
   * @return the organisation
   */
  private StoredOrganisation stored() {
    return store.stored().orElseThrow(() -> new IllegalStateException("organisation missing"));
  }

  /**
   * Builds the stored details.
   *
   * @param details the checked details
   * @return name, short name and contact
   */
  private static Document detailsDocument(ValidDetails details) {
    AccessContact contact = details.accessContact();
    Document contactDocument = new Document("label", contact.label());
    if (contact.email() != null) {
      contactDocument.append("email", contact.email());
    }
    if (contact.phone() != null) {
      contactDocument.append("phone", contact.phone());
    }
    Document document = new Document();
    document.put("name", details.name());
    document.put("shortName", details.shortName());
    document.put("accessContact", contactDocument);
    return document;
  }

  /**
   * Adds a change of a field if the value differs.
   *
   * @param changes list to add to
   * @param field the field
   * @param before old value, or {@code null}
   * @param after new value, or {@code null}
   * @return {@code true} if the value differs
   */
  private static boolean addChange(
      List<Document> changes, Field field, @Nullable String before, @Nullable String after) {
    return addChange(changes, field.name(), before, after);
  }

  /**
   * Adds a change of a named field if the value differs.
   *
   * @param changes list to add to
   * @param field the field name of the history
   * @param before old value, or {@code null}
   * @param after new value, or {@code null}
   * @return {@code true} if the value differs
   */
  private static boolean addChange(
      List<Document> changes, String field, @Nullable String before, @Nullable String after) {
    if (Objects.equals(before, after)) {
      return false;
    }
    Document change = new Document("field", field);
    change.put("before", before);
    change.put("after", after);
    changes.add(change);
    return true;
  }

  /** Fields of the history (data-model.md: organisation_history.changes) and their groups. */
  enum Field {
    /** Full name. */
    NAME("NAME"),
    /** Short name. */
    SHORT_NAME("SHORT_NAME"),
    /** Designation of the contact. */
    ACCESS_CONTACT_LABEL("ACCESS_CONTACT"),
    /** E-mail of the contact. */
    ACCESS_CONTACT_EMAIL("ACCESS_CONTACT"),
    /** Telephone of the contact. */
    ACCESS_CONTACT_PHONE("ACCESS_CONTACT");

    private final String group;

    /**
     * Creates the field.
     *
     * @param group field group named in the security event
     */
    Field(String group) {
      this.group = group;
    }

    /**
     * Reads the value of this field.
     *
     * @param details the details
     * @return the value, or {@code null}
     */
    @Nullable String value(ValidDetails details) {
      return switch (this) {
        case NAME -> details.name();
        case SHORT_NAME -> details.shortName();
        case ACCESS_CONTACT_LABEL -> details.accessContact().label();
        case ACCESS_CONTACT_EMAIL -> details.accessContact().email();
        case ACCESS_CONTACT_PHONE -> details.accessContact().phone();
      };
    }
  }

  /** A create or change was refused because the renewed login is missing (FR-011). */
  public static final class ReauthenticationRequiredException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Creates the exception. */
    ReauthenticationRequiredException() {
      super(REAUTHENTICATION_REQUIRED);
    }
  }
}

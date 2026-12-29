package de.vera.next.organisation.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.organisation.AccessContact;
import de.vera.next.organisation.CertificateLayout;
import de.vera.next.organisation.LetterheadCompleted;
import de.vera.next.organisation.LetterheadTooLongException;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.organisation.LogoImage;
import de.vera.next.organisation.LogoNotDrawableException;
import de.vera.next.organisation.internal.OrganisationStore.StoredAcquirerTerminationRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredHandoverRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredLetterhead;
import de.vera.next.organisation.internal.OrganisationStore.StoredOrganisation;
import de.vera.next.organisation.internal.OrganisationStore.StoredSingleItemRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredSumLimits;
import de.vera.next.organisation.internal.OrganisationStore.StoredSumReviewRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredVatRates;
import de.vera.next.organisation.internal.OrganisationValidation.ValidDetails;
import de.vera.next.organisation.internal.logo.LogoRejectedException;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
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

  /** Reason of a refused change without renewed login. */
  static final String REAUTHENTICATION_REQUIRED = "REAUTHENTICATION_REQUIRED";

  /** Field of the history and kind of the security event for the clearance share (013 FR-011). */
  static final String CLEARANCE_LIMIT = "CLEARANCE_LIMIT";

  /** History field of the range of the clearance work in sum 1 (014 research R5). */
  static final String HARVEST_CLEARANCE_RANGE = "HARVEST_CLEARANCE_RANGE";

  /** Field of the history: months for the valid-from date of a version (020 FR-019). */
  static final String VERSION_VALID_FROM_MONTHS = "VERSION_VALID_FROM_MONTHS";

  /** Field of the history: letterhead of the insurance certificate, without values (021). */
  static final String LETTERHEAD = "LETTERHEAD";

  /** Field of the history: fixed texts of the insurance certificate, without values (021). */
  static final String DOCUMENT_TEXTS = "DOCUMENT_TEXTS";

  /** Field of the history: limit of the line „Schlepper über …“ (021 FR-017). */
  static final String TRACTOR_VALUE_LIMIT = "TRACTOR_VALUE_LIMIT";

  /** Field of the history: most positions of a mandate (024). */
  static final String MAX_POSITIONS = "MAX_POSITIONS";

  /** Field of the history: first number of new mandates (024). */
  static final String FIRST_MANDATE_NUMBER = "FIRST_MANDATE_NUMBER";

  /**
   * Largest sample certificate with a logo: 4 MB, so that a document with many positions stays
   * below the limit of 5 MB of a stored document (021 FR-002, code review 022).
   */
  static final int MAX_SAMPLE_WITH_LOGO = 4 * 1024 * 1024;

  /** History field of the rules for single items (019 FR-014). */
  static final String SINGLE_ITEM_RULES = "SINGLE_ITEM_RULES";

  /** History field of the rule for the handover of the documents (033 FR-010). */
  static final String HANDOVER_RULES = "HANDOVER_RULES";

  /** History field of the rule for the review of the insured sums (040 FR-010). */
  static final String REVIEW_RULES = "REVIEW_RULES";

  /** History field of the period for the termination by the acquirer (042 FR-018). */
  static final String ACQUIRER_TERMINATION_RULES = "ACQUIRER_TERMINATION_RULES";

  private final MongoTemplate mongo;
  private final OrganisationStore store;
  private final SecurityEventLog events;
  private final RecentReauthentication reauthentication;
  private final TransactionTemplate transactions;
  private final Clock clock;
  private final ObjectProvider<CertificateLayout> layout;
  private final ApplicationEventPublisher publisher;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param store reading the organisation
   * @param events security events
   * @param reauthentication check of the renewed login
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   * @param layout the layout of the insurance certificate; only where the module mandate runs
   * @param publisher the event of a completed letterhead
   */
  OrganisationService(
      MongoTemplate mongo,
      OrganisationStore store,
      SecurityEventLog events,
      RecentReauthentication reauthentication,
      PlatformTransactionManager transactionManager,
      Clock clock,
      ObjectProvider<CertificateLayout> layout,
      ApplicationEventPublisher publisher) {
    this.mongo = mongo;
    this.store = store;
    this.events = events;
    this.reauthentication = reauthentication;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
    this.layout = layout;
    this.publisher = publisher;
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
    if (!details.name().equals(before.name())) {
      // The name stands in the head of the certificate (021 FR-020).
      requireFits(details.name(), store.letterhead().values());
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
    List<Document> kindDocuments = kinds.stream().map(OrganisationService::kindDocument).toList();
    List<Document> changes = new ArrayList<>();
    addChange(
        changes, "VAT_RATES", VatRateKind.summary(current.kinds()), VatRateKind.summary(kinds));
    replaceSetting(
        OrganisationCollections.VAT_RATES_ID,
        version,
        "kinds",
        kindDocuments,
        admin,
        "VAT_RATES",
        changes);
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
    List<Document> periodDocuments =
        periods.stream().map(OrganisationService::periodDocument).toList();
    List<Document> changes = new ArrayList<>();
    addChange(changes, SINGLE_ITEM_RULES, before, after);
    replaceSetting(
        OrganisationCollections.SINGLE_ITEM_RULES_ID,
        version,
        "periods",
        periodDocuments,
        admin,
        SINGLE_ITEM_RULES,
        changes);
    return store.singleItemRules();
  }

  /**
   * Replaces the rule for the handover of the documents (033 FR-010). Like a change of the rules
   * for single items: renewed login, the version read before, document, history entry with old and
   * new state and security event in one transaction; without a difference nothing is written.
   * Closed versions keep their stored date.
   *
   * @param periods the checked entries by first day
   * @param version the version the change is based on; 0 while the default applies
   * @param request the request, for the renewed login and the source address
   * @return the stored rule
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredHandoverRules changeHandoverRules(
      List<HandoverRulesPeriod> periods, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    StoredHandoverRules current = store.handoverRules();
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    if (current.periods().equals(periods)) {
      return current;
    }
    List<Document> periodDocuments =
        periods.stream()
            .map(period ->
                new Document("validFrom", period.validFrom().toString())
                    .append("days", period.days()))
            .toList();
    List<Document> changes = new ArrayList<>();
    addChange(
        changes,
        HANDOVER_RULES,
        HandoverRulesPeriod.summary(current.periods()),
        HandoverRulesPeriod.summary(periods));
    replaceSetting(
        OrganisationCollections.HANDOVER_RULES_ID,
        version,
        "periods",
        periodDocuments,
        admin,
        HANDOVER_RULES,
        changes);
    return store.handoverRules();
  }

  /**
   * Replaces the rule for the review of the insured sums (040 FR-010), like the rule for the
   * handover: renewed login, the version read before, document, history entry and security event in
   * one transaction; without a difference nothing is written.
   *
   * @param periods the checked entries by first day
   * @param version the version the change is based on; 0 while the default applies
   * @param request the request, for the renewed login and the source address
   * @return the stored rule
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredSumReviewRules changeSumReviewRules(
      List<SumReviewRulesPeriod> periods, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    StoredSumReviewRules current = store.sumReviewRules();
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    if (current.periods().equals(periods)) {
      return current;
    }
    List<Document> entries =
        periods.stream()
            .map(period ->
                new Document("validFrom", period.validFrom().toString())
                    .append("years", period.rule().years())
                    .append("yearsAfterReview", period.rule().yearsAfterReview())
                    .append("harvestDeviationPercent", period.rule().harvestDeviationPercent()))
            .toList();
    List<Document> changes = new ArrayList<>();
    addChange(
        changes,
        REVIEW_RULES,
        SumReviewRulesPeriod.summary(current.periods()),
        SumReviewRulesPeriod.summary(periods));
    replaceSetting(
        OrganisationCollections.REVIEW_RULES_ID,
        version,
        "periods",
        entries,
        admin,
        REVIEW_RULES,
        changes);
    return store.sumReviewRules();
  }

  /**
   * Replaces the period for the termination by the acquirer (042 FR-018). Like a change of the
   * rules for single items: renewed login, the version read before, document, history entry with
   * old and new state and security event in one transaction; without a difference nothing is
   * written. Recorded terminations stay as they are.
   *
   * @param periods the checked entries by first day
   * @param version the version the change is based on; 0 while the default applies
   * @param request the request, for the renewed login and the source address
   * @return the stored rule
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredAcquirerTerminationRules changeAcquirerTerminationRules(
      List<AcquirerTerminationRulesPeriod> periods, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    StoredAcquirerTerminationRules current = store.acquirerTerminationRules();
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    if (current.periods().equals(periods)) {
      return current;
    }
    List<Document> periodDocuments =
        periods.stream()
            .map(period ->
                new Document("validFrom", period.validFrom().toString())
                    .append("months", period.months()))
            .toList();
    List<Document> changes = new ArrayList<>();
    addChange(
        changes,
        ACQUIRER_TERMINATION_RULES,
        AcquirerTerminationRulesPeriod.summary(current.periods()),
        AcquirerTerminationRulesPeriod.summary(periods));
    replaceSetting(
        OrganisationCollections.ACQUIRER_TERMINATION_RULES_ID,
        version,
        "periods",
        periodDocuments,
        admin,
        ACQUIRER_TERMINATION_RULES,
        changes);
    return store.acquirerTerminationRules();
  }

  /**
   * Writes a setting that consists of a list of entries, its history entry and the security event
   * in one transaction. The first change creates the document.
   *
   * @param id the ID of the setting
   * @param version the version the change is based on; 0 while the default applies
   * @param field the field with the entries
   * @param entries the new entries
   * @param admin the administrator
   * @param kind the kind of the security event
   * @param changes the changes of the history entry
   * @throws StateConflictException {@code STALE_VERSION} if the setting was changed meanwhile
   */
  void replaceSetting(
      String id,
      long version,
      String field,
      List<Document> entries,
      Administrator admin,
      String kind,
      List<Document> changes) {
    Instant now = clock.instant();
    try {
      inTransaction(() -> {
        if (version == 0L) {
          mongo.insert(
              new Document("_id", id)
                  .append("version", 1L)
                  .append(field, entries)
                  .append("lastChangedAt", Date.from(now))
                  .append("lastChangedBy", admin.id().value())
                  .append("lastChangedByName", admin.name()),
              OrganisationCollections.ORGANISATION);
        } else {
          long modified =
              mongo
                  .updateFirst(
                      Query.query(where("_id").is(id).and("version").is(version)),
                      new Update()
                          .inc("version", 1L)
                          .set(field, entries)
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
   * Changes the letterhead and the fixed texts of the insurance certificate (021 FR-011). Without
   * difference nothing is stored or logged. History and security event name the changed parts
   * ({@code LETTERHEAD}, {@code DOCUMENT_TEXTS}) without values.
   *
   * @param values the checked values
   * @param version the version the change is based on; 0 while the defaults apply
   * @param request the request, for the renewed login and the source address
   * @return the stored letterhead
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredLetterhead changeLetterhead(
      LetterheadValues values, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    requireReauthentication(admin, request);
    StoredLetterhead current = store.letterhead();
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    LetterheadValues before = current.values();
    List<Document> changes = new ArrayList<>();
    if (!java.util.Objects.equals(heading(before), heading(values))) {
      changes.add(new Document("field", LETTERHEAD));
    }
    if (!java.util.Objects.equals(texts(before), texts(values))) {
      changes.add(new Document("field", DOCUMENT_TEXTS));
    }
    if (changes.isEmpty()) {
      return current;
    }
    requireFits(organisationName(), values);
    Instant now = clock.instant();
    String kind = changes.getFirst().getString("field");
    Document fields =
        new Document("website", values.website())
            .append("managerName", values.managerName())
            .append("officeAddress", values.officeAddress())
            .append("officePhone", values.officePhone())
            .append("chairman", values.chairman())
            .append("board", values.board())
            .append("bankAccountHolder", values.bankAccountHolder())
            .append("bankIban", values.bankIban())
            .append("bankName", values.bankName())
            .append("mutualityText", values.mutualityText())
            .append("taxNoticeText", values.taxNoticeText())
            .append("receiptText", values.receiptText())
            .append("lastChangedAt", Date.from(now))
            .append("lastChangedBy", admin.id().value())
            .append("lastChangedByName", admin.name());
    try {
      inTransaction(() -> {
        if (version == 0L) {
          Document created =
              new Document("_id", OrganisationCollections.LETTERHEAD_ID).append("version", 1L);
          created.putAll(fields);
          mongo.insert(created, OrganisationCollections.ORGANISATION);
        } else {
          Update update = new Update().inc("version", 1L);
          fields.forEach(update::set);
          long modified =
              mongo
                  .updateFirst(
                      Query.query(
                          where("_id")
                              .is(OrganisationCollections.LETTERHEAD_ID)
                              .and("version")
                              .is(version)),
                      update,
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
    if (!values.incomplete()) {
      publisher.publishEvent(new LetterheadCompleted());
    }
    return store.letterhead();
  }

  /**
   * A sample certificate with invented data and this letterhead, before it is stored (021 FR-020).
   * A selected logo is shown instead of the stored one (022 FR-004); it was checked like an upload.
   *
   * @param values the checked letterhead
   * @param selected the selected, not yet stored logo, or {@code null} for the stored one
   * @return the PDF
   * @throws ValidationFailedException {@code TOO_LONG_FOR_DOCUMENT} if head or foot do not fit,
   *     {@code UNREADABLE} at {@code certificateLogo} if the selected logo cannot be drawn
   */
  public byte[] sampleDocument(LetterheadValues values, @Nullable LogoImage selected) {
    CertificateLayout certificate = layout.getObject();
    LogoImage logo = selected != null ? selected : store.logo(LogoUsage.CERTIFICATE).image();
    try {
      return certificate.sample(organisationName(), values, logo);
    } catch (LetterheadTooLongException tooLong) {
      throw tooLongFor(tooLong);
    } catch (LogoNotDrawableException notDrawable) {
      if (selected != null) {
        throw new ValidationFailedException(
            List.of(new FieldError("certificateLogo", LogoRejectedException.UNREADABLE)));
      }
      // A stored logo that cannot be drawn is left out, as at closing (022 FR-010).
      return sampleWithoutLogo(certificate, values);
    }
  }

  /**
   * The sample without logo.
   *
   * @param certificate the layout
   * @param values the letterhead
   * @return the PDF
   */
  private byte[] sampleWithoutLogo(CertificateLayout certificate, LetterheadValues values) {
    try {
      return certificate.sample(organisationName(), values, null);
    } catch (LetterheadTooLongException tooLong) {
      throw tooLongFor(tooLong);
    }
  }

  /**
   * Requires that head and foot of the certificate fit with this name and letterhead and the stored
   * logo of the certificate (021 FR-020, 022 FR-005).
   *
   * @param name the name of the association
   * @param values the letterhead
   * @throws ValidationFailedException {@code TOO_LONG_FOR_DOCUMENT} on the part that overflows
   */
  private void requireFits(String name, LetterheadValues values) {
    CertificateLayout certificate = layout.getIfAvailable();
    if (certificate == null) {
      return;
    }
    LogoImage logo = store.logo(LogoUsage.CERTIFICATE).image();
    try {
      certificate.sample(name, values, logo);
    } catch (LetterheadTooLongException tooLong) {
      throw tooLongFor(tooLong);
    } catch (LogoNotDrawableException notDrawable) {
      // Documents leave such a logo out (022 FR-010); the letterhead must fit without it.
      sampleWithoutLogo(certificate, values);
    }
  }

  /**
   * Requires that the head of the certificate fits with this logo and the stored name and
   * letterhead (022 FR-005).
   *
   * @param logo the checked logo
   * @param field the field of the error: {@code logo} or {@code certificateLogo}
   * @throws ValidationFailedException {@code TOO_LONG_FOR_DOCUMENT}, {@code UNREADABLE}, or {@code
   *     TOO_LARGE} if the sample with the logo is larger than 4 MB (code review 022)
   */
  void requireLogoFits(LogoImage logo, String field) {
    CertificateLayout certificate = layout.getIfAvailable();
    if (certificate == null) {
      return;
    }
    try {
      byte[] sample = certificate.sample(organisationName(), store.letterhead().values(), logo);
      if (sample.length > MAX_SAMPLE_WITH_LOGO) {
        // The logo is embedded once per document; with it the document must stay well below 5 MB.
        throw new ValidationFailedException(
            List.of(new FieldError(field, LogoRejectedException.TOO_LARGE)));
      }
    } catch (LetterheadTooLongException tooLong) {
      throw new ValidationFailedException(List.of(new FieldError(field, "TOO_LONG_FOR_DOCUMENT")));
    } catch (LogoNotDrawableException notDrawable) {
      throw new ValidationFailedException(
          List.of(new FieldError(field, LogoRejectedException.UNREADABLE)));
    }
  }

  /**
   * The field error of a letterhead that does not fit.
   *
   * @param tooLong the overflow
   * @return the exception with field {@code documentHeader} or {@code documentFooter}
   */
  private static ValidationFailedException tooLongFor(LetterheadTooLongException tooLong) {
    String field =
        tooLong.part() == LetterheadTooLongException.Part.HEADER
            ? "documentHeader"
            : "documentFooter";
    return new ValidationFailedException(List.of(new FieldError(field, "TOO_LONG_FOR_DOCUMENT")));
  }

  /**
   * The name of the association for the head of the certificate.
   *
   * @return the name, or empty before the organisation exists
   */
  private String organisationName() {
    return store.stored().map(stored -> stored.details().name()).orElse("");
  }

  /**
   * The parts of the letterhead without the texts, for the comparison.
   *
   * @param values the letterhead
   * @return the parts in order
   */
  private static List<@Nullable String> heading(LetterheadValues values) {
    return java.util.Arrays.asList(
        values.website(),
        values.managerName(),
        values.officeAddress(),
        values.officePhone(),
        values.chairman(),
        values.board(),
        values.bankAccountHolder(),
        values.bankIban(),
        values.bankName());
  }

  /**
   * The fixed texts, for the comparison.
   *
   * @param values the letterhead
   * @return the texts in order
   */
  private static List<String> texts(LetterheadValues values) {
    return List.of(values.mutualityText(), values.taxNoticeText(), values.receiptText());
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
    String enteredTractor = limits.tractorValueLimit();
    String tractor = enteredTractor == null ? current.tractorValueLimit() : enteredTractor;
    Integer enteredPositions = limits.maxPositions();
    int positions = enteredPositions == null ? current.maxPositions() : enteredPositions;
    Integer enteredFirst = limits.firstMandateNumber();
    int first = enteredFirst == null ? current.firstMandateNumber() : enteredFirst;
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
    addChange(changes, TRACTOR_VALUE_LIMIT, current.tractorValueLimit(), tractor);
    addChange(
        changes,
        MAX_POSITIONS,
        Integer.toString(current.maxPositions()),
        Integer.toString(positions));
    addChange(
        changes,
        FIRST_MANDATE_NUMBER,
        Integer.toString(current.firstMandateNumber()),
        Integer.toString(first));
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
                  .append("tractorValueLimit", tractor)
                  .append("maxPositions", positions)
                  .append("firstMandateNumber", first)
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
                          .set("tractorValueLimit", tractor)
                          .set("maxPositions", positions)
                          .set("firstMandateNumber", first)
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
  void inTransaction(Runnable step) {
    TransactionRetries.run(() -> transactions.executeWithoutResult(status -> step.run()));
  }

  /**
   * Refuses the operation without renewed login and records the refusal.
   *
   * @param admin the administrator
   * @param request the request
   */
  void requireReauthentication(Administrator admin, HttpServletRequest request) {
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
  String writeHistory(Administrator admin, Instant now, String action, List<Document> changes) {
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
  void record(SecurityEventType type, Administrator admin, String entry, String kind) {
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
  static boolean addChange(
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

package de.vera.next.contribution.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.mongodb.MongoException;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Change of the settings by an administrator (009 FR-002 to FR-007, FR-011; research R7; 027
 * FR-006, FR-008, FR-023).
 *
 * <p>Needs a renewed login of at most 5 minutes and the version read before. The document, the
 * entry of the change history and the security event are written in one transaction. A change of
 * creditor ID or IBAN, including the first entry, counts up {@code creditorVersion}, keeps the
 * previous creditor for the notice and makes the notice pending for everyone else.
 */
@ConditionalOnWebApplication
@Service
public class ContributionSettingsService {

  /** Lifetime of a history entry, like the history of the organisation (731 days). */
  static final Duration HISTORY_LIFETIME = Duration.ofDays(731);

  /** Conflict code for a change based on an outdated version. */
  public static final String STALE_VERSION = "STALE_VERSION";

  /** Conflict code for a changed cutoff of a year with a file without confirmation (027 FR-023). */
  public static final String CUTOFF_CHANGE_NOT_CONFIRMED = "CUTOFF_CHANGE_NOT_CONFIRMED";

  /** Reason of a refused change without renewed login. */
  static final String REAUTHENTICATION_REQUIRED = "REAUTHENTICATION_REQUIRED";

  /** Most attempts of a transaction after write conflicts. */
  private static final int MAX_ATTEMPTS = 5;

  /** German date format of the history. */
  private static final DateTimeFormatter GERMAN = DateTimeFormatter.ofPattern("dd.MM.yyyy");

  private final MongoTemplate mongo;
  private final ContributionStore store;
  private final ContributionRuns runs;
  private final ContributionEvents events;
  private final RecentReauthentication reauthentication;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param store reading the settings
   * @param runs the records of the created files
   * @param events security events
   * @param reauthentication check of the renewed login
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   */
  ContributionSettingsService(
      MongoTemplate mongo,
      ContributionStore store,
      ContributionRuns runs,
      ContributionEvents events,
      RecentReauthentication reauthentication,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.mongo = mongo;
    this.store = store;
    this.runs = runs;
    this.events = events;
    this.reauthentication = reauthentication;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Changes the settings.
   *
   * @param settings the checked settings
   * @param version the version read before
   * @param confirmed whether a changed cutoff of a year with a file is confirmed (027 FR-023)
   * @param request the request
   * @return the stored settings
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@value #STALE_VERSION} if the settings changed meanwhile,
   *     {@value #CUTOFF_CHANGE_NOT_CONFIRMED} if the confirmation is needed and missing
   */
  public StoredSettings change(
      ContributionSettings settings, long version, boolean confirmed, HttpServletRequest request) {
    Actor admin = Actor.currentAdministrator();
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      events.record(
          SecurityEventType.ACCESS_DENIED,
          admin,
          List.of(),
          Map.of(SecurityEvent.DETAIL_REASON, REAUTHENTICATION_REQUIRED));
      throw new ReauthenticationRequiredException();
    }
    StoredSettings current = store.stored();
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    ContributionSettings before = current.settings();
    List<Document> changes = changes(before, settings);
    if (changes.isEmpty()) {
      return current;
    }
    if (!confirmed && changesCollectedYear(before, settings)) {
      throw new StateConflictException(CUTOFF_CHANGE_NOT_CONFIRMED);
    }
    write(before, settings, version, changes, admin);
    return store.stored();
  }

  /**
   * Tells whether a change moves or removes the cutoff of the current or previous fiscal year, or
   * the year itself, while a file for this year exists (027 FR-023). The years follow from the
   * settings before, because the files are stored under their first day.
   *
   * @param before the settings before
   * @param after the settings after
   * @return {@code true} if the change needs a confirmation
   */
  private boolean changesCollectedYear(ContributionSettings before, ContributionSettings after) {
    LocalDate today = LocalDate.ofInstant(clock.instant(), ContributionService.BERLIN);
    FiscalYear year = FiscalYear.containing(before.fiscalYearStart(), today);
    return Stream.of(year, year.previous())
        .anyMatch(affected -> !sameCutoff(affected, before, after) && !runs.of(affected).isEmpty());
  }

  /**
   * Tells whether two settings give the same fiscal year with the same cutoff.
   *
   * @param year the fiscal year of the settings before
   * @param before the settings before
   * @param after the settings after
   * @return {@code true} if first day and cutoff are the same
   */
  private static boolean sameCutoff(
      FiscalYear year, ContributionSettings before, ContributionSettings after) {
    return FiscalYear.containing(after.fiscalYearStart(), year.start()).equals(year)
        && before.cutoffIn(year).equals(after.cutoffIn(year));
  }

  /**
   * Writes the settings, the entry of the history and the security event in one transaction.
   *
   * @param before the settings before
   * @param after the settings after
   * @param version the version read before
   * @param changes the changed groups
   * @param admin the administrator
   * @throws StateConflictException {@value #STALE_VERSION} if the settings changed meanwhile
   */
  private void write(
      ContributionSettings before,
      ContributionSettings after,
      long version,
      List<Document> changes,
      Actor admin) {
    boolean creditorChanged = creditorChanged(before.creditor(), after.creditor());
    Instant now = clock.instant();
    Document fields = ContributionStore.document(after);
    fields
        .append("lastChangedAt", Date.from(now))
        .append("lastChangedBy", admin.id().value().toString())
        .append("lastChangedByName", admin.name());
    if (creditorChanged) {
      fields
          .append("creditorChangedAt", Date.from(now))
          .append("creditorChangedBy", admin.id().value().toString())
          .append("creditorChangedByName", admin.name())
          .append("previousCreditor", ContributionStore.creditorDocument(before.creditor()));
    }
    try {
      inTransaction(() -> {
        writeDocument(fields, version, creditorChanged);
        String entry = writeHistory(changes, admin, now);
        events.recordInTransaction(
            SecurityEventType.CONTRIBUTION_SETTINGS_CHANGED,
            admin,
            List.of(entry),
            Map.of(SecurityEvent.DETAIL_KIND, creditorChanged ? "CREDITOR" : "SETTINGS"));
      });
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(STALE_VERSION);
    }
  }

  /**
   * Inserts or updates the document of the settings.
   *
   * @param fields the new values
   * @param version the version read before, 0 if nothing is stored
   * @param creditorChanged whether to count up the version of the creditor
   * @throws StateConflictException {@value #STALE_VERSION} if the settings changed meanwhile
   */
  private void writeDocument(Document fields, long version, boolean creditorChanged) {
    if (version == 0L) {
      mongo.insert(
          new Document(fields)
              .append("_id", ContributionCollections.SETTINGS_ID)
              .append("version", 1L)
              .append("creditorVersion", creditorChanged ? 1L : 0L),
          ContributionCollections.SETTINGS);
      return;
    }
    Update update = new Update().inc("version", 1L);
    fields.forEach(update::set);
    if (creditorChanged) {
      update.inc("creditorVersion", 1L);
    }
    Query sameVersion =
        Query.query(
            where("_id").is(ContributionCollections.SETTINGS_ID).and("version").is(version));
    if (mongo.updateFirst(sameVersion, update, ContributionCollections.SETTINGS).getModifiedCount()
        != 1) {
      throw new StateConflictException(STALE_VERSION);
    }
  }

  /**
   * Adds the entry of the change history.
   *
   * @param changes the changed groups
   * @param admin the administrator
   * @param now the time of the change
   * @return the ID of the entry
   */
  private String writeHistory(List<Document> changes, Actor admin, Instant now) {
    String entry = UUID.randomUUID().toString();
    mongo.insert(
        new Document("_id", entry)
            .append("occurredAt", Date.from(now))
            .append("userId", admin.id().value().toString())
            .append("userName", admin.name())
            .append("changes", changes)
            .append("expiresAt", Date.from(now.plus(HISTORY_LIFETIME))),
        ContributionCollections.HISTORY);
    return entry;
  }

  /**
   * Tells whether creditor ID or IBAN changed; the first entry counts as change.
   *
   * @param before the creditor before
   * @param after the creditor after
   * @return {@code true} if a notice is needed
   */
  static boolean creditorChanged(@Nullable Creditor before, @Nullable Creditor after) {
    if (after == null) {
      return before != null;
    }
    return before == null || !before.id().equals(after.id()) || !before.iban().equals(after.iban());
  }

  /**
   * Lists the changed groups with old and new value as text for the history.
   *
   * @param before the settings before
   * @param after the settings after
   * @return the changes, empty if nothing changed
   */
  static List<Document> changes(ContributionSettings before, ContributionSettings after) {
    List<Document> changes = new ArrayList<>();
    add(changes, "CREDITOR", creditor(before.creditor()), creditor(after.creditor()));
    add(
        changes,
        "FISCAL_YEAR",
        monthDay(before.fiscalYearStart()),
        monthDay(after.fiscalYearStart()));
    add(changes, "REMITTANCE", before.remittance(), after.remittance());
    add(changes, "PREMIUM_RATES", rates(before.premiumRates()), rates(after.premiumRates()));
    add(
        changes,
        "REDUCTION_CUTOFFS",
        cutoffs(before.reductionCutoffs()),
        cutoffs(after.reductionCutoffs()));
    add(changes, "FORMAT_VERSIONS", formats(before), formats(after));
    return changes;
  }

  /**
   * Adds a change if the values differ.
   *
   * @param changes the list
   * @param field the group
   * @param before old value
   * @param after new value
   */
  private static void add(
      List<Document> changes, String field, @Nullable String before, @Nullable String after) {
    if (!Objects.equals(before, after)) {
      changes.add(new Document("field", field).append("before", before).append("after", after));
    }
  }

  /**
   * Describes a creditor for the history; administrators see the full IBAN there.
   *
   * @param creditor the creditor
   * @return the text, or {@code null}
   */
  private static @Nullable String creditor(@Nullable Creditor creditor) {
    if (creditor == null) {
      return null;
    }
    return creditor.id()
        + ", "
        + creditor.name()
        + ", "
        + creditor.iban()
        + (creditor.bic() == null ? "" : ", " + creditor.bic());
  }

  /**
   * Describes the first day of the fiscal year.
   *
   * @param day the day
   * @return for example {@code 01.01.}
   */
  private static String monthDay(java.time.MonthDay day) {
    return String.format("%02d.%02d.", day.getDayOfMonth(), day.getMonthValue());
  }

  /**
   * Describes the premium rates with their notes.
   *
   * @param rates the rates
   * @return for example {@code 0,6 ‰ ab 01.01.2026 (Beschluss 1)}
   */
  private static String rates(List<PremiumRate> rates) {
    List<String> parts = new ArrayList<>();
    for (PremiumRate rate : rates) {
      parts.add(
          rate.perMille().replace('.', ',') + " ‰ " + period(rate.period()) + note(rate.note()));
    }
    return String.join("; ", parts);
  }

  /**
   * Describes the cutoffs for reductions with their notes.
   *
   * @param cutoffs the cutoffs
   * @return for example {@code letzter Tag im Februar ab 01.01.2000}
   */
  private static String cutoffs(List<ReductionCutoff> cutoffs) {
    List<String> parts = new ArrayList<>();
    for (ReductionCutoff cutoff : cutoffs) {
      Integer day = cutoff.day();
      String date =
          day == null
              ? "letzter Tag im "
                  + Month.of(cutoff.month()).getDisplayName(TextStyle.FULL, Locale.GERMAN)
              : String.format("%02d.%02d.", day, cutoff.month());
      parts.add(date + " " + period(cutoff.period()) + note(cutoff.note()));
    }
    return String.join("; ", parts);
  }

  /**
   * Describes the validity of the format versions.
   *
   * @param settings the settings
   * @return for example {@code pain.008.001.08 ab 17.11.2023}
   */
  private static String formats(ContributionSettings settings) {
    List<String> parts = new ArrayList<>();
    for (FormatVersion version : FormatVersion.values()) {
      DatedPeriod period = settings.formatValidity().get(version);
      if (period != null) {
        parts.add(version.code() + " " + period(period));
      }
    }
    return String.join("; ", parts);
  }

  /**
   * Describes the note of a rate or cutoff, so that a change of the note alone is a change too.
   *
   * @param note the note, or {@code null}
   * @return for example {@code " (Beschluss 1)"}, or an empty text
   */
  private static String note(@Nullable String note) {
    return note == null ? "" : " (" + note + ")";
  }

  /**
   * Describes a period.
   *
   * @param period the period
   * @return for example {@code ab 01.01.2026} or {@code 01.01.2026–31.12.2026}
   */
  private static String period(DatedPeriod period) {
    return period.validUntil() == null
        ? "ab " + GERMAN.format(period.validFrom())
        : GERMAN.format(period.validFrom()) + "–" + GERMAN.format(period.validUntil());
  }

  /**
   * Runs a step in a transaction and repeats it after a transient error.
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
}

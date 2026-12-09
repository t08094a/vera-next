package de.vera.next.export.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.identity.AccountDirectory;
import de.vera.next.identity.DirectoryAccount;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.mandate.ExportKind;
import de.vera.next.mandate.ExportScope;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimitExceededException;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Exports of the person with the role „Export“ (005 FR-001, FR-007, FR-011 to FR-015, FR-021,
 * FR-024, FR-025; data-model.md: exports, Validierungsregeln).
 *
 * <p>Security assumptions: the filter chain lets only accounts with the role „Export“ and both
 * factors call this service. Every request checks the input, the renewed login of at most 5
 * minutes, the daily limit and the single running export of the instance; each refusal is recorded.
 * Exports are visible to the requesting person only; foreign, unknown, expired and malformed IDs
 * answer the same. The password is drawn here, handed to the job and the answer, and never stored.
 */
@Service
@ConditionalOnWebApplication
class ExportService {

  /** Longest period of the scope (data-model.md: Validierungsregeln). */
  static final int MAX_YEARS = 30;

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final MongoTemplate mongo;
  private final AccountDirectory directory;
  private final RecentReauthentication reauthentication;
  private final UsageLimiter limiter;
  private final ExportEvents events;
  private final ExportJob job;
  private final ExportStore store;
  private final Clock clock;
  private final boolean fullEnabled;

  /** Problem of a refused request with status and code. */
  static final class Refused extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final HttpStatus status;
    private final String code;

    /**
     * Creates the problem.
     *
     * @param status the HTTP status
     * @param code the problem code
     */
    Refused(HttpStatus status, String code) {
      super(code, null, false, false);
      this.status = status;
      this.code = code;
    }

    /**
     * The HTTP status.
     *
     * @return the status
     */
    HttpStatus status() {
      return status;
    }

    /**
     * The problem code.
     *
     * @return the code
     */
    String code() {
      return code;
    }
  }

  /**
   * An accepted export with the password shown once.
   *
   * @param export the stored export
   * @param password the password
   */
  record Accepted(Document export, String password) {

    /**
     * Hides the password.
     *
     * @return the export ID only
     */
    @Override
    public String toString() {
      return "Accepted[" + export.get("_id") + "]";
    }
  }

  /**
   * A downloadable file.
   *
   * @param file the encrypted archive
   * @param fileName the name for the download, without contents
   */
  record Download(Path file, String fileName) {}

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param directory trusted persons and user names
   * @param reauthentication the check of the renewed login
   * @param limiter the daily limit
   * @param events security events
   * @param job the background job
   * @param store the export directory
   * @param clock time source
   * @param fullEnabled whether the operator enabled the full export ({@code
   *     vera.export.full-enabled})
   */
  @SuppressWarnings("TooManyParameters") // collaborators of the service and one setting
  ExportService(
      MongoTemplate mongo,
      AccountDirectory directory,
      RecentReauthentication reauthentication,
      UsageLimiter limiter,
      ExportEvents events,
      ExportJob job,
      ExportStore store,
      Clock clock,
      @Value("${vera.export.full-enabled:false}") boolean fullEnabled) {
    this.mongo = mongo;
    this.directory = directory;
    this.reauthentication = reauthentication;
    this.limiter = limiter;
    this.events = events;
    this.job = job;
    this.store = store;
    this.clock = clock;
    this.fullEnabled = fullEnabled;
  }

  /**
   * Tells whether the full export is offered (FR-025).
   *
   * @return whether it is enabled
   */
  boolean fullEnabled() {
    return fullEnabled;
  }

  /**
   * The trusted persons for the scope of one person.
   *
   * @return ID and user name, ordered by user name
   */
  List<DirectoryAccount> trustedPersons() {
    return directory.trustedPersons();
  }

  /**
   * The own exports of the last 24 hours and those still available.
   *
   * @param user the requesting person
   * @return the stored exports, newest first
   */
  List<Document> list(UserId user) {
    Instant since = clock.instant().minus(ExportJob.AVAILABLE);
    Query query =
        Query.query(
                where("requestedBy")
                    .is(user.value())
                    .orOperator(
                        where("requestedAt").gte(Date.from(since)),
                        where("status").in(ExportCollections.RUNNING, ExportCollections.READY)))
            .with(Sort.by(Sort.Direction.DESC, "requestedAt"));
    return mongo.find(query, Document.class, ExportCollections.EXPORTS);
  }

  /**
   * An own export.
   *
   * @param user the requesting person
   * @param id the export ID as text
   * @return the stored export
   * @throws ResourceNotAccessibleException for foreign, unknown and malformed IDs
   */
  Document get(UserId user, String id) {
    return own(user, id).orElseThrow(ResourceNotAccessibleException::new);
  }

  /**
   * Requests an export: input, then renewed login, then the running export of the instance and the
   * daily limit; the file is created in the background.
   *
   * @param user the requesting person
   * @param username her user name
   * @param input the unchecked body
   * @param request the request
   * @return the stored export and the password
   * @throws Refused for a refusal with its own code
   * @throws ValidationFailedException if the input breaks a rule
   * @throws UsageLimitExceededException after 10 exports on the same day
   */
  Accepted request(UserId user, String username, ExportInput input, HttpServletRequest request) {
    Checked checked = check(user, input);
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      throw refuse(user, HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    if (mongo.exists(
        Query.query(where("status").is(ExportCollections.RUNNING)), ExportCollections.EXPORTS)) {
      throw refuse(user, HttpStatus.CONFLICT, "EXPORT_RUNNING");
    }
    Instant countedAt;
    try {
      countedAt = limiter.consume(user, UsageKind.EXPORT);
    } catch (UsageLimitExceededException exhausted) {
      events.rejected(user, ExportEvents.CREATE, "USAGE_LIMIT_EXCEEDED");
      throw exhausted;
    }
    UUID id = UUID.randomUUID();
    Instant now = clock.instant();
    Document export =
        new Document("_id", id)
            .append("kind", checked.kind().name())
            .append("scope", scopeDocument(checked))
            .append("requestedBy", user.value())
            .append("requestedByName", username)
            .append("requestedAt", Date.from(now))
            .append("status", ExportCollections.RUNNING);
    try {
      mongo.insert(export, ExportCollections.EXPORTS);
    } catch (DuplicateKeyException running) {
      limiter.release(user, UsageKind.EXPORT, countedAt);
      throw refuse(user, HttpStatus.CONFLICT, "EXPORT_RUNNING");
    }
    char[] password = ExportPasswords.next();
    String shown = new String(password);
    job.start(
        new ExportJob.Order(
            id, user, checked.kind(), checked.scope(), checked.trustedPerson(), password));
    return new Accepted(export, shown);
  }

  /**
   * The file of an own, finished and not expired export; records the download.
   *
   * @param user the requesting person
   * @param id the export ID as text
   * @return the file and its name
   * @throws ResourceNotAccessibleException in every other case, always the same
   */
  Download download(UserId user, String id) {
    Optional<Document> export = own(user, id);
    Instant now = clock.instant();
    Optional<Path> file =
        export
            .filter(found -> ExportCollections.READY.equals(found.getString("status")))
            .filter(found -> found.getDate("expiresAt").toInstant().isAfter(now))
            .flatMap(found -> store.ready(found.get("_id", UUID.class)));
    if (export.isEmpty() || file.isEmpty()) {
      events.rejected(user, ExportEvents.DOWNLOAD, "NOT_FOUND");
      throw new ResourceNotAccessibleException();
    }
    Document found = export.get();
    events.downloaded(user, found.get("_id", UUID.class).toString());
    return new Download(file.get(), fileName(found));
  }

  /**
   * The name of the downloaded file (contracts/export-format.md): date of creation and kind only.
   *
   * @param export the stored export
   * @return the name
   */
  static String fileName(Document export) {
    Date finished = export.getDate("finishedAt");
    LocalDate day =
        (finished == null ? export.getDate("requestedAt") : finished)
            .toInstant()
            .atZone(BERLIN)
            .toLocalDate();
    String kind =
        ExportKind.FULL.name().equals(export.getString("kind")) ? "vollexport" : "finanzbehoerde";
    return "vera-export-" + day + "-" + kind + ".zip";
  }

  /**
   * Finds an own export; malformed IDs find nothing.
   *
   * @param user the requesting person
   * @param id the export ID as text
   * @return the export
   */
  private Optional<Document> own(UserId user, String id) {
    UUID uuid;
    try {
      uuid = UUID.fromString(id);
    } catch (IllegalArgumentException malformed) {
      return Optional.empty();
    }
    if (!uuid.toString().equals(id.toLowerCase(java.util.Locale.ROOT))) {
      return Optional.empty();
    }
    Criteria own = where("_id").is(uuid).and("requestedBy").is(user.value());
    return Optional.ofNullable(
        mongo.findOne(Query.query(own), Document.class, ExportCollections.EXPORTS));
  }

  /**
   * The checked input.
   *
   * @param kind the kind
   * @param scope the scope
   * @param accountId the trusted person of the scope, if any
   * @param trustedPerson her user name, if any
   */
  private record Checked(
      ExportKind kind,
      ExportScope scope,
      @Nullable UUID accountId,
      @Nullable String trustedPerson) {}

  /**
   * Checks the input (data-model.md: Validierungsregeln).
   *
   * @param user the requesting person
   * @param input the body
   * @return the checked input
   * @throws Refused {@code FULL_EXPORT_DISABLED} or {@code PURPOSE_NOT_CONFIRMED}
   * @throws ValidationFailedException for field errors
   */
  private Checked check(UserId user, ExportInput input) {
    List<FieldError> errors = new ArrayList<>();
    ExportKind kind = null;
    if (input.kind() == null) {
      errors.add(new FieldError("kind", "REQUIRED"));
    } else if ("TAX_AUDIT".equals(input.kind()) || "FULL".equals(input.kind())) {
      kind = ExportKind.valueOf(input.kind());
    } else {
      errors.add(new FieldError("kind", "INVALID"));
    }
    if (kind == ExportKind.FULL && !fullEnabled) {
      throw refuse(user, HttpStatus.FORBIDDEN, "FULL_EXPORT_DISABLED");
    }
    if (kind == ExportKind.TAX_AUDIT && input.purposeConfirmed() != null) {
      errors.add(new FieldError("purposeConfirmed", "NOT_ALLOWED"));
    }
    ExportInput.Scope scope = input.scope();
    Checked checked = null;
    if (scope == null || scope.type() == null) {
      errors.add(new FieldError("scope.type", "REQUIRED"));
    } else if (kind != null) {
      checked = scope(kind, scope, errors);
    }
    if (!errors.isEmpty() || kind == null || checked == null) {
      if (errors.isEmpty()) {
        errors.add(new FieldError("scope.type", "INVALID"));
      }
      events.rejected(user, ExportEvents.CREATE, "INVALID_INPUT");
      throw new ValidationFailedException(errors);
    }
    if (kind == ExportKind.FULL && !Boolean.TRUE.equals(input.purposeConfirmed())) {
      throw refuse(user, HttpStatus.UNPROCESSABLE_CONTENT, "PURPOSE_NOT_CONFIRMED");
    }
    return checked;
  }

  /**
   * Checks the scope.
   *
   * @param kind the kind, already checked
   * @param scope the scope of the body
   * @param errors collected field errors
   * @return the checked input, or {@code null} with errors
   */
  private @Nullable Checked scope(
      ExportKind kind, ExportInput.Scope scope, List<FieldError> errors) {
    String type = scope.type();
    boolean person = "TRUSTED_PERSON".equals(type);
    boolean period = "PERIOD".equals(type);
    if (!"ALL".equals(type) && !person && !period) {
      errors.add(new FieldError("scope.type", "INVALID"));
      return null;
    }
    if (kind == ExportKind.FULL && !"ALL".equals(type)) {
      errors.add(new FieldError("scope.type", "NOT_ALLOWED"));
      return null;
    }
    if (!person && scope.accountId() != null) {
      errors.add(new FieldError("scope.accountId", "NOT_ALLOWED"));
    }
    if (!period && (scope.from() != null || scope.to() != null)) {
      errors.add(new FieldError(scope.from() != null ? "scope.from" : "scope.to", "NOT_ALLOWED"));
    }
    if (person) {
      return trustedPerson(kind, scope.accountId(), errors);
    }
    if (period) {
      return period(kind, scope, errors);
    }
    return errors.isEmpty() ? new Checked(kind, ExportScope.all(), null, null) : null;
  }

  /**
   * Checks the scope of one trusted person.
   *
   * @param kind the kind
   * @param accountId the account ID as text
   * @param errors collected field errors
   * @return the checked input, or {@code null} with errors
   */
  private @Nullable Checked trustedPerson(
      ExportKind kind, @Nullable String accountId, List<FieldError> errors) {
    if (accountId == null) {
      errors.add(new FieldError("scope.accountId", "REQUIRED"));
      return null;
    }
    Optional<DirectoryAccount> account =
        directory.trustedPersons().stream()
            .filter(found -> found.id().value().toString().equals(accountId))
            .findFirst();
    if (account.isEmpty()) {
      errors.add(new FieldError("scope.accountId", "INVALID"));
      return null;
    }
    if (!errors.isEmpty()) {
      return null;
    }
    UserId owner = account.get().id();
    return new Checked(
        kind, ExportScope.trustedPerson(owner), owner.value(), account.get().username());
  }

  /**
   * Checks the scope of a period: both days, {@code from ≤ to}, at most 30 years, {@code to} not
   * after one year from today.
   *
   * @param kind the kind
   * @param scope the scope of the body
   * @param errors collected field errors
   * @return the checked input, or {@code null} with errors
   */
  private @Nullable Checked period(
      ExportKind kind, ExportInput.Scope scope, List<FieldError> errors) {
    LocalDate from = date(scope.from(), "scope.from", errors);
    LocalDate to = date(scope.to(), "scope.to", errors);
    if (from == null || to == null) {
      return null;
    }
    LocalDate today = clock.instant().atZone(BERLIN).toLocalDate();
    if (from.isAfter(to)) {
      errors.add(new FieldError("scope.to", "BEFORE_FROM"));
    } else if (to.isAfter(from.plusYears(MAX_YEARS))) {
      errors.add(new FieldError("scope.to", "TOO_LONG"));
    }
    if (to.isAfter(today.plusYears(1))) {
      errors.add(new FieldError("scope.to", "TOO_LATE"));
    }
    return errors.isEmpty() ? new Checked(kind, ExportScope.period(from, to), null, null) : null;
  }

  /**
   * Reads a day.
   *
   * @param text the day as {@code YYYY-MM-DD}
   * @param field the field name
   * @param errors collected field errors
   * @return the day, or {@code null} with an error
   */
  private static @Nullable LocalDate date(
      @Nullable String text, String field, List<FieldError> errors) {
    if (text == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (!text.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
      errors.add(new FieldError(field, "INVALID"));
      return null;
    }
    try {
      return LocalDate.parse(text);
    } catch (DateTimeParseException invalid) {
      errors.add(new FieldError(field, "INVALID"));
      return null;
    }
  }

  /**
   * The stored scope (data-model.md: exports.scope).
   *
   * @param checked the checked input
   * @return the document
   */
  private static Document scopeDocument(Checked checked) {
    ExportScope scope = checked.scope();
    Document document = new Document("type", scope.type().name());
    if (checked.accountId() != null) {
      document.append("accountId", checked.accountId()).append("username", checked.trustedPerson());
    }
    if (scope.from() != null && scope.to() != null) {
      document.append("from", scope.from().toString()).append("to", scope.to().toString());
    }
    return document;
  }

  /**
   * Records a refusal and builds the problem.
   *
   * @param user the requesting person
   * @param status the HTTP status
   * @param code the problem code
   * @return the problem to throw
   */
  private Refused refuse(UserId user, HttpStatus status, String code) {
    events.rejected(user, ExportEvents.CREATE, code);
    return new Refused(status, code);
  }
}

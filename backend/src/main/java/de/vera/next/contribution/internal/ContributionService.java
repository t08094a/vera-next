package de.vera.next.contribution.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.contribution.internal.CollectionCalculator.Terms;
import de.vera.next.contribution.internal.ContributionRuns.Run;
import de.vera.next.contribution.internal.Pain008Writer.Header;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.xml.stream.XMLStreamException;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;

/**
 * Preview and file of the contribution collection for holders of the role „Lastschrift“ (009 FR-012
 * to FR-021; plan T-C1 to T-C8; 027 FR-018 to FR-021).
 *
 * <p>The holder chooses the day whose state counts; fiscal year, rate and cutoff follow from it.
 * Due date and format version are checked against the day of creation (Europe/Berlin). Every call
 * checks the role again, reads settings and mandates and computes the collection anew. The file
 * needs a renewed login, is returned at once and never stored; only its record without contents is
 * kept.
 */
@ConditionalOnWebApplication
@Service
public class ContributionService {

  /** Time zone of the business days. */
  static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Characters of the random part of a message ID. */
  private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

  /** Length of the random part of a message ID. */
  private static final int RANDOM_LENGTH = 16;

  /** Compact day for security events. */
  private static final DateTimeFormatter COMPACT = DateTimeFormatter.BASIC_ISO_DATE;

  private final ContributionStore store;
  private final CreditorReviews reviews;
  private final ContributionRuns runs;
  private final ContributionEvents events;
  private final CollectionCalculator calculator;
  private final RecentReauthentication reauthentication;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param store the settings
   * @param reviews the notice after a change of the creditor
   * @param runs the records of created files
   * @param events security events
   * @param calculator the computation of the contributions
   * @param reauthentication check of the renewed login
   * @param clock time source
   */
  ContributionService(
      ContributionStore store,
      CreditorReviews reviews,
      ContributionRuns runs,
      ContributionEvents events,
      CollectionCalculator calculator,
      RecentReauthentication reauthentication,
      Clock clock) {
    this.store = store;
    this.reviews = reviews;
    this.runs = runs;
    this.events = events;
    this.calculator = calculator;
    this.reauthentication = reauthentication;
    this.clock = clock;
  }

  /**
   * What a holder of the role sees before choosing (009 FR-012, FR-013).
   *
   * @param today the day of creation
   * @param settings the stored settings
   * @param years the running and the previous fiscal year with what applies
   * @param creditorNoticePending whether the notice after a change of the creditor is open
   * @param creditorChecked whether the creditor was checked by a second person
   */
  public record Overview(
      LocalDate today,
      StoredSettings settings,
      List<YearOption> years,
      boolean creditorNoticePending,
      boolean creditorChecked) {}

  /**
   * A fiscal year to choose.
   *
   * @param year the fiscal year
   * @param rate the premium rate, or {@code null}
   * @param cutoffDate the cutoff for reductions, or {@code null}
   * @param versions the offered format versions, newest first
   * @param runs the files created before for exactly this year, newest first
   */
  public record YearOption(
      FiscalYear year,
      @Nullable PremiumRate rate,
      @Nullable LocalDate cutoffDate,
      List<FormatVersion> versions,
      List<Run> runs) {}

  /**
   * What the holder asks for, not checked yet.
   *
   * @param referenceDate the day whose state counts
   * @param formatVersion the name of the format version
   * @param dueDate the due date
   */
  public record Selection(LocalDate referenceDate, String formatVersion, LocalDate dueDate) {}

  /**
   * Numbers and sums of the preview the holder saw last (027 FR-021).
   *
   * @param debitCount number of debits
   * @param debitCents sum of the debits in cents
   * @param listCount number of mandates on the list
   * @param listCents sum of the list in cents
   */
  public record Expected(int debitCount, long debitCents, int listCount, long listCents) {

    /**
     * Tells whether a collection still has these numbers and sums.
     *
     * @param collection the collection computed now
     * @return {@code true} if nothing differs
     */
    boolean matches(CollectionResult collection) {
      return debitCount == collection.debits().size()
          && debitCents == collection.debitCents()
          && listCount == collection.list().size()
          && listCents == collection.listCents();
    }
  }

  /**
   * The request for a file.
   *
   * @param selection what the holder asks for
   * @param expected the numbers of the preview seen last
   * @param repeatConfirmed whether the holder confirmed the warning about earlier files
   */
  public record FileOrder(Selection selection, Expected expected, boolean repeatConfirmed) {}

  /**
   * A checked choice of the holder.
   *
   * @param referenceDate the day whose state counts
   * @param year the fiscal year that contains it
   * @param version the format version
   * @param dueDate the due date
   */
  public record Choice(
      LocalDate referenceDate, FiscalYear year, FormatVersion version, LocalDate dueDate) {}

  /**
   * A preview (009 FR-017, FR-018).
   *
   * @param choice the choice
   * @param creditor the creditor
   * @param collection the computed collection
   * @param previousRuns the files created before for the same or an overlapping fiscal year (034)
   */
  public record Preview(
      Choice choice, Creditor creditor, CollectionResult collection, List<Run> previousRuns) {}

  /**
   * A created file.
   *
   * @param fileName the file name
   * @param xml the XML, encoded as UTF-8 when sent
   * @param run the record
   */
  public record File(String fileName, String xml, Run run) {}

  /**
   * Returns the overview.
   *
   * @return the overview of today
   */
  public Overview overview() {
    Actor actor = Actor.currentDirectDebit();
    LocalDate today = today();
    StoredSettings stored = store.stored();
    ContributionSettings settings = stored.settings();
    FiscalYear running = FiscalYear.containing(settings.fiscalYearStart(), today);
    List<YearOption> years = new ArrayList<>();
    for (FiscalYear year : List.of(running, running.previous())) {
      years.add(
          new YearOption(
              year,
              settings.rateFor(year).orElse(null),
              settings.cutoffIn(year).orElse(null),
              FormatVersion.offered(settings.formatValidity(), year, today),
              runs.of(year)));
    }
    return new Overview(
        today,
        stored,
        years,
        reviews.pending(stored, actor.id()),
        reviews.checkedByOthers(stored, actor.id()));
  }

  /**
   * Confirms that the holder checked the changed creditor details (009 FR-007).
   *
   * @param version the creditor version the holder saw
   * @throws StateConflictException {@code STALE_VERSION} if it changed again
   */
  public void confirmCreditor(long version) {
    Actor actor = Actor.current();
    StoredSettings stored = store.stored();
    if (stored.creditorVersion() != version || version == 0) {
      throw new StateConflictException(ContributionSettingsService.STALE_VERSION);
    }
    reviews.confirm(actor.id(), version);
    events.record(
        SecurityEventType.CREDITOR_CHANGE_CONFIRMED,
        actor,
        List.of(),
        Map.of(SecurityEvent.DETAIL_COUNT, Long.toString(version)));
  }

  /**
   * Computes a preview with the list for invoices (009 FR-016, FR-017).
   *
   * @param selection what the holder asks for
   * @return the preview
   * @throws ValidationFailedException if the reference day is outside the allowed days
   * @throws StateConflictException with the reason if the choice is not possible
   */
  public Preview preview(Selection selection) {
    Actor actor = Actor.currentDirectDebit();
    Prepared prepared = prepare(actor, selection);
    CollectionResult collection = calculator.compute(prepared.terms());
    Map<String, String> details = details(collection);
    details.put(
        SecurityEvent.DETAIL_COUNT,
        Integer.toString(collection.debits().size() + collection.list().size()));
    events.record(SecurityEventType.CONTRIBUTION_PREVIEWED, actor, List.of(), details);
    return new Preview(
        prepared.choice(),
        prepared.creditor(),
        collection,
        runs.overlapping(prepared.choice().year()));
  }

  /**
   * Creates the file (009 FR-018 to FR-022).
   *
   * @param order the request for the file
   * @param request the HTTP request
   * @return the file
   * @throws ReauthenticationRequiredException without renewed login
   * @throws ValidationFailedException if the reference day is outside the allowed days
   * @throws StateConflictException with the reason if the file is not possible, {@code
   *     PREVIEW_OUTDATED} if the collection differs from the preview seen last (027 FR-021)
   */
  public File create(FileOrder order, HttpServletRequest request) {
    Actor actor = Actor.currentDirectDebit();
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      events.rejected(actor, ContributionSettingsService.REAUTHENTICATION_REQUIRED);
      throw new ReauthenticationRequiredException();
    }
    Prepared prepared = prepare(actor, order.selection());
    Choice choice = prepared.choice();
    boolean repeat = !runs.overlapping(choice.year()).isEmpty();
    if (repeat && !order.repeatConfirmed()) {
      throw refused(actor, "REPEAT_NOT_CONFIRMED");
    }
    CollectionResult collection = calculator.compute(prepared.terms());
    if (!order.expected().matches(collection)) {
      throw refused(actor, "PREVIEW_OUTDATED");
    }
    if (collection.debits().isEmpty()) {
      throw refused(actor, "NO_DEBITS");
    }
    Instant now = clock.instant();
    byte[] content = write(prepared, collection, now);
    Run run = run(choice, collection, new Creation(now, actor.name(), sha256(content), repeat));
    runs.add(run, actor.id().value().toString());
    recordFile(actor, run, collection);
    return new File(
        fileName(choice), new String(content, java.nio.charset.StandardCharsets.UTF_8), run);
  }

  /**
   * Writes the debits as pain.008 file.
   *
   * @param prepared the checked choice with creditor
   * @param collection the collection
   * @param now the time of creation
   * @return the file, encoded as UTF-8
   */
  private byte[] write(Prepared prepared, CollectionResult collection, Instant now) {
    Creditor creditor = prepared.creditor();
    Header header =
        new Header(
            messageId(prepared.choice().year()),
            now.atZone(BERLIN).toOffsetDateTime(),
            creditor.name(),
            creditor.iban(),
            creditor.bic(),
            creditor.id(),
            prepared.choice().dueDate());
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      Pain008Writer.write(prepared.choice().version(), header, collection.debits(), out);
    } catch (XMLStreamException failure) {
      throw new IllegalStateException("file could not be written", failure);
    }
    return out.toByteArray();
  }

  /**
   * How a file came about.
   *
   * @param at the time
   * @param by user name of the creator
   * @param checksum SHA-256 of the file
   * @param repeat whether it is a further file for the same or an overlapping fiscal year
   */
  private record Creation(Instant at, String by, String checksum, boolean repeat) {}

  /**
   * Builds the record of a file (009 FR-021, 027 FR-012).
   *
   * @param choice the choice
   * @param collection the collection
   * @param creation how the file came about
   * @return the record without contents
   */
  private static Run run(Choice choice, CollectionResult collection, Creation creation) {
    return new Run(
        UUID.randomUUID().toString(),
        choice.year().start(),
        choice.version(),
        choice.dueDate(),
        creation.at(),
        creation.by(),
        collection.debits().size(),
        collection.debitCents(),
        collection.list().size(),
        collection.rate().perMille(),
        creation.checksum(),
        creation.repeat(),
        collection.referenceDate(),
        collection.cutoffDate(),
        collection.raisedCount(),
        collection.archivedCount());
  }

  /**
   * Records the security event of a created file.
   *
   * @param actor the holder
   * @param run the record of the file
   * @param collection the collection
   */
  private void recordFile(Actor actor, Run run, CollectionResult collection) {
    Map<String, String> details = details(collection);
    details.put(SecurityEvent.DETAIL_VERSION, Integer.toString(run.formatVersion().variant()));
    details.put(SecurityEvent.DETAIL_COUNT, Integer.toString(run.debitCount()));
    details.put(SecurityEvent.DETAIL_TO, COMPACT.format(run.dueDate()));
    details.put(SecurityEvent.DETAIL_CHECKSUM, run.sha256());
    if (run.repeatConfirmed()) {
      details.put(SecurityEvent.DETAIL_ACTION, "REPEAT_CONFIRMED");
    }
    events.record(SecurityEventType.CONTRIBUTION_FILE_CREATED, actor, List.of(run.id()), details);
  }

  /**
   * Days and counts of a collection for a security event, without names, mandate numbers and sums
   * (027 FR-012).
   *
   * @param collection the collection
   * @return the details, to be completed
   */
  private static Map<String, String> details(CollectionResult collection) {
    Map<String, String> details = new HashMap<>();
    details.put(SecurityEvent.DETAIL_FROM, COMPACT.format(collection.year().start()));
    details.put(SecurityEvent.DETAIL_REFERENCE_DATE, COMPACT.format(collection.referenceDate()));
    details.put(SecurityEvent.DETAIL_CUTOFF_DATE, COMPACT.format(collection.cutoffDate()));
    details.put(SecurityEvent.DETAIL_RAISED_COUNT, Integer.toString(collection.raisedCount()));
    details.put(SecurityEvent.DETAIL_ARCHIVED_COUNT, Integer.toString(collection.archivedCount()));
    return details;
  }

  /**
   * Names the file.
   *
   * @param choice the choice
   * @return for example {@code lastschrift-2026-pain.008.001.08-20261201.xml}
   */
  private static String fileName(Choice choice) {
    return "lastschrift-"
        + choice.year().label().replace('/', '-')
        + "-"
        + choice.version().code()
        + "-"
        + COMPACT.format(choice.dueDate())
        + ".xml";
  }

  /**
   * The checked choice with what it needs.
   *
   * @param choice the choice
   * @param creditor the creditor
   * @param terms what the contributions are computed with
   */
  private record Prepared(Choice choice, Creditor creditor, Terms terms) {}

  /**
   * Checks a choice against the settings of today.
   *
   * @param actor the holder
   * @param selection what the holder asks for
   * @return the prepared choice
   * @throws ValidationFailedException if the reference day is outside the allowed days
   * @throws StateConflictException with the reason if not possible
   */
  private Prepared prepare(Actor actor, Selection selection) {
    LocalDate today = today();
    StoredSettings stored = store.stored();
    ContributionSettings settings = stored.settings();
    FiscalYear year = fiscalYear(actor, settings, selection.referenceDate(), today);
    Creditor creditor = settings.creditor();
    if (creditor == null) {
      throw refused(actor, "NO_CREDITOR");
    }
    if (!reviews.checkedByOthers(stored, actor.id())) {
      throw refused(actor, "CREDITOR_NOT_CHECKED");
    }
    PremiumRate rate = settings.rateFor(year).orElseThrow(() -> refused(actor, "NO_PREMIUM_RATE"));
    LocalDate cutoff =
        settings.cutoffIn(year).orElseThrow(() -> refused(actor, "NO_REDUCTION_CUTOFF"));
    FormatVersion version =
        FormatVersion.byCode(selection.formatVersion())
            .filter(found ->
                FormatVersion.offered(settings.formatValidity(), year, today).contains(found))
            .orElseThrow(() -> refused(actor, "FORMAT_VERSION_NOT_ALLOWED"));
    if (!CollectionDates.allowed(selection.dueDate(), today)) {
      throw refused(actor, "DUE_DATE_NOT_ALLOWED");
    }
    return new Prepared(
        new Choice(selection.referenceDate(), year, version, selection.dueDate()),
        creditor,
        new Terms(selection.referenceDate(), year, rate, cutoff, settings));
  }

  /**
   * Finds the fiscal year of the reference day, which must lie between the first day of the
   * previous fiscal year and today, both included (027 FR-018, FR-019).
   *
   * @param actor the holder
   * @param settings the settings
   * @param referenceDate the reference day
   * @param today the day of creation
   * @return the running or the previous fiscal year
   * @throws ValidationFailedException for any other day; recorded as refusal
   */
  private FiscalYear fiscalYear(
      Actor actor, ContributionSettings settings, LocalDate referenceDate, LocalDate today) {
    FiscalYear running = FiscalYear.containing(settings.fiscalYearStart(), today);
    if (referenceDate.isAfter(today) || referenceDate.isBefore(running.previous().start())) {
      events.rejected(actor, "REFERENCE_DATE_NOT_ALLOWED");
      throw new ValidationFailedException(List.of(new FieldError("referenceDate", "OUT_OF_RANGE")));
    }
    return running.contains(referenceDate) ? running : running.previous();
  }

  /**
   * Records a refusal and builds the conflict.
   *
   * @param actor the holder
   * @param reason the reason
   * @return the conflict to throw
   */
  private StateConflictException refused(Actor actor, String reason) {
    events.rejected(actor, reason);
    return new StateConflictException(reason);
  }

  /**
   * Builds a unique message ID of at most 35 characters in the SEPA character set.
   *
   * @param year the fiscal year
   * @return for example {@code VERA-2026-ABCDEFGHJKLMNPQR}
   */
  private String messageId(FiscalYear year) {
    StringBuilder id = new StringBuilder("VERA-").append(year.label().replace("/", "")).append('-');
    for (int index = 0; index < RANDOM_LENGTH; index++) {
      id.append(ALPHABET[random.nextInt(ALPHABET.length)]);
    }
    return id.toString();
  }

  /**
   * Returns today in Europe/Berlin.
   *
   * @return the day
   */
  private LocalDate today() {
    return LocalDate.ofInstant(clock.instant(), BERLIN);
  }

  /**
   * Computes the SHA-256 of a file.
   *
   * @param content the bytes
   * @return 64 lower-case hexadecimal digits
   */
  private static String sha256(byte[] content) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException(missing);
    }
  }
}

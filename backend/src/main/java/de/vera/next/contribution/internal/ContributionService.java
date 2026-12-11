package de.vera.next.contribution.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.banking.Bank;
import de.vera.next.banking.BankDirectory;
import de.vera.next.banking.IbanRules;
import de.vera.next.contribution.internal.CollectionResult.ListEntry;
import de.vera.next.contribution.internal.CollectionResult.Reason;
import de.vera.next.contribution.internal.ContributionRuns.Run;
import de.vera.next.contribution.internal.Pain008Writer.Debit;
import de.vera.next.contribution.internal.Pain008Writer.Header;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.mandate.ContributionMandates;
import de.vera.next.mandate.RunningMandate;
import de.vera.next.shared.StateConflictException;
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
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.xml.stream.XMLStreamException;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;

/**
 * Preview and file of the contribution collection for holders of the role „Lastschrift“ (009 FR-012
 * to FR-021; plan T-C1 to T-C8).
 *
 * <p>Every call checks the role again, reads the settings and the running mandates of today
 * (Europe/Berlin) and computes the collection anew. The file needs a renewed login, is returned at
 * once and never stored; only its record without contents is kept.
 */
@ConditionalOnWebApplication
@Service
public class ContributionService {

  /** Time zone of the business days. */
  static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Longest name of a debtor. */
  static final int NAME_MAX = 70;

  /** Longest remittance text. */
  static final int REMITTANCE_MAX = 140;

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
  private final ContributionMandates mandates;
  private final BankDirectory banks;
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
   * @param mandates the running mandates
   * @param banks the bank directory for the BIC
   * @param reauthentication check of the renewed login
   * @param clock time source
   */
  ContributionService(
      ContributionStore store,
      CreditorReviews reviews,
      ContributionRuns runs,
      ContributionEvents events,
      ContributionMandates mandates,
      BankDirectory banks,
      RecentReauthentication reauthentication,
      Clock clock) {
    this.store = store;
    this.reviews = reviews;
    this.runs = runs;
    this.events = events;
    this.mandates = mandates;
    this.banks = banks;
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
   * @param versions the offered format versions, newest first
   * @param runs the files created before, newest first
   */
  public record YearOption(
      FiscalYear year, @Nullable PremiumRate rate, List<FormatVersion> versions, List<Run> runs) {}

  /**
   * A choice of the holder.
   *
   * @param year the fiscal year
   * @param version the format version
   * @param dueDate the due date
   */
  public record Choice(FiscalYear year, FormatVersion version, LocalDate dueDate) {}

  /**
   * A preview (009 FR-017, FR-018).
   *
   * @param choice the choice
   * @param creditor the creditor
   * @param collection the computed collection
   * @param previousRuns the files created before for the fiscal year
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
   * @param yearStart first day of the chosen fiscal year
   * @param versionCode the chosen format version
   * @param dueDate the due date
   * @return the preview
   * @throws StateConflictException with the reason if the choice is not possible
   */
  public Preview preview(LocalDate yearStart, String versionCode, LocalDate dueDate) {
    Actor actor = Actor.currentDirectDebit();
    Prepared prepared = prepare(actor, yearStart, versionCode, dueDate);
    CollectionResult collection = compute(prepared);
    events.record(
        SecurityEventType.CONTRIBUTION_PREVIEWED,
        actor,
        List.of(),
        Map.of(
            SecurityEvent.DETAIL_FROM, COMPACT.format(prepared.choice().year().start()),
            SecurityEvent.DETAIL_COUNT,
                Integer.toString(collection.debits().size() + collection.list().size())));
    return new Preview(
        prepared.choice(), prepared.creditor(), collection, runs.of(prepared.choice().year()));
  }

  /**
   * Creates the file (009 FR-018 to FR-022).
   *
   * @param yearStart first day of the chosen fiscal year
   * @param versionCode the chosen format version
   * @param dueDate the due date
   * @param repeatConfirmed whether the holder confirmed the warning about earlier files
   * @param request the request
   * @return the file
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException with the reason if the file is not possible
   */
  public File create(
      LocalDate yearStart,
      String versionCode,
      LocalDate dueDate,
      boolean repeatConfirmed,
      HttpServletRequest request) {
    Actor actor = Actor.currentDirectDebit();
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      events.rejected(actor, ContributionSettingsService.REAUTHENTICATION_REQUIRED);
      throw new ReauthenticationRequiredException();
    }
    Prepared prepared = prepare(actor, yearStart, versionCode, dueDate);
    Choice choice = prepared.choice();
    List<Run> previous = runs.of(choice.year());
    if (!previous.isEmpty() && !repeatConfirmed) {
      throw refused(actor, "REPEAT_NOT_CONFIRMED");
    }
    CollectionResult collection = compute(prepared);
    if (collection.debits().isEmpty()) {
      throw refused(actor, "NO_DEBITS");
    }
    Instant now = clock.instant();
    String messageId = messageId(choice.year());
    Creditor creditor = prepared.creditor();
    Header header =
        new Header(
            messageId,
            now.atZone(BERLIN).toOffsetDateTime(),
            creditor.name(),
            creditor.iban(),
            creditor.bic(),
            creditor.id(),
            choice.dueDate());
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      Pain008Writer.write(choice.version(), header, collection.debits(), out);
    } catch (XMLStreamException failure) {
      throw new IllegalStateException("file could not be written", failure);
    }
    byte[] content = out.toByteArray();
    String checksum = sha256(content);
    boolean repeat = !previous.isEmpty();
    Run run =
        new Run(
            UUID.randomUUID().toString(),
            choice.year().start(),
            choice.version(),
            choice.dueDate(),
            now,
            actor.name(),
            collection.debits().size(),
            collection.debitCents(),
            collection.list().size(),
            collection.rate().perMille(),
            checksum,
            repeat);
    runs.add(run, actor.id().value().toString());
    Map<String, String> details = new java.util.HashMap<>();
    details.put(SecurityEvent.DETAIL_VERSION, Integer.toString(choice.version().variant()));
    details.put(SecurityEvent.DETAIL_COUNT, Integer.toString(collection.debits().size()));
    details.put(SecurityEvent.DETAIL_FROM, COMPACT.format(choice.year().start()));
    details.put(SecurityEvent.DETAIL_TO, COMPACT.format(choice.dueDate()));
    details.put(SecurityEvent.DETAIL_CHECKSUM, checksum);
    if (repeat) {
      details.put(SecurityEvent.DETAIL_ACTION, "REPEAT_CONFIRMED");
    }
    events.record(SecurityEventType.CONTRIBUTION_FILE_CREATED, actor, List.of(run.id()), details);
    String fileName =
        "lastschrift-"
            + choice.year().label().replace('/', '-')
            + "-"
            + choice.version().code()
            + "-"
            + COMPACT.format(choice.dueDate())
            + ".xml";
    return new File(fileName, new String(content, java.nio.charset.StandardCharsets.UTF_8), run);
  }

  /**
   * The checked choice with what it needs.
   *
   * @param choice the choice
   * @param creditor the creditor
   * @param settings the settings
   * @param rate the premium rate
   * @param today the day of creation
   */
  private record Prepared(
      Choice choice,
      Creditor creditor,
      ContributionSettings settings,
      PremiumRate rate,
      LocalDate today) {}

  /**
   * Checks a choice against the settings of today.
   *
   * @param actor the holder
   * @param yearStart first day of the fiscal year
   * @param versionCode the format version
   * @param dueDate the due date
   * @return the prepared choice
   * @throws StateConflictException with the reason if not possible
   */
  private Prepared prepare(
      Actor actor, LocalDate yearStart, String versionCode, LocalDate dueDate) {
    LocalDate today = today();
    StoredSettings stored = store.stored();
    ContributionSettings settings = stored.settings();
    Creditor creditor = settings.creditor();
    if (creditor == null) {
      throw refused(actor, "NO_CREDITOR");
    }
    if (!reviews.checkedByOthers(stored, actor.id())) {
      throw refused(actor, "CREDITOR_NOT_CHECKED");
    }
    FiscalYear running = FiscalYear.containing(settings.fiscalYearStart(), today);
    FiscalYear year;
    if (running.start().equals(yearStart)) {
      year = running;
    } else if (running.previous().start().equals(yearStart)) {
      year = running.previous();
    } else {
      throw refused(actor, "FISCAL_YEAR_NOT_ALLOWED");
    }
    Optional<PremiumRate> rate = settings.rateFor(year);
    if (rate.isEmpty()) {
      throw refused(actor, "NO_PREMIUM_RATE");
    }
    Optional<FormatVersion> version =
        FormatVersion.byCode(versionCode)
            .filter(found ->
                FormatVersion.offered(settings.formatValidity(), year, today).contains(found));
    if (version.isEmpty()) {
      throw refused(actor, "FORMAT_VERSION_NOT_ALLOWED");
    }
    if (!CollectionDates.allowed(dueDate, today)) {
      throw refused(actor, "DUE_DATE_NOT_ALLOWED");
    }
    return new Prepared(
        new Choice(year, version.get(), dueDate), creditor, settings, rate.get(), today);
  }

  /**
   * Computes debits and list from the mandates running today.
   *
   * @param prepared the prepared choice
   * @return the collection
   */
  private CollectionResult compute(Prepared prepared) {
    FiscalYear year = prepared.choice().year();
    int milli = prepared.rate().milli();
    List<Debit> debits = new ArrayList<>();
    List<ListEntry> list = new ArrayList<>();
    int[] changedNames = {0};
    mandates.forEachRunning(
        prepared.today(),
        mandate -> {
          long cents = ContributionAmount.cents(mandate.totalInsuredSum(), milli);
          Reason reason = reason(mandate, cents);
          if (reason != null) {
            list.add(entry(mandate, cents, reason));
            return;
          }
          String holder =
              SepaText.of(java.util.Objects.requireNonNull(mandate.accountHolder()), NAME_MAX);
          if (!holder.equals(mandate.accountHolder())) {
            changedNames[0]++;
          }
          String iban = java.util.Objects.requireNonNull(mandate.iban());
          String number = Integer.toString(mandate.mandateNumber());
          debits.add(
              new Debit(
                  "B" + year.label().replace("/", "") + "-" + number,
                  cents,
                  number,
                  mandate.validFrom(),
                  holder,
                  iban,
                  banks.findForIban(iban).map(Bank::bic).orElse(null),
                  SepaText.of(
                      prepared.settings().remittanceFor(year, mandate.mandateNumber()),
                      REMITTANCE_MAX)));
        });
    return new CollectionResult(year, prepared.rate(), debits, list, changedNames[0]);
  }

  /**
   * Tells why a running mandate goes on the list instead of the file.
   *
   * @param mandate the mandate
   * @param cents its contribution
   * @return the reason, or {@code null} for the file
   */
  private static @Nullable Reason reason(RunningMandate mandate, long cents) {
    if (!mandate.directDebit()) {
      return Reason.NO_DIRECT_DEBIT;
    }
    String iban = mandate.iban();
    String holder = mandate.accountHolder();
    if (iban == null
        || holder == null
        || IbanRules.sepa().check(iban).isPresent()
        || SepaText.of(holder, NAME_MAX).isEmpty()) {
      return Reason.INVALID_BANK_ACCOUNT;
    }
    if (cents <= 0) {
      return Reason.ZERO_AMOUNT;
    }
    return null;
  }

  /**
   * Builds a list entry.
   *
   * @param mandate the mandate
   * @param cents its contribution
   * @param reason why on the list
   * @return the entry
   */
  private static ListEntry entry(RunningMandate mandate, long cents, Reason reason) {
    return new ListEntry(
        mandate.mandateNumber(),
        mandate.policyholder(),
        mandate.street(),
        mandate.houseNumber(),
        mandate.postalCode(),
        mandate.city(),
        mandate.totalInsuredSum(),
        cents,
        reason);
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

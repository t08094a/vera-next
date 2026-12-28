package de.vera.next.banking.internal.download;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.banking.internal.ActiveBankDirectory;
import de.vera.next.banking.internal.BankDirectoryParser;
import de.vera.next.banking.internal.BankDirectoryParser.ParsedDirectory;
import de.vera.next.banking.internal.BankDirectoryVersions;
import de.vera.next.banking.internal.BankingProperties;
import de.vera.next.banking.internal.DirectoryVersion;
import de.vera.next.banking.internal.DirectoryVersion.Origin;
import de.vera.next.banking.internal.InvalidDirectoryException;
import de.vera.next.banking.internal.download.BundesbankPage.FileLink;
import de.vera.next.banking.internal.notice.BankDirectoryNotices;
import de.vera.next.banking.internal.notice.DirectoryChanges;
import de.vera.next.shared.DownloadMonitor;
import de.vera.next.shared.DownloadMonitor.Outcome;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Downloads new versions of the bank sort code directory from the Bundesbank (007 FR-013 to FR-016,
 * research R12): every day at 05:30 Europe/Berlin and after the start when the version in use has
 * expired. Only versions newer than the newest known one are fetched; each is checked (record
 * rules, plausibility) and stored once. A stored version is used from its first day of validity.
 * Every refusal keeps the version in use and is recorded with its reason, never with content.
 * Conspicuous changes and refusals become a notice to the administrators (FR-017, R-20). Switched
 * off with {@code VERA_BANK_DIRECTORY_DOWNLOAD=false}.
 */
@Component
@ConditionalOnWebApplication
@ConditionalOnProperty(name = "vera.bank-directory.download", havingValue = "true")
public class BankDirectoryUpdate {

  /** The only origin VERA downloads from. */
  public static final URI BUNDESBANK = URI.create("https://www.bundesbank.de");

  /** Largest page. */
  static final int PAGE_LIMIT = 2 * 1024 * 1024;

  /** Largest file. */
  static final int FILE_LIMIT = 10 * 1024 * 1024;

  /** Time for the page. */
  static final Duration PAGE_TIMEOUT = Duration.ofSeconds(10);

  /** Time for the file. */
  static final Duration FILE_TIMEOUT = Duration.ofSeconds(60);

  private static final Logger LOG = LoggerFactory.getLogger(BankDirectoryUpdate.class);

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;

  private static final String SYSTEM = "SYSTEM";

  private final URI pageUrl;
  private final BoundedDownload download;
  private final BankDirectoryVersions versions;
  private final ActiveBankDirectory directory;
  private final SecurityEventLog events;
  private final BankDirectoryNotices notices;
  private final DownloadMonitor downloads;
  private final Clock clock;

  /**
   * Creates the download from the Bundesbank.
   *
   * @param properties the settings
   * @param versions the stored versions
   * @param directory the version in use
   * @param events the security events
   * @param notices the notices to the administrators
   * @param downloads receives the result of every run
   * @param clock the clock
   * @throws IllegalStateException if the page address is not on {@code https://www.bundesbank.de/}
   *     (stops the start)
   */
  @Autowired
  BankDirectoryUpdate(
      BankingProperties properties,
      BankDirectoryVersions versions,
      ActiveBankDirectory directory,
      SecurityEventLog events,
      BankDirectoryNotices notices,
      DownloadMonitor downloads,
      Clock clock) {
    this(BUNDESBANK, properties.pageUrl(), versions, directory, events, notices, downloads, clock);
  }

  /**
   * Creates the download for another origin, for tests against a local server.
   *
   * @param origin the only allowed origin
   * @param pageUrl the download page
   * @param versions the stored versions
   * @param directory the version in use
   * @param events the security events
   * @param notices the notices to the administrators
   * @param downloads receives the result of every run
   * @param clock the clock
   * @throws IllegalStateException if the page address is not on the origin
   */
  BankDirectoryUpdate(
      URI origin,
      URI pageUrl,
      BankDirectoryVersions versions,
      ActiveBankDirectory directory,
      SecurityEventLog events,
      BankDirectoryNotices notices,
      DownloadMonitor downloads,
      Clock clock) {
    if (!Origins.sameOrigin(pageUrl, origin)
        || pageUrl.getRawPath() == null
        || !pageUrl.getRawPath().startsWith("/")) {
      throw new IllegalStateException(
          "vera.bank-directory.page-url must start with " + origin + "/");
    }
    this.pageUrl = pageUrl;
    this.download = new BoundedDownload(origin);
    this.versions = versions;
    this.directory = directory;
    this.events = events;
    this.notices = notices;
    this.downloads = downloads;
    this.clock = clock;
  }

  /** After the start: fetches at once if the version in use has expired (FR-009). */
  @EventListener(ApplicationReadyEvent.class)
  void atStart() {
    LocalDate today = LocalDate.now(clock.withZone(BERLIN));
    if (directory.current().validUntil().isBefore(today)) {
      run();
    }
  }

  /**
   * Looks for new versions and stores them. Reports exactly one result to the monitoring (035
   * FR-002); a problem counts more than a version stored before it.
   *
   * @return the number of versions stored by this instance
   */
  @Scheduled(cron = "0 30 5 * * *", zone = "Europe/Berlin")
  public int run() {
    int stored = 0;
    Outcome problem = null;
    try {
      byte[] page = download.fetch(pageUrl, PAGE_LIMIT, PAGE_TIMEOUT);
      List<FileLink> links =
          BundesbankPage.links(
              new String(page, StandardCharsets.UTF_8), pageUrl, originOf(pageUrl));
      for (FileLink link : links) {
        switch (take(link)) {
          case ADOPTED -> stored++;
          case REJECTED -> problem = Outcome.REJECTED;
          default -> {
            // Nothing new behind this link.
          }
        }
      }
    } catch (DownloadRejectedException e) {
      reject(e.reason());
      problem = e.reason() == RejectionReason.UNREACHABLE ? Outcome.UNREACHABLE : Outcome.REJECTED;
    } catch (RuntimeException e) {
      LOG.warn("Bank directory download failed: {}", e.getClass().getSimpleName());
      problem = Outcome.FAILED;
    }
    Outcome success = stored > 0 ? Outcome.ADOPTED : Outcome.UNCHANGED;
    downloads.finished(DownloadMonitor.Source.BANK_DIRECTORY, problem == null ? success : problem);
    if (stored > 0) {
      versions.removeOld();
      directory.refresh();
    }
    return stored;
  }

  /**
   * Returns the origin of the page; links must have the same origin.
   *
   * @param page the page address
   * @return its origin
   */
  private static URI originOf(URI page) {
    return URI.create(page.getScheme() + "://" + page.getRawAuthority());
  }

  /**
   * Fetches, checks and stores one version if it is newer than the newest known one.
   *
   * @param link the link from the page
   * @return {@link Outcome#ADOPTED} if this instance stored it, {@link Outcome#REJECTED} if it is
   *     older than the version in use, otherwise {@link Outcome#UNCHANGED}
   */
  private Outcome take(FileLink link) {
    DirectoryVersion newest = directory.newestKnown();
    if (!link.validFrom().isAfter(newest.validFrom())) {
      if (link.validFrom().isBefore(newest.validFrom())
          && !link.validUntil().isBefore(LocalDate.now(clock.withZone(BERLIN)))) {
        reject(RejectionReason.OLDER_THAN_IN_USE);
        return Outcome.REJECTED;
      }
      return Outcome.UNCHANGED;
    }
    byte[] file = download.fetch(link.file(), FILE_LIMIT, FILE_TIMEOUT);
    ParsedDirectory parsed;
    try {
      parsed = BankDirectoryParser.parse(file);
    } catch (InvalidDirectoryException e) {
      throw new DownloadRejectedException(RejectionReason.INVALID_FILE, e);
    }
    DirectoryVersion candidate =
        new DirectoryVersion(
            link.validFrom(),
            link.validUntil(),
            parsed.checksum(),
            Origin.DOWNLOADED,
            parsed.banks());
    Optional<RejectionReason> implausible = Plausibility.check(candidate, newest);
    if (implausible.isPresent()) {
      throw new DownloadRejectedException(implausible.get());
    }
    if (!versions.insert(candidate, link.file().toString(), clock.instant())) {
      return Outcome.UNCHANGED;
    }
    events.record(
        event(
            SecurityEventType.BANK_DIRECTORY_UPDATED,
            Map.of(
                SecurityEvent.DETAIL_ACTOR, SYSTEM,
                SecurityEvent.DETAIL_COUNT, Integer.toString(candidate.banks().size()),
                SecurityEvent.DETAIL_FROM, DAY.format(candidate.validFrom()),
                SecurityEvent.DETAIL_TO, DAY.format(candidate.validUntil()),
                SecurityEvent.DETAIL_CHECKSUM, candidate.checksum())));
    LOG.info(
        "Bank directory version valid from {} until {} stored, {} banks",
        candidate.validFrom(),
        candidate.validUntil(),
        candidate.banks().size());
    notifyChanges(candidate, newest);
    return Outcome.ADOPTED;
  }

  /**
   * Adds a notice if the stored version changes known bank codes (FR-017, R-20); a failure there
   * never undoes the update.
   *
   * @param candidate the stored version
   * @param newest the newest version known before
   */
  private void notifyChanges(DirectoryVersion candidate, DirectoryVersion newest) {
    try {
      notices.changed(candidate, DirectoryChanges.between(newest.banks(), candidate.banks()));
    } catch (RuntimeException e) {
      LOG.error("Notice about the changed bank directory not stored");
    }
  }

  /**
   * Records a refusal.
   *
   * @param reason the reason
   */
  private void reject(RejectionReason reason) {
    LOG.warn("Bank directory download refused: {}", reason);
    try {
      events.record(
          event(
              SecurityEventType.BANK_DIRECTORY_REJECTED,
              Map.of(
                  SecurityEvent.DETAIL_ACTOR, SYSTEM, SecurityEvent.DETAIL_REASON, reason.name())));
    } catch (RuntimeException e) {
      LOG.error("Refusal of the bank directory download not recorded");
    }
    try {
      notices.rejected(reason.name());
    } catch (RuntimeException e) {
      LOG.error("Notice about the refused bank directory not stored");
    }
  }

  /**
   * Builds an event of the system.
   *
   * @param type the type
   * @param details the details
   * @return the event
   */
  private SecurityEvent event(SecurityEventType type, Map<String, String> details) {
    return new SecurityEvent(
        clock.instant(), type, null, null, null, List.of(), null, details, null);
  }
}

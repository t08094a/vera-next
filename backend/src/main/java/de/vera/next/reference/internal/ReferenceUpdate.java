package de.vera.next.reference.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.reference.internal.ReferenceStore.Outcome;
import de.vera.next.reference.internal.ReferenceStore.Rejection;
import de.vera.next.reference.internal.ReferenceStore.Source;
import de.vera.next.reference.internal.ReferenceStore.Status;
import de.vera.next.reference.internal.ReferenceStore.StoredIssue;
import de.vera.next.reference.internal.genesis.Culture;
import de.vera.next.reference.internal.genesis.GenesisClient;
import de.vera.next.reference.internal.genesis.GenesisYields;
import de.vera.next.reference.internal.genesis.GenesisYields.Yield;
import de.vera.next.reference.internal.lfl.LfLOverviewPage;
import de.vera.next.reference.internal.lfl.LfLOverviewPage.Issue;
import de.vera.next.reference.internal.lfl.PriceTelegram;
import de.vera.next.reference.internal.lfl.PriceTelegram.Prices;
import de.vera.next.shared.DownloadMonitor;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Fetches the reference values once a month (014 FR-013 to FR-021, research R6 to R9): on days 3 to
 * 10 at 06:15 Europe/Berlin, until the source has answered once in the month. Yields come from
 * Destatis GENESIS-Online, prices from the newest LfL-Preistelegramm. Every attempt is recorded in
 * the state of its source; a refusal keeps the values in use and becomes a security event with its
 * reason, never with content. Both sources are switched off by default.
 */
@Component
@ConditionalOnWebApplication
public class ReferenceUpdate {

  /** The only origin of the price telegram. */
  public static final URI LFL = URI.create("https://www.lfl.bayern.de");

  /** The only origin of the yields. */
  public static final URI GENESIS = URI.create("https://genesis.destatis.de");

  /** Largest overview page. */
  static final int PAGE_LIMIT = 1024 * 1024;

  /** Time for the overview page. */
  static final Duration PAGE_TIMEOUT = Duration.ofSeconds(10);

  /** Time for the PDF. */
  static final Duration FILE_TIMEOUT = Duration.ofSeconds(60);

  private static final Logger LOG = LoggerFactory.getLogger(ReferenceUpdate.class);

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private static final String SYSTEM = "SYSTEM";

  private final ReferenceProperties properties;
  private final BoundedHttp lfl;
  private final URI genesisOrigin;
  private final ReferenceStore store;
  private final SecurityEventLog events;
  private final DownloadMonitor downloads;
  private final Clock clock;

  /**
   * Creates the fetch.
   *
   * @param properties the settings
   * @param store the stored values
   * @param events the security events
   * @param downloads receives the result of every attempt
   * @param clock the clock
   * @throws IllegalStateException if an address is not on its source (stops the start)
   */
  @Autowired
  ReferenceUpdate(
      ReferenceProperties properties,
      ReferenceStore store,
      SecurityEventLog events,
      DownloadMonitor downloads,
      Clock clock) {
    this(LFL, GENESIS, properties, store, events, downloads, clock);
  }

  /**
   * Creates the fetch for other origins, for tests against a local server.
   *
   * @param lflOrigin the only origin for the price telegram
   * @param genesisOrigin the only origin for the yields
   * @param properties the settings
   * @param store the stored values
   * @param events the security events
   * @param downloads receives the result of every attempt
   * @param clock the clock
   * @throws IllegalStateException if an address is not on its origin
   */
  ReferenceUpdate(
      URI lflOrigin,
      URI genesisOrigin,
      ReferenceProperties properties,
      ReferenceStore store,
      SecurityEventLog events,
      DownloadMonitor downloads,
      Clock clock) {
    URI page = properties.pageUrl();
    if (!BoundedHttp.sameOrigin(page, lflOrigin)
        || page.getRawPath() == null
        || !page.getRawPath().startsWith("/")) {
      throw new IllegalStateException("vera.reference.page-url must start with " + lflOrigin + "/");
    }
    if (!BoundedHttp.sameOrigin(properties.genesisUrl(), genesisOrigin)) {
      throw new IllegalStateException("vera.reference.genesis-url must be " + genesisOrigin);
    }
    this.properties = properties;
    this.lfl = new BoundedHttp(lflOrigin);
    this.genesisOrigin = genesisOrigin;
    this.store = store;
    this.events = events;
    this.downloads = downloads;
    this.clock = clock;
  }

  /** Fetches both sources where due. */
  @Scheduled(cron = "0 15 6 3-10 * *", zone = "Europe/Berlin")
  public void run() {
    fetchYields();
    fetchPrices();
  }

  /**
   * Fetches the yields unless switched off or already answered this month.
   *
   * @return the result, or {@code null} if nothing was due
   */
  @Nullable Outcome fetchYields() {
    if (!properties.yieldsDownload()) {
      return null;
    }
    if (properties.genesisToken().isEmpty()) {
      return finish(Source.YIELDS, Outcome.NOT_CONFIGURED, null);
    }
    if (answeredThisMonth(store.status(Source.YIELDS))) {
      return null;
    }
    try {
      int year = YearMonth.now(clock.withZone(BERLIN)).getYear();
      byte[] body = new GenesisClient(genesisOrigin, properties.genesisToken()).fetch(year);
      Map<Culture, Yield> yields = GenesisYields.read(body, year);
      if (!store.replaceYields(yields, clock.instant())) {
        return finish(Source.YIELDS, Outcome.UNCHANGED, null);
      }
      adopted(Source.YIELDS, yields.size(), null);
      LOG.info("Reference yields adopted for {} crops", yields.size());
      return finish(Source.YIELDS, Outcome.ADOPTED, null);
    } catch (ReferenceRejectedException e) {
      return refused(Source.YIELDS, e);
    } catch (RuntimeException e) {
      LOG.warn("Reference yields not fetched: {}", e.getClass().getSimpleName());
      return brokenOff(Source.YIELDS);
    }
  }

  /**
   * Fetches the newest price telegram unless switched off or the issue of the previous month is
   * adopted already.
   *
   * @return the result, or {@code null} if nothing was due
   */
  @Nullable Outcome fetchPrices() {
    if (!properties.pricesDownload()) {
      return null;
    }
    YearMonth now = YearMonth.now(clock.withZone(BERLIN));
    StoredIssue newest = store.newestIssue();
    if (newest != null && !newest.month().isBefore(now.minusMonths(1))) {
      return null;
    }
    try {
      URI page = properties.pageUrl();
      byte[] html = lfl.get(page, PAGE_LIMIT, PAGE_TIMEOUT);
      Issue issue = LfLOverviewPage.newest(new String(html, StandardCharsets.UTF_8), page);
      if (issue.month().isAfter(now)) {
        throw new ReferenceRejectedException(RejectionReason.IMPLAUSIBLE, "Ausgabe in der Zukunft");
      }
      if (newest != null && issue.month().isBefore(newest.month())) {
        throw new ReferenceRejectedException(
            RejectionReason.OLDER_THAN_CURRENT, "Ausgabe " + issue.month());
      }
      if (newest != null && issue.month().equals(newest.month())) {
        return finish(Source.PRICES, Outcome.UNCHANGED, null);
      }
      byte[] pdf = lfl.get(issue.file(), PriceTelegram.MAX_BYTES, FILE_TIMEOUT);
      Prices prices = PriceTelegram.read(pdf, issue.month());
      String checksum = sha256(pdf);
      if (!store.insertIssue(prices, issue.file().toString(), checksum, clock.instant())) {
        return finish(Source.PRICES, Outcome.UNCHANGED, null);
      }
      adopted(Source.PRICES, prices.prices().size(), checksum);
      LOG.info("Price telegram {} adopted", prices.month());
      return finish(Source.PRICES, Outcome.ADOPTED, null);
    } catch (ReferenceRejectedException e) {
      return refused(Source.PRICES, e);
    } catch (RuntimeException e) {
      LOG.warn("Price telegram not fetched: {}", e.getClass().getSimpleName());
      return brokenOff(Source.PRICES);
    }
  }

  /**
   * Whether the source answered in the current month (adopted or nothing new).
   *
   * @param status the state, or {@code null}
   * @return true if nothing is due
   */
  private boolean answeredThisMonth(@Nullable Status status) {
    if (status == null
        || (status.lastOutcome() != Outcome.ADOPTED && status.lastOutcome() != Outcome.UNCHANGED)) {
      return false;
    }
    YearMonth now = YearMonth.now(clock.withZone(BERLIN));
    return YearMonth.from(status.lastAttemptAt().atZone(BERLIN)).equals(now);
  }

  /**
   * Handles a refusal or an unreachable source.
   *
   * @param source the source
   * @param e the refusal
   * @return the result
   */
  private Outcome refused(Source source, ReferenceRejectedException e) {
    RejectionReason reason = e.reason();
    if (reason == null) {
      LOG.warn("Reference values of {} not reachable", source);
      return finish(source, Outcome.UNREACHABLE, null);
    }
    LOG.warn("Reference values of {} refused: {}", source, reason);
    try {
      events.record(
          event(
              SecurityEventType.REFERENCE_VALUES_REJECTED,
              Map.of(
                  SecurityEvent.DETAIL_ACTOR, SYSTEM,
                  SecurityEvent.DETAIL_KIND, source.name(),
                  SecurityEvent.DETAIL_REASON, reason.name())));
    } catch (RuntimeException failure) {
      LOG.error("Refusal of reference values not recorded");
    }
    return finish(source, Outcome.REJECTED, new Rejection(clock.instant(), reason, e.detail()));
  }

  /**
   * Records an adoption as security event.
   *
   * @param source the source
   * @param count the number of values
   * @param checksum the SHA-256 of the PDF, or {@code null}
   */
  private void adopted(Source source, int count, @Nullable String checksum) {
    try {
      events.record(
          event(
              SecurityEventType.REFERENCE_VALUES_ADOPTED,
              checksum == null
                  ? Map.of(
                      SecurityEvent.DETAIL_ACTOR, SYSTEM,
                      SecurityEvent.DETAIL_KIND, source.name(),
                      SecurityEvent.DETAIL_COUNT, Integer.toString(count))
                  : Map.of(
                      SecurityEvent.DETAIL_ACTOR,
                      SYSTEM,
                      SecurityEvent.DETAIL_KIND,
                      source.name(),
                      SecurityEvent.DETAIL_COUNT,
                      Integer.toString(count),
                      SecurityEvent.DETAIL_CHECKSUM,
                      checksum)));
    } catch (RuntimeException e) {
      LOG.error("Adoption of reference values not recorded");
    }
  }

  /**
   * Records the attempt in the state of the source and reports it to the monitoring (035 FR-002).
   *
   * @param source the source
   * @param outcome the result
   * @param rejection the refusal, or {@code null}
   * @return the result
   */
  private Outcome finish(Source source, Outcome outcome, @Nullable Rejection rejection) {
    downloads.finished(monitored(source), monitored(outcome));
    return remember(source, outcome, rejection);
  }

  /**
   * Handles an attempt that broke off for another reason, for example the database. The state shows
   * it like an unreachable source, so the next run tries again; the monitoring tells them apart.
   *
   * @param source the source
   * @return the result
   */
  private Outcome brokenOff(Source source) {
    downloads.finished(monitored(source), DownloadMonitor.Outcome.FAILED);
    return remember(source, Outcome.UNREACHABLE, null);
  }

  /**
   * Stores the attempt in the state of the source.
   *
   * @param source the source
   * @param outcome the result
   * @param rejection the refusal, or {@code null}
   * @return the result
   */
  private Outcome remember(Source source, Outcome outcome, @Nullable Rejection rejection) {
    try {
      store.record(source, outcome, rejection, clock.instant());
    } catch (RuntimeException e) {
      LOG.error("State of the reference values not stored");
    }
    return outcome;
  }

  /**
   * The name of a source in the monitoring.
   *
   * @param source the source
   * @return its name there
   */
  private static DownloadMonitor.Source monitored(Source source) {
    return switch (source) {
      case YIELDS -> DownloadMonitor.Source.REFERENCE_YIELDS;
      case PRICES -> DownloadMonitor.Source.REFERENCE_PRICES;
    };
  }

  /**
   * The name of a result in the monitoring.
   *
   * @param outcome the result
   * @return its name there
   */
  private static DownloadMonitor.Outcome monitored(Outcome outcome) {
    return switch (outcome) {
      case ADOPTED -> DownloadMonitor.Outcome.ADOPTED;
      case UNCHANGED -> DownloadMonitor.Outcome.UNCHANGED;
      case REJECTED -> DownloadMonitor.Outcome.REJECTED;
      case UNREACHABLE -> DownloadMonitor.Outcome.UNREACHABLE;
      case NOT_CONFIGURED -> DownloadMonitor.Outcome.NOT_CONFIGURED;
    };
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

  /**
   * The SHA-256 of a file.
   *
   * @param bytes the file
   * @return hexadecimal, lower case
   */
  private static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}

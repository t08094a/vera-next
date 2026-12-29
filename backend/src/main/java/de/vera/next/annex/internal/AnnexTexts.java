package de.vera.next.annex.internal;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.internal.AnnexBody.Sheet;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reads and publishes the texts of the annexes (041 US1, FR-010 to FR-013, FR-031).
 *
 * <p>Security assumptions: the filter chain lets only administrators with both factors call these
 * operations; publishing checks the role once more and requires a renewed login. The content was
 * checked by {@link AnnexBodyValidation}. It never goes into events or logs (plan T-A11).
 */
@Service
public class AnnexTexts {

  /** Conflict code if somebody else published meanwhile. */
  static final String STALE_VERSION = "STALE_VERSION";

  private final AnnexTextStore store;
  private final ProductSheets sheets;
  private final RecentReauthentication reauthentication;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param store the texts
   * @param sheets the layout of the product information, to count its pages
   * @param reauthentication check of the renewed login
   * @param limiter the daily limit
   * @param events the security events
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   */
  AnnexTexts(
      AnnexTextStore store,
      ProductSheets sheets,
      RecentReauthentication reauthentication,
      UsageLimiter limiter,
      SecurityEventLog events,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.store = store;
    this.sheets = sheets;
    this.reauthentication = reauthentication;
    this.limiter = limiter;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * The state of an annex.
   *
   * @param kind the annex
   * @param current the version in force, or {@code null} without text
   * @param versions all versions without texts, newest first
   */
  public record State(
      AnnexKind kind, @Nullable AnnexText current, List<AnnexText.Version> versions) {

    /**
     * Copies the list.
     *
     * @param kind the annex
     * @param current the version in force, or {@code null} without text
     * @param versions all versions without texts, newest first
     */
    public State {
      versions = List.copyOf(versions);
    }
  }

  /**
   * Reads the state of an annex.
   *
   * @param kind the annex
   * @return the state
   */
  public State state(AnnexKind kind) {
    return new State(kind, store.latest(kind).orElse(null), store.versions(kind));
  }

  /**
   * Reads a version.
   *
   * @param kind the annex
   * @param number the number
   * @return the version, or empty
   */
  public Optional<AnnexText> version(AnnexKind kind, int number) {
    return store.find(kind, number);
  }

  /**
   * Publishes a new version, in force at once; version and security event in one transaction.
   * Without a difference nothing is written.
   *
   * @param kind the annex
   * @param body the checked text or sheet
   * @param version the number of the version read before, 0 without
   * @param request the request, for the renewed login and the source address
   * @return the state afterwards
   * @throws ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@value #STALE_VERSION} if there is a newer version
   * @throws ValidationFailedException if a sheet has too many pages (043 FR-012)
   */
  public State publish(AnnexKind kind, AnnexBody body, long version, HttpServletRequest request) {
    UserId admin = Administrator.require();
    requireReauthentication(admin, request);
    Optional<AnnexText> current = store.latest(kind);
    int newest = current.map(AnnexText::number).orElse(0);
    if (newest != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    if (current.isPresent() && current.get().body().equals(body)) {
      return state(kind);
    }
    if (body instanceof Sheet sheet && sheets.tooManyPages(sheet.sheet())) {
      throw new ValidationFailedException(
          List.of(new FieldError(AnnexBodyValidation.SHEET, "TOO_MANY_PAGES")));
    }
    AnnexText next =
        new AnnexText(kind, newest + 1, body, clock.instant().truncatedTo(ChronoUnit.MILLIS));
    try {
      TransactionRetries.run(() ->
          transactions.executeWithoutResult(status -> {
            limiter.consume(admin, UsageKind.ANNEX_TEXT_PUBLISH);
            store.insert(next);
            events.recordInTransaction(
                event(
                    SecurityEventType.ANNEX_TEXT_PUBLISHED,
                    admin,
                    List.of(next.id()),
                    Map.of(SecurityEvent.DETAIL_KIND, kind.name()),
                    request));
          }));
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(STALE_VERSION);
    }
    return state(kind);
  }

  /**
   * Requires a renewed login and records a missing one.
   *
   * @param admin the administrator
   * @param request the request
   */
  private void requireReauthentication(UserId admin, HttpServletRequest request) {
    if (!reauthentication.bothFactorsWithin5Minutes(request)) {
      events.record(
          event(
              SecurityEventType.ACCESS_DENIED,
              admin,
              List.of(),
              Map.of(SecurityEvent.DETAIL_REASON, "REAUTHENTICATION_REQUIRED"),
              request));
      throw new ReauthenticationRequiredException();
    }
  }

  /**
   * Creates a security event.
   *
   * @param type the type
   * @param admin the administrator
   * @param subjects the affected version
   * @param details constants only, never a text
   * @param request the request
   * @return the event
   */
  private SecurityEvent event(
      SecurityEventType type,
      UserId admin,
      List<String> subjects,
      Map<String, String> details,
      HttpServletRequest request) {
    return new SecurityEvent(
        clock.instant(),
        type,
        admin,
        request.getRemoteAddr(),
        CorrelationIds.current(),
        subjects,
        null,
        details,
        null);
  }
}

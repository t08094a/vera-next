package de.vera.next.reference.internal.web;

import de.vera.next.reference.internal.ReferenceProperties;
import de.vera.next.reference.internal.ReferenceStore;
import de.vera.next.reference.internal.ReferenceStore.Outcome;
import de.vera.next.reference.internal.ReferenceStore.Rejection;
import de.vera.next.reference.internal.ReferenceStore.Source;
import de.vera.next.reference.internal.ReferenceStore.Status;
import de.vera.next.reference.internal.ReferenceStore.StoredIssue;
import de.vera.next.shared.Authorities;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * State, current values and price history of the reference values for the page „Prüfgrenzen“ (014
 * FR-016, FR-019, FR-021). The filter chain allows {@code /api/admin/**} only to administrators
 * with both factors; the role is checked once more here.
 */
@RestController
@ConditionalOnWebApplication
class AdminReferenceController {

  /** Most issues in the history (three years). */
  static final int HISTORY = 36;

  /** Months after which the newest price issue counts as old (FR-021). */
  static final int STALE_MONTHS = 2;

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final ReferenceStore store;
  private final ReferenceProperties properties;
  private final Clock clock;

  /**
   * Creates the controller.
   *
   * @param store the stored values
   * @param properties the settings
   * @param clock the clock
   */
  AdminReferenceController(ReferenceStore store, ReferenceProperties properties, Clock clock) {
    this.store = store;
    this.properties = properties;
    this.clock = clock;
  }

  /**
   * Returns the state of both sources, the current values and the price history.
   *
   * @return the view of the contract
   */
  @GetMapping(path = "/api/admin/reference-values", produces = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> state() {
    requireAdministrator();
    List<StoredIssue> history = store.issues(HISTORY);
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("current", ReferenceViews.current(store));
    view.put(
        "status",
        List.of(
            status(Source.YIELDS, properties.yieldsConfigured(), false),
            status(
                Source.PRICES,
                properties.pricesDownload(),
                stale(history.isEmpty() ? null : history.getFirst()))));
    view.put("priceHistory", ReferenceViews.issues(history));
    return view;
  }

  /**
   * Whether the newest price issue is more than two months older than the current month.
   *
   * @param newest the newest issue, or {@code null}
   * @return true if old or missing while switched on
   */
  private boolean stale(@Nullable StoredIssue newest) {
    if (newest == null) {
      return properties.pricesDownload();
    }
    YearMonth now = YearMonth.now(clock.withZone(BERLIN));
    return newest.month().isBefore(now.minusMonths(STALE_MONTHS));
  }

  /**
   * The state of a source. A source switched off (or without token) is {@code NOT_CONFIGURED}, with
   * the times of earlier attempts; before the first attempt the result is {@code null}.
   *
   * @param source the source
   * @param configured whether it is switched on and configured
   * @param stale whether the values are old (always false for yields)
   * @return the view
   */
  private Map<String, @Nullable Object> status(Source source, boolean configured, boolean stale) {
    Status status = store.status(source);
    Map<String, @Nullable Object> view = new LinkedHashMap<>();
    view.put("source", source.name());
    view.put("lastAttemptAt", status == null ? null : status.lastAttemptAt().toString());
    Outcome outcome = configured ? (status == null ? null : status.lastOutcome()) : null;
    view.put(
        "lastOutcome", configured ? (outcome == null ? null : outcome.name()) : "NOT_CONFIGURED");
    view.put("lastAdoptedAt", status == null ? null : text(status.lastAdoptedAt()));
    Rejection rejection = status == null ? null : status.lastRejection();
    if (rejection == null) {
      view.put("lastRejection", null);
    } else {
      Map<String, @Nullable Object> refused = new LinkedHashMap<>();
      refused.put("at", rejection.at().toString());
      refused.put("reason", rejection.reason().name());
      refused.put("detail", rejection.detail());
      view.put("lastRejection", refused);
    }
    view.put("stale", stale);
    return view;
  }

  /**
   * An instant as text.
   *
   * @param instant the instant or {@code null}
   * @return the text or {@code null}
   */
  private static @Nullable String text(@Nullable Instant instant) {
    return instant == null ? null : instant.toString();
  }

  /**
   * Checks the role of the current request.
   *
   * @throws AccessDeniedException without the role
   */
  private static void requireAdministrator() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || authentication.getAuthorities().stream()
            .noneMatch(granted -> Authorities.ADMINISTRATOR_ROLE.equals(granted.getAuthority()))) {
      throw new AccessDeniedException("no administrator");
    }
  }
}

package de.vera.next.mandate.internal.review;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.ReviewCandidate;
import de.vera.next.mandate.internal.ReviewCandidates;
import de.vera.next.mandate.internal.TrustedPersons;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.organisation.SumReviewRules;
import de.vera.next.reference.GrainPrices;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Reminder to review the insured sums (040): the due mandates of the logged in trusted person, the
 * state of one mandate and the review without a change.
 */
@Service
@ConditionalOnWebApplication
public class SumReviews {

  /** Highest page number that is accepted; a technical limit. */
  private static final int MAX_PAGE = 100_000;

  /** Longest note in characters (040 FR-007). */
  private static final int MAX_NOTE = 500;

  /** Detail of the read event: the list of the due mandates. */
  private static final String SCOPE = "REVIEW_DUE";

  /** Time zone of calendar days. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final ReviewCandidates mandates;
  private final SumReviewRules rules;
  private final GrainPrices prices;
  private final TrustedPersons trustedPersons;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mandates reads and stores the mandates
   * @param rules period and threshold
   * @param prices the adopted prices for grain
   * @param trustedPersons the logged in trusted person
   * @param limiter usage limits
   * @param events log of security events
   * @param clock time source
   */
  SumReviews(
      ReviewCandidates mandates,
      SumReviewRules rules,
      GrainPrices prices,
      TrustedPersons trustedPersons,
      UsageLimiter limiter,
      SecurityEventLog events,
      Clock clock) {
    this.mandates = mandates;
    this.rules = rules;
    this.prices = prices;
    this.trustedPersons = trustedPersons;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Lists the own due mandates (FR-004). The read is recorded before anything is returned (FR-012).
   *
   * @param page the page, starting at 0
   * @return the page
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ValidationFailedException field {@code page} with {@code OUT_OF_RANGE}
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 lists in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public DueReviewPage list(int page) {
    UserId owner = trustedPersons.current();
    limiter.consume(owner, UsageKind.MANDATE_LIST);
    if (page < 0 || page > MAX_PAGE) {
      throw new ValidationFailedException(List.of(new FieldError("page", "OUT_OF_RANGE")));
    }
    Instant now = clock.instant();
    DueCheck check = check(now);
    ReviewCandidates.Selection<DueReview> due =
        mandates.select(
            owner,
            now,
            mandate -> check.reasons(mandate).map(reasons -> DueReview.of(mandate, reasons)));
    DueReviewPage result = DueReviewPage.of(due.selected(), page, due.unreadable());
    record(owner, result, now);
    return result;
  }

  /**
   * Counts the own due mandates (FR-005). Names no mandate and is not recorded as a read (FR-012),
   * but counts towards the limit of the list.
   *
   * @return the number
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 lists in 10 minutes
   */
  public int count() {
    UserId owner = trustedPersons.current();
    limiter.consume(owner, UsageKind.MANDATE_LIST);
    Instant now = clock.instant();
    return mandates.select(owner, now, check(now)::reasons).selected().size();
  }

  /**
   * The state of one own mandate for the hint on its page (FR-006, FR-009).
   *
   * @param id the public ID
   * @return the state
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   */
  public SumReview of(String id) {
    ReviewCandidate mandate = mandates.open(id);
    DueCheck check = check(clock.instant());
    return SumReview.of(mandate, check.reasons(mandate), check.rule());
  }

  /**
   * Stores that the insured sums were reviewed without a change (FR-007, FR-008).
   *
   * @param id the public ID
   * @param version the version the review is based on
   * @param note what was discussed
   * @return the mandate after the review
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION}, {@code REVIEW_NOT_DUE}
   *     or {@code VERSION_OPEN}
   * @throws ValidationFailedException field {@code note} with {@code REQUIRED}, {@code LENGTH} or
   *     {@code INVALID_CHARACTERS}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView confirm(String id, long version, @Nullable String note) {
    return mandates.confirm(id, version, mandate -> checkedNote(mandate, note));
  }

  /**
   * Checks whether a review without a change is possible, then the note.
   *
   * @param mandate the stored mandate
   * @param note the entered note
   * @return the trimmed note
   */
  private String checkedNote(ReviewCandidate mandate, @Nullable String note) {
    if (check(clock.instant()).reasons(mandate).isEmpty()) {
      throw new StateConflictException("REVIEW_NOT_DUE");
    }
    if (mandate.openVersion() != null) {
      throw new StateConflictException("VERSION_OPEN");
    }
    List<FieldError> errors = new ArrayList<>();
    String text = MandateInputValidator.requiredMultilineText("note", note, MAX_NOTE, errors);
    if (text == null || !errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return text;
  }

  /**
   * The check with rule and prices of today.
   *
   * @param now the current time
   * @return the check
   */
  private DueCheck check(Instant now) {
    LocalDate today = LocalDate.ofInstant(now, BERLIN);
    return new DueCheck(rules.on(today), prices.issues(), today);
  }

  /**
   * Records the read of the list with the IDs of the page (research R8).
   *
   * @param owner the trusted person
   * @param page the page
   * @param now time of the read
   */
  private void record(UserId owner, DueReviewPage page, Instant now) {
    events.record(
        new SecurityEvent(
            now,
            SecurityEventType.MANDATE_LIST_READ,
            owner,
            sourceAddress(),
            CorrelationIds.current(),
            page.items().stream().map(DueReview::mandateId).toList(),
            null,
            Map.of(SecurityEvent.DETAIL_SCOPE, SCOPE),
            null));
  }

  /**
   * The source address of the current request.
   *
   * @return the address, or null outside of a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }
}

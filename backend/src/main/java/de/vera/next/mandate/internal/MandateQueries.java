package de.vera.next.mandate.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.OfficeQuery;
import de.vera.next.mandate.QueryAnswered;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The queries of the office for the responsible trusted person (046 US4, FR-021, FR-022): which own
 * mandates have an open one, all of a mandate, and the answer.
 */
@Service
@ConditionalOnWebApplication
public class MandateQueries {

  private static final Logger LOG = LoggerFactory.getLogger(MandateQueries.class);

  /** Most mandates of the hint above the list; a technical limit. */
  private static final int MAX_OPEN = 100;

  private final MandateService service;
  private final MandateRepository mandates;
  private final MandateQueryStore queries;
  private final ContentProtection protection;
  private final TrustedPersons trustedPersons;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final ApplicationEventPublisher publisher;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param service reads own mandates with their security events
   * @param mandates the mandates
   * @param queries the queries
   * @param protection decryption of the content
   * @param trustedPersons the logged in trusted person
   * @param limiter usage limits
   * @param events log of security events
   * @param publisher tells the office of the answer in its transaction
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  MandateQueries(
      MandateService service,
      MandateRepository mandates,
      MandateQueryStore queries,
      ContentProtection protection,
      TrustedPersons trustedPersons,
      UsageLimiter limiter,
      SecurityEventLog events,
      ApplicationEventPublisher publisher,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.service = service;
    this.mandates = mandates;
    this.queries = queries;
    this.protection = protection;
    this.trustedPersons = trustedPersons;
    this.limiter = limiter;
    this.events = events;
    this.publisher = publisher;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * An own mandate with an open query. {@link #toString()} names no contents.
   *
   * @param mandateId the public ID
   * @param mandateNumber the number
   * @param policyholderName the name of today
   * @param askedAt time of its oldest open query
   */
  public record OpenQuery(
      String mandateId, int mandateNumber, String policyholderName, Instant askedAt) {

    @Override
    public String toString() {
      return "OpenQuery[mandateId=" + mandateId + "]";
    }
  }

  /**
   * Lists the own mandates with an open query, the oldest first and at most 100 (FR-021). The read
   * is recorded before anything is returned; without open queries nothing was read.
   *
   * @return the mandates
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 lists in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public List<OpenQuery> open() {
    UserId owner = trustedPersons.current();
    limiter.consume(owner, UsageKind.MANDATE_LIST);
    List<OpenQuery> found = findOpen(owner);
    if (!found.isEmpty()) {
      events.record(
          event(
              owner,
              SecurityEventType.OFFICE_QUERIES_READ,
              found.stream().map(OpenQuery::mandateId).toList()));
    }
    return found;
  }

  /**
   * All queries of an own mandate (FR-021), recorded and counted as a read of the mandate.
   *
   * @param mandateId the public ID
   * @return the queries, newest first
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   */
  public List<OfficeQuery> of(String mandateId) {
    return queries.ofMandate(service.readOwn(mandateId).document());
  }

  /**
   * Answers an open query once (FR-022); the notice becomes new in the same transaction, which also
   * reads what is returned: once the answer is stored, nothing refuses the request any more.
   *
   * @param mandateId the public ID
   * @param queryId the query
   * @param text the entered answer
   * @return all queries of the mandate, newest first
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ValidationFailedException field {@code text}
   * @throws ResourceNotAccessibleException without own mandate or query
   * @throws StateConflictException {@code QUERY_NOT_OPEN} if it is answered or closed
   * @throws de.vera.next.shared.UsageLimitExceededException after 100 answers of the day
   */
  public List<OfficeQuery> answer(String mandateId, String queryId, @Nullable String text) {
    UserId owner = trustedPersons.current();
    limiter.consume(owner, UsageKind.QUERY_ANSWER);
    String checked = QueryTexts.checked(text);
    service.findOwnDocument(mandateId);
    MandateQueryStore.Answer answer = new MandateQueryStore.Answer(checked, owner, clock.instant());
    return Objects.requireNonNull(
        TransactionRetries.run(
            () -> transactions.execute(tx -> store(mandateId, queryId, answer))));
  }

  /**
   * Stores an answer with its event; runs in the transaction, which also reads the data key, so an
   * answer is never encrypted with a replaced key.
   *
   * @param mandateId the mandate
   * @param queryId the query
   * @param answer the answer
   * @return all queries of the mandate, newest first
   */
  private List<OfficeQuery> store(
      String mandateId, String queryId, MandateQueryStore.Answer answer) {
    MandateDocument mandate =
        mandates.findOwn(answer.by(), mandateId).orElseThrow(ResourceNotAccessibleException::new);
    String noticeId =
        queries.answer(mandate, queryId, answer).orElseThrow(() -> notOpen(mandateId, queryId));
    publisher.publishEvent(new QueryAnswered(mandateId, noticeId, answer.at()));
    events.recordInTransaction(
        event(answer.by(), SecurityEventType.OFFICE_QUERY_ANSWERED, List.of(queryId, mandateId)));
    return queries.ofMandate(mandate);
  }

  /**
   * Why a query cannot be answered.
   *
   * @param mandateId the own mandate
   * @param queryId the query
   * @return the refusal: unknown, or no longer open
   */
  private RuntimeException notOpen(String mandateId, String queryId) {
    return queries.exists(mandateId, queryId)
        ? new StateConflictException("QUERY_NOT_OPEN")
        : new ResourceNotAccessibleException();
  }

  /**
   * The own mandates with an open query.
   *
   * @param owner the trusted person
   * @return at most 100 readable ones, the oldest query first
   */
  private List<OpenQuery> findOpen(UserId owner) {
    Map<String, Instant> askedAt = queries.mandatesWithOpen();
    Map<String, MandateDocument> own =
        mandates.available(askedAt.keySet()).stream()
            .filter(mandate -> mandate.ownerId().equals(owner))
            .collect(Collectors.toMap(MandateDocument::id, Function.identity()));
    return askedAt.entrySet().stream()
        .flatMap(entry ->
            Optional.ofNullable(own.get(entry.getKey()))
                .flatMap(mandate -> open(mandate, entry.getValue()))
                .stream())
        .limit(MAX_OPEN)
        .toList();
  }

  /**
   * An entry of the hint. A mandate that cannot be decrypted must not hide the others; its failure
   * could quote content, so only its type is logged.
   *
   * @param mandate the own mandate
   * @param askedAt time of its oldest open query
   * @return the entry, empty if unreadable
   */
  private Optional<OpenQuery> open(MandateDocument mandate, Instant askedAt) {
    try {
      return Optional.of(
          new OpenQuery(
              mandate.id(),
              mandate.mandateNumber(),
              protection.decrypt(mandate).content().policyholder().displayName(),
              askedAt));
    } catch (RuntimeException unreadable) {
      LOG.warn(
          "open_query_unreadable mandate={} cause={}",
          mandate.id(),
          unreadable.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  /**
   * Builds an event; it names IDs only, never a text (FR-018).
   *
   * @param owner the trusted person
   * @param type the type
   * @param subjects the IDs
   * @return the event
   */
  private SecurityEvent event(UserId owner, SecurityEventType type, List<String> subjects) {
    return new SecurityEvent(
        clock.instant(), type, owner, sourceAddress(), CorrelationIds.current(), subjects, null);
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

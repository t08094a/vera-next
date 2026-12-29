package de.vera.next.mandate.internal;

import de.vera.next.mandate.OfficeQueries;
import de.vera.next.mandate.OfficeQuery;
import de.vera.next.shared.StateConflictException;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Implementation of {@link OfficeQueries} (046 research R10). */
@Service
@ConditionalOnWebApplication
class OfficeQueriesService implements OfficeQueries {

  /** Most queries of one notice, a technical limit (046 FR-020). */
  private static final int MAX_PER_NOTICE = 20;

  private final MandateRepository mandates;
  private final MandateQueryStore queries;

  /**
   * Creates the service.
   *
   * @param mandates the mandates
   * @param queries the queries
   */
  OfficeQueriesService(MandateRepository mandates, MandateQueryStore queries) {
    this.mandates = mandates;
    this.queries = queries;
  }

  @Override
  public String checked(@Nullable String text) {
    return QueryTexts.checked(text);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void ask(Question question) {
    if (queries.hasOpen(question.noticeId())) {
      throw new StateConflictException("QUERY_OPEN");
    }
    if (queries.count(question.noticeId()) >= MAX_PER_NOTICE) {
      throw new StateConflictException("TOO_MANY_QUERIES");
    }
    // The mark on the mandate makes this transaction collide with a concurrent deletion, reduction
    // or key change, so no text stays behind without mandate or with an old key.
    MandateDocument mandate =
        mandates
            .markQueried(question.mandateId(), question.askedAt())
            .orElseThrow(() -> new StateConflictException("MANDATE_NOT_AVAILABLE"));
    queries.insert(mandate, question);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void close(String noticeId, Instant expiresAt) {
    queries.close(noticeId, expiresAt);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void keep(String noticeId) {
    queries.keep(noticeId);
  }

  @Override
  public List<OfficeQuery> of(String mandateId, String noticeId) {
    return mandates.available(List.of(mandateId)).stream()
        .flatMap(mandate -> queries.ofNotice(mandate, noticeId).stream())
        .toList();
  }
}

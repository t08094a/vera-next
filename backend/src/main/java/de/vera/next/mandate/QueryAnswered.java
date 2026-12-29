package de.vera.next.mandate;

import java.time.Instant;

/**
 * The trusted person answered a query of the office (046 FR-022). Published synchronously in the
 * transaction that stores the answer.
 *
 * @param mandateId the mandate
 * @param noticeId the notice the query belongs to
 * @param answeredAt when it was answered
 */
public record QueryAnswered(String mandateId, String noticeId, Instant answeredAt) {}

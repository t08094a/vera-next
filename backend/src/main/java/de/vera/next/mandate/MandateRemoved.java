package de.vera.next.mandate;

import java.time.Instant;

/**
 * A mandate was deleted after an objection or as an erroneous creation (046 FR-007). Published
 * synchronously in the transaction that deletes it. The retention run (004) publishes nothing.
 *
 * @param mandateId the mandate
 * @param mandateNumber its number, which is never handed out again
 * @param removedAt when it was deleted
 */
public record MandateRemoved(String mandateId, int mandateNumber, Instant removedAt) {}

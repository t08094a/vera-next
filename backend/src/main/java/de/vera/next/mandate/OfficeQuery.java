package de.vera.next.mandate;

import de.vera.next.shared.UserId;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A query of the office to a mandate with its answer (046 FR-020 to FR-023). {@link #toString()}
 * names no contents.
 *
 * @param id random ID
 * @param question the text of the query
 * @param askedBy the Geschäftsführer who asked
 * @param askedAt when
 * @param status open, answered or closed
 * @param answer the answer, only if answered
 * @param answeredAt when it was answered
 */
public record OfficeQuery(
    String id,
    String question,
    UserId askedBy,
    Instant askedAt,
    Status status,
    @Nullable String answer,
    @Nullable Instant answeredAt) {

  /** State of a query (contracts/openapi.yaml: QueryStatus). */
  public enum Status {
    /** Waits for the answer. */
    OPEN,
    /** Answered. */
    ANSWERED,
    /** Closed without an answer, because the notice was completed. */
    CLOSED
  }

  @Override
  public String toString() {
    return "OfficeQuery[id=" + id + ", status=" + status + "]";
  }
}

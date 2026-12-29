package de.vera.next.mandate;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Queries of the office to a mandate, only for the module {@code office} (046 FR-020 to FR-024;
 * research R10). The texts are data of the mandate: encrypted with its key and removed with it. The
 * trusted person answers at the mandate; {@link QueryAnswered} tells the office.
 *
 * <p>The caller checks the role. Changes belong into the transaction that changes the notice.
 */
public interface OfficeQueries {

  /**
   * Checks the text of a query.
   *
   * @param text the entered text
   * @return the trimmed text
   * @throws de.vera.next.shared.ValidationFailedException field {@code text} with {@code REQUIRED},
   *     {@code LENGTH} or {@code INVALID_CHARACTERS}
   */
  String checked(@Nullable String text);

  /**
   * Stores a query; runs in the transaction of the caller.
   *
   * @param question the query
   * @throws de.vera.next.shared.StateConflictException {@code MANDATE_NOT_AVAILABLE}, {@code
   *     QUERY_OPEN} or {@code TOO_MANY_QUERIES}
   */
  void ask(Question question);

  /**
   * Closes the open query of a notice without an answer and lets all of its queries expire with it;
   * runs in the transaction of the caller.
   *
   * @param noticeId the notice
   * @param expiresAt when they are removed
   */
  void close(String noticeId, Instant expiresAt);

  /**
   * Keeps the queries of a notice that is open again; closed ones stay closed. Runs in the
   * transaction of the caller.
   *
   * @param noticeId the notice
   */
  void keep(String noticeId);

  /**
   * The queries of a notice.
   *
   * @param mandateId its mandate
   * @param noticeId the notice
   * @return the queries, newest first; empty if the mandate is unavailable
   */
  List<OfficeQuery> of(String mandateId, String noticeId);

  /**
   * A new query. {@link #toString()} names no contents.
   *
   * @param mandateId the mandate
   * @param noticeId the notice
   * @param text the checked text
   * @param askedBy who asks
   * @param askedAt when
   */
  record Question(String mandateId, String noticeId, String text, UserId askedBy, Instant askedAt) {

    @Override
    public String toString() {
      return "Question[noticeId=" + noticeId + "]";
    }
  }
}

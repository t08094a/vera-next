package de.vera.next.mandate.internal.review;

import java.util.Comparator;
import java.util.List;

/**
 * One page of the due mandates (040 FR-004; contracts/openapi.yaml: DueReviewPage).
 *
 * @param items the entries of the page, those not reviewed the longest first
 * @param page the returned page, starting at 0; the last one if the requested page lies behind the
 *     end
 * @param size the page size
 * @param totalItems the number of due mandates
 * @param unreadableItems the number of mandates that cannot be read
 */
public record DueReviewPage(
    List<DueReview> items, int page, int size, int totalItems, int unreadableItems) {

  /** Entries per page. */
  static final int PAGE_SIZE = 50;

  /**
   * Sorts the due mandates and cuts out a page.
   *
   * @param due the due mandates
   * @param requested the requested page
   * @param unreadable the number of mandates that cannot be read
   * @return the page
   */
  static DueReviewPage of(List<DueReview> due, int requested, int unreadable) {
    int last = due.isEmpty() ? 0 : (due.size() - 1) / PAGE_SIZE;
    int page = Math.min(requested, last);
    List<DueReview> items =
        due.stream()
            .sorted(
                Comparator.comparing(DueReview::lastReviewedOn)
                    .thenComparingInt(DueReview::mandateNumber))
            .skip((long) page * PAGE_SIZE)
            .limit(PAGE_SIZE)
            .toList();
    return new DueReviewPage(items, page, PAGE_SIZE, due.size(), unreadable);
  }
}

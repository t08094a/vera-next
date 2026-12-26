package de.vera.next.mandate.internal.list.web;

import de.vera.next.mandate.internal.list.ListPage;
import java.util.List;

/**
 * A page of the mandate list (contracts/openapi.yaml: MandatePage).
 *
 * @param items the lines of the page
 * @param page the returned page, starting at 0
 * @param size the page size
 * @param totalItems the number of matching mandates
 * @param totalInStatus the number of all own mandates of the status, also unreadable ones
 * @param unreadableItems the number of mandates of the status that cannot be read
 */
record MandatePageResponse(
    List<MandateSummaryResponse> items,
    int page,
    int size,
    int totalItems,
    int totalInStatus,
    int unreadableItems) {

  /**
   * Builds the answer.
   *
   * @param page the page
   * @return the answer
   */
  static MandatePageResponse of(ListPage page) {
    return new MandatePageResponse(
        page.items().stream().map(MandateSummaryResponse::of).toList(),
        page.page(),
        page.size(),
        page.totalItems(),
        page.totalInStatus(),
        page.unreadableItems());
  }
}

package de.vera.next.mandate.internal.list;

import de.vera.next.mandate.internal.ListEntry;
import java.util.List;

/**
 * One page of the list (028 data-model.md: MandatePage).
 *
 * @param items the entries of the page
 * @param page the returned page, starting at 0; the last one if the requested page lies behind the
 *     end (FR-013)
 * @param size the page size
 * @param totalItems the number of matching mandates
 * @param totalInStatus the number of all own mandates of the status, also unreadable ones (FR-006)
 * @param unreadableItems the number of mandates of the status that cannot be read (FR-014)
 */
public record ListPage(
    List<ListEntry> items,
    int page,
    int size,
    int totalItems,
    int totalInStatus,
    int unreadableItems) {

  /**
   * Cuts a page out of the sorted matching mandates.
   *
   * @param matching the matching mandates in order
   * @param request the checked request
   * @param unreadable the number of mandates that cannot be read
   * @param readable the number of readable mandates of the status
   * @return the page
   */
  static ListPage of(List<ListEntry> matching, ListRequest request, int unreadable, int readable) {
    int size = request.size();
    int last = matching.isEmpty() ? 0 : (matching.size() - 1) / size;
    int page = Math.min(request.page(), last);
    int from = page * size;
    List<ListEntry> items =
        List.copyOf(matching.subList(from, Math.min(from + size, matching.size())));
    return new ListPage(items, page, size, matching.size(), readable + unreadable, unreadable);
  }
}

package de.vera.next.office.internal;

import java.util.List;

/** Which notices the list shows (046 FR-009). */
public enum NoticeFilter {
  /** New and seen ones, the last arrived first. */
  OPEN,
  /** Completed ones, the last completed first. */
  DONE;

  /**
   * The shown statuses.
   *
   * @return the stored names
   */
  List<String> statuses() {
    return switch (this) {
      case OPEN -> List.of(NoticeStatus.NEW.name(), NoticeStatus.SEEN.name());
      case DONE -> List.of(NoticeStatus.DONE.name());
    };
  }

  /**
   * The time that decides the order.
   *
   * @return the stored name of the field
   */
  String sortField() {
    return switch (this) {
      case OPEN -> Notice.OCCURRED_AT;
      case DONE -> Notice.DONE_AT;
    };
  }
}

package de.vera.next.mandate.internal.list;

import de.vera.next.mandate.internal.ListEntry;
import de.vera.next.mandate.internal.MandateStatus;
import de.vera.next.mandate.internal.Termination;
import java.text.Collator;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Locale;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Order of the list (028 FR-011, FR-012; data-model.md: Sortierung; research R4). The mandate
 * number ascending always decides last, so the order is unique and paging repeats no mandate.
 */
final class ListOrder {

  private static final int RUNNING = 0;

  private static final int TERMINATED = 1;

  private static final int EXCLUDED = 2;

  private static final int ARCHIVED = 3;

  /** Utility class. */
  private ListOrder() {}

  /**
   * Gives the order for one request.
   *
   * @param sort the column
   * @param direction the direction; missing values stay at the end in both
   * @return the order, for one thread only
   */
  static Comparator<ListEntry> of(ListSort sort, ListDirection direction) {
    Comparator<ListEntry> order =
        switch (sort) {
          case MANDATE_NUMBER -> by(ListEntry::mandateNumber, direction);
          case POLICYHOLDER -> byPolicyholder(direction);
          case CITY -> {
            Comparator<String> text = german();
            yield by(ListEntry::city, text, direction)
                .thenComparing(by(ListEntry::postalCode, text, direction));
          }
          case VALID_FROM ->
              by(ListEntry::validFrom, Comparator.<LocalDate>naturalOrder(), direction);
          case TOTAL_SUM -> by(ListEntry::totalSum, direction);
          case UPDATED_AT -> by(ListEntry::updatedAt, direction);
          case STATUS ->
              by(ListOrder::rank, direction)
                  .thenComparing(
                      by(ListOrder::endsOn, Comparator.<LocalDate>naturalOrder(), direction));
        };
    return order.thenComparingInt(ListEntry::mandateNumber);
  }

  /**
   * Orders by company, without one by last name, then by last and first name.
   *
   * @param direction the direction
   * @return the order
   */
  private static Comparator<ListEntry> byPolicyholder(ListDirection direction) {
    Comparator<String> text = german();
    return by(
            (ListEntry entry) -> entry.company() == null ? entry.lastName() : entry.company(),
            text,
            direction)
        .thenComparing(by(ListEntry::lastName, text, direction))
        .thenComparing(by(ListEntry::firstName, text, direction));
  }

  /**
   * Orders by a value that is never missing.
   *
   * @param key gives the value
   * @param direction the direction
   * @param <T> type of the value
   * @return the order
   */
  private static <T extends Comparable<? super T>> Comparator<ListEntry> by(
      Function<ListEntry, T> key, ListDirection direction) {
    return by(key, Comparator.<T>naturalOrder(), direction);
  }

  /**
   * Orders by a value; missing ones come last in both directions.
   *
   * @param key gives the value
   * @param order the ascending order of the values
   * @param direction the direction
   * @param <T> type of the value
   * @return the order
   */
  private static <T> Comparator<ListEntry> by(
      Function<ListEntry, ? extends @Nullable T> key,
      Comparator<? super T> order,
      ListDirection direction) {
    return Comparator.comparing(
        key, Comparator.nullsLast(direction == ListDirection.DESC ? order.reversed() : order));
  }

  /**
   * German order of texts: case, accents and umlauts do not matter, „ä“ counts as „a“ (FR-012).
   *
   * @return the order, for one thread only, as {@link Collator} is not meant for several
   */
  private static Comparator<String> german() {
    Collator collator = Collator.getInstance(Locale.GERMAN);
    collator.setStrength(Collator.PRIMARY);
    // The collator skips spaces and hyphens, which would put "Hofacker" before "Hof Berg". The
    // underscore is the lowest character it does not skip.
    return (a, b) -> collator.compare(separated(a), separated(b));
  }

  /**
   * Makes the ends of words count.
   *
   * @param text the text
   * @return the text with underscores for spaces and hyphens
   */
  private static String separated(String text) {
    return text.replace(' ', '_').replace('-', '_');
  }

  /**
   * Place of the shown status: an excluded mandate is shown as such, although it is archived.
   *
   * @param entry the entry
   * @return the place
   */
  private static int rank(ListEntry entry) {
    Termination termination = entry.termination();
    if (termination != null && termination.kind() == Termination.Kind.NON_PAYMENT) {
      return EXCLUDED;
    }
    if (entry.status() == MandateStatus.ARCHIVED) {
      return ARCHIVED;
    }
    return termination == null ? RUNNING : TERMINATED;
  }

  /**
   * End of the contract.
   *
   * @param entry the entry
   * @return the day, or null without termination
   */
  private static @Nullable LocalDate endsOn(ListEntry entry) {
    return entry.termination() == null ? null : entry.termination().endsOn();
  }
}

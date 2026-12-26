package de.vera.next.mandate.internal.list;

import de.vera.next.mandate.internal.ListEntry;
import de.vera.next.mandate.internal.search.SearchText;
import de.vera.next.mandate.internal.search.SearchText.Word;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Compares the entries with a term (028 FR-001, FR-002; research R3): each word must occur in the
 * mandate number, a part of the name, the postal code or the city, possibly in different ones. The
 * spelling rules are those of the search for positions (026 FR-003).
 */
final class ListFilter implements Predicate<ListEntry> {

  private final List<Word> words;

  /**
   * Creates the filter.
   *
   * @param query the checked term, or null to keep every mandate
   */
  ListFilter(@Nullable String query) {
    this.words = query == null ? List.of() : SearchText.words(query);
  }

  @Override
  public boolean test(ListEntry entry) {
    if (words.isEmpty()) {
      return true;
    }
    List<String> values =
        Stream.of(
                Integer.toString(entry.mandateNumber()),
                entry.company(),
                entry.firstName(),
                entry.lastName(),
                entry.postalCode(),
                entry.city())
            .filter(Objects::nonNull)
            .map(SearchText::normalize)
            .toList();
    return words.stream().allMatch(word -> values.stream().anyMatch(word::in));
  }
}

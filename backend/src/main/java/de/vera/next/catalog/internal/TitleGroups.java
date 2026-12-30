package de.vera.next.catalog.internal;

import de.vera.next.mandate.FreePositions.Found;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Summarizes positions by their titles (048 FR-014, FR-015; research R4): the same title regardless
 * of case, umlauts, accents, punctuation and spaces makes one row per sum and group; similar titles
 * of a sum form a cluster. Similarity is only a hint, a person decides.
 */
final class TitleGroups {

  /**
   * Most rows per sum that are compared with each other; a fixed limit against the quadratic effort
   * (plan T-S13). The most frequent ones are compared.
   */
  static final int MAX_COMPARED = 2000;

  /** Shortest key for which one different character counts as a typing error. */
  private static final int ONE_ERROR_FROM = 5;

  /** Shortest key for which two different characters count as typing errors. */
  private static final int TWO_ERRORS_FROM = 9;

  /** Bits of the signature of a key. */
  private static final int SIGNATURE_MASK = 63;

  /** Not instantiable. */
  private TitleGroups() {}

  /**
   * A position with the template it is assigned to.
   *
   * @param found the position
   * @param templateId the template, or {@code null} for a free position
   */
  record Entry(Found found, @Nullable String templateId) {}

  /**
   * What makes a row: positions of the same key belong together.
   *
   * @param insuredSum the sum
   * @param group the group, or {@code null}
   * @param key the title without anything but its letters and digits
   * @param templateId the template, or {@code null} for free positions
   */
  record Key(String insuredSum, @Nullable String group, String key, @Nullable String templateId) {

    /**
     * The key of a position.
     *
     * @param entry the position
     * @return the key
     */
    static Key of(Entry entry) {
      return new Key(
          entry.found().insuredSum(),
          entry.found().group(),
          String.join("", entry.found().words()),
          entry.templateId());
    }

    /**
     * Hides the title.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Key[redacted]";
    }
  }

  /**
   * A row of the evaluation; {@link #toString()} names no values.
   *
   * @param key what makes the row
   * @param title the most frequent spelling, the alphabetically first of equally frequent ones
   * @param count the number of positions
   * @param total the sum of their values
   * @param smallest the smallest value of a position
   * @param largest the largest value of a position
   * @param cluster the same number for similar rows, or {@code null} without a similar one
   */
  record Row(
      Key key,
      String title,
      int count,
      BigDecimal total,
      BigDecimal smallest,
      BigDecimal largest,
      @Nullable Integer cluster) {

    /**
     * The same row with the number of its cluster.
     *
     * @param number the number, or {@code null}
     * @return the row
     */
    private Row in(@Nullable Integer number) {
      return new Row(key, title, count, total, smallest, largest, number);
    }

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Row[redacted]";
    }
  }

  /**
   * Summarizes positions.
   *
   * @param entries the positions
   * @return the rows; similar ones together, the most frequent first, then by title
   */
  static List<Row> of(Collection<Entry> entries) {
    Map<Key, List<Found>> byKey = new LinkedHashMap<>();
    Map<Key, List<String>> words = new HashMap<>();
    for (Entry entry : entries) {
      Key key = Key.of(entry);
      byKey.computeIfAbsent(key, _ -> new ArrayList<>()).add(entry.found());
      words.putIfAbsent(key, entry.found().words().stream().sorted().toList());
    }
    Comparator<Row> frequentFirst =
        Comparator.comparingInt(Row::count).reversed().thenComparing(TitleGroups::order);
    Map<String, List<Row>> bySum =
        byKey.entrySet().stream()
            .map(group -> row(group.getKey(), group.getValue()))
            .sorted(frequentFirst)
            .collect(
                Collectors.groupingBy(
                    row -> row.key().insuredSum(), LinkedHashMap::new, Collectors.toList()));
    List<List<Row>> clusters = new ArrayList<>();
    bySum.values().forEach(rows -> clusters.addAll(clusters(rows, words)));
    clusters.sort(
        Comparator.<List<Row>>comparingInt(cluster -> cluster.stream().mapToInt(Row::count).sum())
            .reversed()
            .thenComparing(List::getFirst, TitleGroups::order));
    List<Row> ordered = new ArrayList<>();
    int number = 0;
    for (List<Row> cluster : clusters) {
      Integer shown = cluster.size() > 1 ? Integer.valueOf(++number) : null;
      cluster.forEach(row -> ordered.add(row.in(shown)));
    }
    return ordered;
  }

  /**
   * Orders rows by title; equal titles by sum, group and template, so that the order never varies.
   *
   * @param left a row
   * @param right another row
   * @return the comparison
   */
  private static int order(Row left, Row right) {
    return Comparator.comparing(Row::title)
        .thenComparing(row -> row.key().insuredSum())
        .thenComparing(row -> row.key().group(), Comparator.nullsFirst(Comparator.naturalOrder()))
        .thenComparing(
            row -> row.key().templateId(), Comparator.nullsFirst(Comparator.naturalOrder()))
        .compare(left, right);
  }

  /**
   * Summarizes the positions of a row.
   *
   * @param key what makes the row
   * @param positions its positions, at least one
   * @return the row
   */
  private static Row row(Key key, List<Found> positions) {
    Map<String, Long> spellings =
        positions.stream().collect(Collectors.groupingBy(Found::title, Collectors.counting()));
    String title =
        spellings.entrySet().stream()
            .min(
                Map.Entry.<String, Long>comparingByValue()
                    .reversed()
                    .thenComparing(Map.Entry.comparingByKey()))
            .orElseThrow()
            .getKey();
    List<BigDecimal> values = positions.stream().map(Found::value).sorted().toList();
    return new Row(
        key,
        title,
        positions.size(),
        values.stream().reduce(BigDecimal.ZERO, BigDecimal::add),
        values.getFirst(),
        values.getLast(),
        null);
  }

  /**
   * Puts similar rows of a sum together; rows are also together if a third one is similar to both.
   *
   * @param rows the rows of one sum, the most frequent first
   * @param words the sorted words of each row
   * @return the clusters, each in the order of the rows; most have a single row
   */
  private static Collection<List<Row>> clusters(List<Row> rows, Map<Key, List<String>> words) {
    int compared = Math.min(rows.size(), MAX_COMPARED);
    int[] parents = new int[rows.size()];
    List<Title> titles = new ArrayList<>();
    for (int i = 0; i < parents.length; i++) {
      parents[i] = i;
    }
    for (Row row : rows.subList(0, compared)) {
      titles.add(Title.of(row.key().key(), words.getOrDefault(row.key(), List.of())));
    }
    for (int i = 0; i < compared; i++) {
      for (int j = i + 1; j < compared; j++) {
        int root = root(parents, i);
        int other = root(parents, j);
        if (root != other && titles.get(i).similarTo(titles.get(j))) {
          parents[other] = root;
        }
      }
    }
    Map<Integer, List<Row>> clusters = new LinkedHashMap<>();
    for (int i = 0; i < parents.length; i++) {
      clusters.computeIfAbsent(root(parents, i), _ -> new ArrayList<>()).add(rows.get(i));
    }
    return clusters.values();
  }

  /**
   * Finds the representative of a cluster and shortens the way to it.
   *
   * @param parents the parent of each row
   * @param row the row
   * @return the representative
   */
  private static int root(int[] parents, int row) {
    int current = row;
    while (parents[current] != current) {
      parents[current] = parents[parents[current]];
      current = parents[current];
    }
    return current;
  }

  /**
   * A title prepared for comparisons.
   *
   * @param key the letters and digits
   * @param words the sorted words
   * @param signature one bit per character, to rule out most pairs cheaply
   */
  private record Title(String key, List<String> words, long signature) {

    /**
     * Prepares a title.
     *
     * @param key the letters and digits
     * @param words the sorted words
     * @return the title
     */
    private static Title of(String key, List<String> words) {
      long signature = 0;
      for (int i = 0; i < key.length(); i++) {
        signature |= 1L << (key.charAt(i) & SIGNATURE_MASK);
      }
      return new Title(key, words, signature);
    }

    /**
     * Whether two titles are similar: the same words in another order, or few typing errors.
     *
     * @param other the other title
     * @return {@code true} if they are
     */
    private boolean similarTo(Title other) {
      if (words.equals(other.words)) {
        return true;
      }
      int shorter = Math.min(key.length(), other.key.length());
      int allowed = shorter >= TWO_ERRORS_FROM ? 2 : shorter >= ONE_ERROR_FROM ? 1 : 0;
      // Each error changes at most two bits of the signature.
      return Math.abs(key.length() - other.key.length()) <= allowed
          && Long.bitCount(signature ^ other.signature) <= 2 * allowed
          && distance(key, other.key, allowed) <= allowed;
    }

    /**
     * The number of inserted, removed or replaced characters between two texts (Levenshtein).
     *
     * @param left a text
     * @param right another text
     * @param allowed the most of interest; the search ends once it is exceeded
     * @return the number, or more than {@code allowed}
     */
    private static int distance(String left, String right, int allowed) {
      int start = 0;
      int leftEnd = left.length();
      int rightEnd = right.length();
      // Equal beginnings and ends do not count; most titles differ in a few characters only.
      while (start < leftEnd && start < rightEnd && left.charAt(start) == right.charAt(start)) {
        start++;
      }
      while (leftEnd > start
          && rightEnd > start
          && left.charAt(leftEnd - 1) == right.charAt(rightEnd - 1)) {
        leftEnd--;
        rightEnd--;
      }
      int[] previous = new int[rightEnd - start + 1];
      for (int j = 0; j < previous.length; j++) {
        previous[j] = j;
      }
      for (int i = 1; i <= leftEnd - start; i++) {
        int[] current = new int[previous.length];
        current[0] = i;
        int smallest = i;
        for (int j = 1; j < current.length; j++) {
          int replaced = left.charAt(start + i - 1) == right.charAt(start + j - 1) ? 0 : 1;
          current[j] =
              Math.min(Math.min(current[j - 1], previous[j]) + 1, previous[j - 1] + replaced);
          smallest = Math.min(smallest, current[j]);
        }
        if (smallest > allowed) {
          return smallest;
        }
        previous = current;
      }
      return previous[rightEnd - start];
    }
  }
}

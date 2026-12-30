package de.vera.next.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.catalog.internal.TitleGroups.Row;
import de.vera.next.mandate.FreePositions.Found;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Summary of equal and similar titles (048 FR-014, FR-015; research R4). */
class TitleGroupsTest {

  /** One row per sum, group and title with count and amounts, the most frequent spelling. */
  @Test
  @DisplayName("gleiche Bezeichnungen: häufigste Schreibweise, Zahl und Beträge")
  void summarizesEqualTitles() {
    List<Row> rows =
        TitleGroups.of(
            List.of(
                entry("deadStock", null, "Güllefass", 100),
                entry("deadStock", null, "güllefass", 300),
                entry("deadStock", null, "güllefass", 200)));

    assertThat(rows).hasSize(1);
    Row row = rows.getFirst();
    assertThat(row.title()).isEqualTo("güllefass");
    assertThat(row.count()).isEqualTo(3);
    assertThat(row.total()).isEqualByComparingTo("600");
    assertThat(row.smallest()).isEqualByComparingTo("100");
    assertThat(row.largest()).isEqualByComparingTo("300");
    assertThat(row.cluster()).isNull();
    assertThat(row).hasToString("Row[redacted]");
    assertThat(row.key()).hasToString("Key[redacted]");
  }

  /** Of equally frequent spellings the alphabetically first one is shown. */
  @Test
  @DisplayName("gleich häufige Schreibweisen: die alphabetisch erste")
  void tiedSpellings() {
    assertThat(
            TitleGroups.of(
                    List.of(
                        entry("deadStock", null, "pflug", 1), entry("deadStock", null, "Pflug", 1)))
                .getFirst()
                .title())
        .isEqualTo("Pflug");
  }

  /** Sum and group separate rows; the same title in two groups is similar, in two sums not. */
  @Test
  @DisplayName("Summe und Gruppe trennen Zeilen; nur innerhalb einer Summe ähnlich")
  void separatesSumsAndGroups() {
    List<Row> rows =
        TitleGroups.of(
            List.of(
                entry("deadStock", null, "Melkstand", 1),
                entry("deadStock", "CATTLE_STABLE", "Melkstand", 1),
                entry("livestock", null, "Melkstand", 1)));

    assertThat(rows).hasSize(3);
    assertThat(cluster(rows, "deadStock", null)).isNotNull();
    assertThat(cluster(rows, "deadStock", "CATTLE_STABLE"))
        .isEqualTo(cluster(rows, "deadStock", null));
    assertThat(cluster(rows, "livestock", null)).isNull();
  }

  /** The limits of typing errors: none below 5 characters, one from 5, two from 9. */
  @Test
  @DisplayName("Tippfehler: keiner unter 5, einer ab 5, zwei ab 9 Zeichen; Wortfolge egal")
  void similarity() {
    assertThat(similar("Egge", "Eggen")).isFalse();
    assertThat(similar("Pflug", "Pflugs")).isTrue();
    assertThat(similar("Pflug", "Pflegt")).isFalse();
    assertThat(similar("Heuraupe", "Heuraxxe")).isFalse();
    assertThat(similar("Aufsitzmaher", "Aufsizmahr")).isTrue();
    assertThat(similar("Aufsitzmaher", "Aufizmahr")).isFalse();
    assertThat(similar("Wagen alt", "alt Wagen")).isTrue();
    assertThat(similar("Kran", "Kuh")).isFalse();
  }

  /** Clusters by their total frequency, then by title. */
  @Test
  @DisplayName("Reihenfolge: Gruppen ähnlicher nach ihrer Häufigkeit, dann Titel")
  void order() {
    List<TitleGroups.Entry> entries = new ArrayList<>();
    entries.addAll(times(2, "Zange"));
    entries.addAll(times(2, "Heuraupe"));
    entries.addAll(times(1, "Heuraupen"));
    entries.addAll(times(2, "Amboss"));

    List<Row> rows = TitleGroups.of(entries);

    assertThat(rows)
        .extracting(Row::title)
        .containsExactly("Heuraupe", "Heuraupen", "Amboss", "Zange");
    assertThat(rows).extracting(Row::cluster).containsExactly(1, 1, null, null);
  }

  /** Beyond the limit rows are still shown, only not compared (T-S13). */
  @Test
  @DisplayName("mehr als 2.000 Zeilen einer Summe: alle da, nur die häufigsten verglichen")
  void limitsComparisons() {
    List<TitleGroups.Entry> entries = new ArrayList<>();
    IntStream.range(0, TitleGroups.MAX_COMPARED)
        .forEach(i -> entries.addAll(times(2, Integer.toString(i, 26) + "abcdefgh" + i * 7919)));
    entries.addAll(times(1, "Seltenes Gerät"));
    entries.addAll(times(1, "Seltenes Geräd"));

    List<Row> rows = TitleGroups.of(entries);

    assertThat(rows).hasSize(TitleGroups.MAX_COMPARED + 2);
    assertThat(rows)
        .filteredOn(row -> row.title().startsWith("Seltenes"))
        .extracting(Row::cluster)
        .containsOnlyNulls();
  }

  /**
   * Whether two titles of a sum stand together.
   *
   * @param left a title
   * @param right another title
   * @return {@code true} if they are similar
   */
  private static boolean similar(String left, String right) {
    return TitleGroups.of(
                List.of(entry("deadStock", null, left, 1), entry("deadStock", null, right, 1)))
            .getFirst()
            .cluster()
        != null;
  }

  /**
   * The cluster of the row of a sum and group.
   *
   * @param rows the rows
   * @param sum the sum
   * @param group the group, or {@code null}
   * @return the cluster, or {@code null}
   */
  private static @Nullable Integer cluster(List<Row> rows, String sum, @Nullable String group) {
    return rows.stream()
        .filter(row -> row.key().insuredSum().equals(sum))
        .filter(row -> java.util.Objects.equals(row.key().group(), group))
        .findFirst()
        .orElseThrow()
        .cluster();
  }

  /**
   * Several positions of one title.
   *
   * @param count the number
   * @param title the title
   * @return the positions
   */
  private static List<TitleGroups.Entry> times(int count, String title) {
    return IntStream.range(0, count).mapToObj(i -> entry("deadStock", null, title, 1)).toList();
  }

  /**
   * A free position.
   *
   * @param sum the sum
   * @param group the group, or {@code null}
   * @param title the title
   * @param value the value
   * @return the position
   */
  private static TitleGroups.Entry entry(
      String sum, @Nullable String group, String title, int value) {
    return new TitleGroups.Entry(
        new Found(
            "m",
            "p",
            sum,
            group,
            title,
            List.of(title.toLowerCase(Locale.ROOT).split(" ", -1)),
            BigDecimal.valueOf(value)),
        null);
  }
}

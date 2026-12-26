package de.vera.next.mandate.internal.list;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.ListEntry;
import de.vera.next.mandate.internal.MandateStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Comparison of the entries with a term (028 FR-001, FR-002; SC-003; T024). */
class ListFilterTest {

  private static final ListEntry ENTRY =
      new ListEntry(
          "MMMMMMMMMMMMMMMMMMMMMM",
          30_012,
          "Hofladen Süd GbR",
          "Änne",
          "Müller-Weiß",
          "91522",
          "Ansbach",
          LocalDate.of(2026, 3, 1),
          new BigDecimal("185000.00"),
          false,
          Instant.parse("2026-12-20T09:15:00Z"),
          MandateStatus.ACTIVE,
          null);

  /**
   * Whether the entry matches.
   *
   * @param term the term
   * @return true if it does
   */
  private static boolean matches(String term) {
    return new ListFilter(term).test(ENTRY);
  }

  /**
   * Every field of FR-001 is found, in full, in part and in any spelling.
   *
   * @param term the term
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "30012",
        "001",
        "Hofladen",
        "hofl",
        "SÜD",
        "sued",
        "Änne",
        "aenne",
        "müller",
        "mueller",
        "MÜLLER",
        "weiss",
        "Müller-Weiß",
        "91522",
        "915",
        "Ansbach",
        "nsba"
      })
  @DisplayName("findet jede Angabe, Wortteile und andere Schreibweisen")
  void findsEveryField(String term) {
    assertThat(matches(term)).isTrue();
  }

  /** Each word must occur, but may do so in another field. */
  @Test
  @DisplayName("jedes Wort muss vorkommen, auch in verschiedenen Angaben")
  void wordsInDifferentFields() {
    assertThat(matches("mueller ansbach")).isTrue();
    assertThat(matches("ansbach  30012 gbr")).isTrue();
    assertThat(matches("mueller münchen")).isFalse();
  }

  /**
   * Other values of the list are not compared, and no character is a placeholder.
   *
   * @param term the term
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "185000",
        "2026",
        "2026-03-01",
        "ACTIVE",
        "MMMM",
        "M*ller",
        "M%ller",
        "M.*ller",
        "a%",
        "Hofladen_Süd",
        "$ne1"
      })
  @DisplayName("findet keine anderen Angaben und kennt keine Platzhalter")
  void nothingElse(String term) {
    assertThat(matches(term)).isFalse();
  }

  /** Without term every mandate stays. */
  @Test
  @DisplayName("ohne Begriff bleibt jedes Mandat")
  void withoutTerm() {
    assertThat(new ListFilter(null).test(ENTRY)).isTrue();
  }
}

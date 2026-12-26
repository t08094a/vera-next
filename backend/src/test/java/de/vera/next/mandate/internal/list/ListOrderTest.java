package de.vera.next.mandate.internal.list;

import static de.vera.next.mandate.internal.list.ListEntries.at;
import static de.vera.next.mandate.internal.list.ListEntries.inStatus;
import static de.vera.next.mandate.internal.list.ListEntries.named;
import static de.vera.next.mandate.internal.list.ListEntries.valued;
import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.ListEntry;
import de.vera.next.mandate.internal.MandateStatus;
import de.vera.next.mandate.internal.Termination.Kind;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Order of the list (028 FR-011, FR-012; data-model.md: Sortierung; T040). */
class ListOrderTest {

  /**
   * Sorts entries.
   *
   * @param sort the column
   * @param direction the direction
   * @param entries the entries
   * @return the mandate numbers in order
   */
  private static List<Integer> sorted(
      ListSort sort, ListDirection direction, ListEntry... entries) {
    List<ListEntry> list = new ArrayList<>(List.of(entries));
    list.sort(ListOrder.of(sort, direction));
    return list.stream().map(ListEntry::mandateNumber).toList();
  }

  /** The number orders as a number. */
  @Test
  @DisplayName("Mandatsnummer als Zahl")
  void byNumber() {
    ListEntry[] entries = {named(30_003, null, null, "A"), named(9, null, null, "B")};

    assertThat(sorted(ListSort.MANDATE_NUMBER, ListDirection.ASC, entries))
        .containsExactly(9, 30_003);
    assertThat(sorted(ListSort.MANDATE_NUMBER, ListDirection.DESC, entries))
        .containsExactly(30_003, 9);
  }

  /** US4 scenario 4: company, otherwise last name; „ä“ like „a“. */
  @Test
  @DisplayName("Versicherungsnehmer: Firma, sonst Nachname; Ähren vor Bauer vor Zeller")
  void byPolicyholder() {
    ListEntry[] entries = {
      named(1, null, "Anton", "Zeller"),
      named(2, "Ähren GbR", null, null),
      named(3, null, "Xaver", "Bauer")
    };

    assertThat(sorted(ListSort.POLICYHOLDER, ListDirection.ASC, entries)).containsExactly(2, 3, 1);
    assertThat(sorted(ListSort.POLICYHOLDER, ListDirection.DESC, entries)).containsExactly(1, 3, 2);
  }

  /** Umlauts and case do not matter, so the first name decides between equal last names. */
  @Test
  @DisplayName("Umlaut und Großschreibung gleich, dann Vorname; fehlender Vorname am Ende")
  void namesAreComparedByLetters() {
    ListEntry[] entries = {
      named(1, null, "Zoe", "Muller"),
      named(2, null, "Anna", "Müller"),
      named(3, null, "Berta", "MÜLLER"),
      named(4, null, null, "Müller"),
      named(5, null, "Änne", "Müller")
    };

    assertThat(sorted(ListSort.POLICYHOLDER, ListDirection.ASC, entries))
        .containsExactly(2, 5, 3, 1, 4);
    assertThat(sorted(ListSort.POLICYHOLDER, ListDirection.DESC, entries))
        .containsExactly(1, 3, 5, 2, 4);
  }

  /** The person decides between equal companies. */
  @Test
  @DisplayName("gleiche Firma: Nachname, dann Vorname")
  void sameCompany() {
    ListEntry[] entries = {
      named(1, "Hof GbR", "Hans", "Weiß"),
      named(2, "Hof GbR", "Anna", "Weiss"),
      named(3, "Hof GbR", "Zoe", "Adler")
    };

    assertThat(sorted(ListSort.POLICYHOLDER, ListDirection.ASC, entries)).containsExactly(3, 2, 1);
  }

  /** A word ends before the next letter, so short names stay together. */
  @Test
  @DisplayName("„Hof Berg“ und „Hof-Zell“ vor „Hofacker“")
  void wordsBeforeLetters() {
    assertThat(
            sorted(
                ListSort.POLICYHOLDER,
                ListDirection.ASC,
                named(1, "Hofacker", null, null),
                named(2, "Hof-Zell", null, null),
                named(3, "Hof Berg", null, null),
                named(4, "Hof", null, null)))
        .containsExactly(4, 3, 2, 1);
  }

  /** City first, then postal code. */
  @Test
  @DisplayName("Ort, dann Postleitzahl")
  void byCity() {
    ListEntry[] entries = {
      at(1, "97070", "Würzburg"), at(2, "90403", "Nürnberg"), at(3, "90402", "Nürnberg")
    };

    assertThat(sorted(ListSort.CITY, ListDirection.ASC, entries)).containsExactly(3, 2, 1);
    assertThat(sorted(ListSort.CITY, ListDirection.DESC, entries)).containsExactly(1, 2, 3);
  }

  /** Dates, sums and times order by value, not as text. */
  @Test
  @DisplayName("Gültig ab, Gesamtsumme und letzte Änderung nach Wert")
  void byValue() {
    ListEntry[] entries = {
      valued(1, "1000.00", 3, 500), valued(2, "99.00", 1, 900), valued(3, "20000.00", 2, 100)
    };

    assertThat(sorted(ListSort.VALID_FROM, ListDirection.ASC, entries)).containsExactly(2, 3, 1);
    assertThat(sorted(ListSort.VALID_FROM, ListDirection.DESC, entries)).containsExactly(1, 3, 2);
    assertThat(sorted(ListSort.TOTAL_SUM, ListDirection.ASC, entries)).containsExactly(2, 1, 3);
    assertThat(sorted(ListSort.TOTAL_SUM, ListDirection.DESC, entries)).containsExactly(3, 1, 2);
    assertThat(sorted(ListSort.UPDATED_AT, ListDirection.ASC, entries)).containsExactly(3, 1, 2);
    assertThat(sorted(ListSort.UPDATED_AT, ListDirection.DESC, entries)).containsExactly(2, 1, 3);
  }

  /** Running, terminated, excluded, archived; equal ones by end of the contract. */
  @Test
  @DisplayName("Status: laufend, gekündigt, ausgeschlossen, archiviert; dann Vertragsende")
  void byStatus() {
    ListEntry[] entries = {
      inStatus(1, MandateStatus.ARCHIVED, null, null),
      inStatus(2, MandateStatus.ARCHIVED, Kind.ORDINARY, "2025-12-31"),
      inStatus(3, MandateStatus.ARCHIVED, Kind.NON_PAYMENT, "2026-03-15"),
      inStatus(4, MandateStatus.ACTIVE, Kind.ORDINARY, "2027-12-31"),
      inStatus(5, MandateStatus.ACTIVE, Kind.ORDINARY, "2026-12-31"),
      inStatus(6, MandateStatus.ACTIVE, null, null)
    };

    assertThat(sorted(ListSort.STATUS, ListDirection.ASC, entries))
        .containsExactly(6, 5, 4, 3, 2, 1);
    assertThat(sorted(ListSort.STATUS, ListDirection.DESC, entries))
        .containsExactly(2, 1, 3, 4, 5, 6);
  }

  /** The number ascending decides in both directions, so paging never repeats a mandate. */
  @Test
  @DisplayName("Gleichstand: Mandatsnummer aufsteigend in beiden Richtungen")
  void tieByNumber() {
    ListEntry[] entries = {
      named(3, null, "A", "Huber"), named(1, null, "A", "Huber"), named(2, null, "A", "Huber")
    };

    for (ListSort sort : ListSort.values()) {
      if (sort != ListSort.MANDATE_NUMBER) {
        assertThat(sorted(sort, ListDirection.ASC, entries))
            .as(sort.name())
            .containsExactly(1, 2, 3);
        assertThat(sorted(sort, ListDirection.DESC, entries))
            .as(sort.name())
            .containsExactly(1, 2, 3);
      }
    }
  }
}

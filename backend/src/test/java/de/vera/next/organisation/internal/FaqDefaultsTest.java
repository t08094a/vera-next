package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The shipped frequently asked questions (038 FR-012 to FR-014, research R3, R8). */
class FaqDefaultsTest {

  private final List<FaqEntry> entries = FaqDefaults.load();

  /** Die mitgelieferten Fragen decken die Themen des Issues ab. */
  @Test
  @DisplayName("die mitgelieferten Fragen decken alle Themen aus FR-012 ab")
  void topics() {
    assertThat(entries.stream().map(FaqEntry::topic).distinct())
        .containsExactly(
            "Umsatzsteuer",
            "Versicherungsumfang",
            "Erntewerte und Referenzwerte",
            "Versicherungsschein und Versionen",
            "Sitzung und Entwürfe");
    assertThat(entries.stream().map(FaqEntry::question))
        .containsExactly(
            "Was heißt „optierend“, was „pauschalierend“?",
            "Welche Beträge trage ich netto ein, welche brutto?",
            "Was geschieht, wenn ich ein Mandat auf „optierend“ umstelle?",
            "Was geschieht, wenn ich „Optierend“ wieder zurücknehme?",
            "Was ist eine Nebenversicherung?",
            "Wie entsteht der Betrag eines Erntewerts?",
            "Woher kommen die Referenzwerte, und übernimmt VERA sie?",
            "Warum ist ein Betrag auf volle 50 € aufgerundet?",
            "Was bedeutet der Hinweis zu den Aufräumarbeiten?",
            "Wie entsteht die erste Version eines Versicherungsscheins?",
            "Wie ändere ich einen abgeschlossenen Versicherungsschein?",
            "Was kann ich ohne neue Version ändern?",
            "Ab wann gilt eine Version?",
            "Wie nehme ich Änderungen einer offenen Version zurück?",
            "Wann endet meine Sitzung?",
            "Was geschieht beim Sitzungsende mit nicht gespeicherten Eingaben?",
            "Wo finde ich meine Entwürfe?");
  }

  /** Sie lassen Platz für eigene Fragen und lassen sich ohne Änderung speichern. */
  @Test
  @DisplayName("die mitgelieferten Fragen brauchen höchstens die Hälfte des Platzes")
  void size() {
    assertThat(entries.stream().mapToInt(FaqEntry::length).sum())
        .isLessThanOrEqualTo(FaqValidation.MAX_TOTAL / 2);
  }

  /** Werte aus den Einstellungen stehen nicht in den Antworten. */
  @Test
  @DisplayName("keine Antwort nennt einen Wert aus den Einstellungen")
  void noConfigurableValues() {
    assertThat(entries)
        .allSatisfy(entry ->
            assertThat(entry.answer())
                .doesNotContain("%")
                .doesNotContainIgnoringCase("prozent")
                .doesNotContainPattern("\\d+ (Tage|Monate)"));
  }

  /** Antworten zur Umsatzsteuer sind keine Steuerberatung und verweisen auf die Erklärung. */
  @Test
  @DisplayName("Antworten zur Umsatzsteuer verweisen auf Steuerberater und Erklärung am Feld")
  void tax() {
    assertThat(entries.stream().filter(entry -> entry.topic().equals("Umsatzsteuer")))
        .hasSize(4)
        .allSatisfy(entry ->
            assertThat(entry.answer())
                .contains("keine Steuerberatung")
                .contains("Steuerberater")
                .contains("„Was bedeutet ‚optierend‘?“"));
  }

  /**
   * Die Antworten nennen die Ausnahmen aus den Spezifikationen (SC-004, Research R8).
   *
   * @param question the shipped question
   * @param expected the part that its answer has to contain
   */
  @ParameterizedTest(name = "{0}")
  @DisplayName("die Antworten nennen die Ausnahmen aus den Spezifikationen")
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          Was geschieht, wenn ich „Optierend“ wieder zurücknehme? | außer dem Häuslichen Inventar
          Was ist eine Nebenversicherung? | bei einem anderen Versicherer versichert
          Was ist eine Nebenversicherung? | § 33 der Satzung
          Was ist eine Nebenversicherung? | VERA prüft diese Mindestsumme nicht
          Was bedeutet der Hinweis zu den Aufräumarbeiten? | Summe aller Erntewerte, sie selbst eingeschlossen
          Wie entsteht die erste Version eines Versicherungsscheins? | Export an die Finanzbehörde
          Was kann ich ohne neue Version ändern? | „Gültig ab“ des Mandats ist nur änderbar, solange Version 1 offen ist
          Was kann ich ohne neue Version ändern? | Tag der Aushändigung lässt sich nach dem Abschluss von Version 1 nur noch mit Begründung berichtigen
          Wo finde ich meine Entwürfe? | Wird ein Mandat gelöscht, entfallen auch seine Entwürfe
          """)
  void exceptions(String question, String expected) {
    assertThat(entries)
        .filteredOn(entry -> entry.question().equals(question))
        .singleElement()
        .satisfies(entry -> assertThat(entry.answer()).contains(expected));
  }
}

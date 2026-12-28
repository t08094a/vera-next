package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.organisation.internal.FaqInput.EntryInput;
import de.vera.next.shared.ValidationFailedException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Rules of the frequently asked questions (038 FR-006, FR-007, data-model.md, plan T-F4). */
class FaqValidationTest {

  /** Gültige Einträge bleiben in ihrer Reihenfolge; Leerraum am Rand entfällt. */
  @Test
  @DisplayName("gültige Einträge bleiben in Reihenfolge, Leerraum am Rand entfällt")
  void valid() {
    assertThat(
            FaqValidation.forChange(
                input(
                    entry(" Sitzung ", " Wann endet sie? ", "\n Nach einer Pause.\n\nMehr. \n"),
                    entry("Beträge", "Netto?", "Ja, <b>netto</b>."))))
        .containsExactly(
            new FaqEntry("Sitzung", "Wann endet sie?", "Nach einer Pause.\n\nMehr."),
            new FaqEntry("Beträge", "Netto?", "Ja, <b>netto</b>."));
  }

  /** Eine leere Liste ist erlaubt. */
  @Test
  @DisplayName("eine leere Liste ist erlaubt")
  void empty() {
    assertThat(FaqValidation.forChange(input())).isEmpty();
  }

  /**
   * Die Grenzlängen sind erlaubt, ein Zeichen mehr oder weniger nicht.
   *
   * @param field das Feld
   * @param min die kleinste Länge
   * @param max die größte Länge
   */
  @ParameterizedTest
  @CsvSource({"topic,2,60", "question,3,200", "answer,3,3000"})
  @DisplayName("Grenzlängen sind erlaubt, ein Zeichen mehr oder weniger nicht")
  void lengths(String field, int min, int max) {
    assertThat(errors(with(field, "x".repeat(min)))).isEmpty();
    assertThat(errors(with(field, "x".repeat(max)))).isEmpty();
    assertThat(errors(with(field, "x".repeat(min - 1))))
        .containsExactly("entries[0]." + field + " TOO_SHORT");
    assertThat(errors(with(field, "x".repeat(max + 1))))
        .containsExactly("entries[0]." + field + " TOO_LONG");
  }

  /** Fehlende und leere Angaben werden je Feld gemeldet, auch geschützte Leerzeichen. */
  @Test
  @DisplayName("fehlende und leere Angaben werden je Feld gemeldet")
  void required() {
    assertThat(errors(entry(null, "  ", "\u00a0\u00a0\u00a0")))
        .containsExactly(
            "entries[0].topic REQUIRED",
            "entries[0].question REQUIRED",
            "entries[0].answer REQUIRED");
  }

  /** Fehlende Liste, fehlender Eintrag, fehlende und negative Version. */
  @Test
  @DisplayName("fehlende Liste, fehlender Eintrag und ungültige Version werden abgewiesen")
  void structure() {
    assertThat(errors(new FaqInput(null, null)))
        .containsExactly("version REQUIRED", "entries REQUIRED");
    assertThat(errors(new FaqInput(-1L, List.of()))).containsExactly("version OUT_OF_RANGE");
    assertThat(errors(new FaqInput(0L, Collections.singletonList(null))))
        .containsExactly("entries[0] REQUIRED");
  }

  /**
   * Steuerzeichen, Schreibrichtung und unsichtbare Zeichen sind überall verboten.
   *
   * @param character das Zeichen
   */
  @ParameterizedTest
  @ValueSource(strings = {"\t", "\r", "\u0000", "\u202e", "\u200b", "\u2028", "\ud800"})
  @DisplayName("unsichtbare Zeichen sind in jedem Feld verboten, auch am Rand")
  void invisible(String character) {
    for (String field : List.of("topic", "question", "answer")) {
      assertThat(errors(with(field, "Text" + character + "Text")))
          .containsExactly("entries[0]." + field + " INVALID_CHARACTERS");
      assertThat(errors(with(field, "Text" + character)))
          .containsExactly("entries[0]." + field + " INVALID_CHARACTERS");
    }
  }

  /** Zeilenumbrüche gibt es nur in der Antwort. */
  @Test
  @DisplayName("Zeilenumbrüche gibt es nur in der Antwort")
  void lineBreaks() {
    assertThat(errors(with("answer", "eins\nzwei"))).isEmpty();
    assertThat(errors(with("topic", "eins\nzwei")))
        .containsExactly("entries[0].topic INVALID_CHARACTERS");
    assertThat(errors(with("question", "eins\nzwei")))
        .containsExactly("entries[0].question INVALID_CHARACTERS");
  }

  /** Dieselbe Frage ist je Thema nur einmal erlaubt, in einem anderen Thema schon. */
  @Test
  @DisplayName("dieselbe Frage ist je Thema nur einmal erlaubt")
  void duplicate() {
    assertThat(
            errors(
                entry("Thema", "Frage?", "Antwort"),
                entry("Anderes", "Frage?", "Antwort"),
                entry("Thema", " Frage? ", "Andere Antwort")))
        .containsExactly("entries[2].question DUPLICATE");
  }

  /** 50 Einträge sind erlaubt, 51 nicht. */
  @Test
  @DisplayName("50 Einträge sind erlaubt, 51 nicht")
  void count() {
    assertThat(errors(many(50, 3))).isEmpty();
    assertThat(errors(many(51, 3))).containsExactly("entries TOO_MANY");
  }

  /** Zusammen sind 20.000 Zeichen erlaubt, eines mehr nicht. */
  @Test
  @DisplayName("zusammen sind 20.000 Zeichen erlaubt")
  void total() {
    // 10 entries with a topic of 5 and a question of 8 characters.
    EntryInput[] full = many(10, 1987);
    assertThat(errors(full)).isEmpty();
    full[0] = with("answer", "x".repeat(1989));
    assertThat(errors(full)).containsExactly("entries TOTAL_TOO_LONG");
  }

  /**
   * Entries with different questions of 8 characters.
   *
   * @param count the number
   * @param answer length of the answers
   * @return the entries
   */
  private static EntryInput[] many(int count, int answer) {
    return IntStream.range(0, count)
        .mapToObj(i -> entry("Thema", "Frage %02d".formatted(i), "x".repeat(answer)))
        .toArray(EntryInput[]::new);
  }

  /**
   * A valid entry with one other value; topic 5, question 7 characters.
   *
   * @param field the field
   * @param value the value
   * @return the entry
   */
  private static EntryInput with(String field, String value) {
    return entry(
        field.equals("topic") ? value : "Thema",
        field.equals("question") ? value : "Frage ?",
        field.equals("answer") ? value : "Antwort");
  }

  /**
   * An entry.
   *
   * @param topic the topic
   * @param question the question
   * @param answer the answer
   * @return the input
   */
  private static EntryInput entry(
      @Nullable String topic, @Nullable String question, @Nullable String answer) {
    return new EntryInput(topic, question, answer);
  }

  /**
   * A change with these entries.
   *
   * @param entries the entries
   * @return the input
   */
  private static FaqInput input(EntryInput... entries) {
    return new FaqInput(0L, Arrays.asList(entries));
  }

  /**
   * Checks a change with these entries.
   *
   * @param entries the entries
   * @return the errors as "field code"; empty if valid
   */
  private static List<String> errors(EntryInput... entries) {
    return errors(input(entries));
  }

  /**
   * Checks a change.
   *
   * @param input the input
   * @return the errors as "field code"; empty if valid
   */
  private static List<String> errors(FaqInput input) {
    ValidationFailedException failure =
        catchThrowableOfType(ValidationFailedException.class, () -> FaqValidation.forChange(input));
    return failure == null
        ? List.of()
        : failure.errors().stream().map(e -> e.field() + " " + e.code()).toList();
  }
}

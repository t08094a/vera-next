package de.vera.next.trustedperson.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.internal.OutputProfileSettings.OwnProfile;
import de.vera.next.trustedperson.internal.OutputProfileSettings.ProfileList;
import de.vera.next.trustedperson.internal.OutputProfilesInput.ListInput;
import de.vera.next.trustedperson.internal.OutputProfilesInput.OwnInput;
import de.vera.next.trustedperson.internal.OutputProfilesInput.PartInput;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The rules for profiles (036 FR-004, FR-032; data-model.md „Prüfregeln“; plan.md T-P4, T-P7).
 * Every rule is checked at its limits.
 */
class OutputProfilesValidationTest {

  private static final String STORED_ID = "0b0f7a52-0000-4000-8000-000000000001";

  private static final ListInput PDF =
      new ListInput("certificate-and-contents", List.of(), List.of());

  /** Valid input is taken over; a new profile gets an ID, a stored one keeps its own. */
  @Test
  @DisplayName("gültige Eingabe: Name gekürzt, neue Kennung vergeben, vorhandene behalten")
  void valid() {
    OutputProfileSettings checked =
        validate(
            print(
                "complete",
                List.of("single"),
                own(null, "  Für das Büro ", part("CERTIFICATE", 2)),
                own(STORED_ID, "Alt", part("CONTENTS", 9), part("CERTIFICATE", 1))));

    ProfileList list = checked.print();
    assertThat(list.favouriteId()).isEqualTo("complete");
    assertThat(list.blankPages()).containsExactly("single");
    assertThat(list.own()).extracting(OwnProfile::name).containsExactly("Für das Büro", "Alt");
    assertThat(list.own().get(0).id()).matches("[0-9a-f-]{36}").isNotEqualTo(STORED_ID);
    assertThat(list.own().get(1).id()).isEqualTo(STORED_ID);
    assertThat(list.own().get(1).parts())
        .containsExactly(
            new OutputPart(OutputDocument.CONTENTS, 9),
            new OutputPart(OutputDocument.CERTIFICATE, 1));
    assertThat(checked.pdf().own()).isEmpty();
  }

  /** The limits themselves are allowed: 60 characters, 10 entries, 20 copies, 20 profiles. */
  @Test
  @DisplayName("Grenzen selbst sind erlaubt")
  void limits() {
    PartInput[] ten = Collections.nCopies(10, part("CERTIFICATE", 2)).toArray(PartInput[]::new);
    OwnInput[] twenty =
        IntStream.range(0, 20)
            .mapToObj(i -> own(null, "x".repeat(58) + (10 + i), ten))
            .toArray(OwnInput[]::new);

    assertThat(validate(print("single", List.of(), twenty)).print().own()).hasSize(20);
  }

  /** Missing lists and fields are named. */
  @Test
  @DisplayName("fehlende Listen und Felder: REQUIRED")
  void missing() {
    assertThat(errors(new OutputProfilesInput(0L, null, null)))
        .containsExactly(error("print", "REQUIRED"), error("pdf", "REQUIRED"));
    assertThat(errors(new ListInput(null, null, null)))
        .containsExactly(
            error("print.own", "REQUIRED"),
            error("print.blankPages", "REQUIRED"),
            error("print.favouriteId", "REQUIRED"));
    assertThat(errors(print("single", List.of(), new OwnInput(null, " ", null, null))))
        .containsExactly(
            error("print.own[0].name", "REQUIRED"),
            error("print.own[0].blankPages", "REQUIRED"),
            error("print.own[0].parts", "REQUIRED"));
    assertThat(errors(print("single", List.of(), own(null, "A"))))
        .containsExactly(error("print.own[0].parts", "REQUIRED"));
    assertThat(errors(print("single", List.of(), own(null, "A", new PartInput(null, null)))))
        .containsExactly(
            error("print.own[0].parts[0].document", "REQUIRED"),
            error("print.own[0].parts[0].copies", "REQUIRED"));
    assertThat(
            errors(
                new ListInput(
                    "single", List.of(), new ArrayList<>(Arrays.asList((OwnInput) null)))))
        .containsExactly(error("print.own[0]", "REQUIRED"));
    assertThat(errors(print("single", List.of(), own(null, "A", (PartInput) null))))
        .containsExactly(error("print.own[0].parts[0]", "REQUIRED"));
  }

  /**
   * Names that are not allowed.
   *
   * @param name the name
   * @param code the expected code
   */
  @ParameterizedTest
  @CsvSource({
    "'Zeile\nzwei', INVALID_CHARACTERS",
    "'a\u200Bb', INVALID_CHARACTERS",
    "'\u202Eabc', INVALID_CHARACTERS",
    "1234567890123456789012345678901234567890123456789012345678901, LENGTH",
    "gesamtAUSDRUCK, DUPLICATE"
  })
  @DisplayName("Name: Zeichen, Länge, Gleichheit mit vorgegebenem")
  void name(String name, String code) {
    assertThat(errors(print("single", List.of(), own(null, name, part("CERTIFICATE", 1)))))
        .containsExactly(error("print.own[0].name", code));
  }

  /** The same name twice in one list is refused; the same name in the other list is allowed. */
  @Test
  @DisplayName("Name doppelt in einer Liste, in der anderen erlaubt")
  void duplicateName() {
    OwnInput first = own(null, "Büro", part("CERTIFICATE", 1));
    OwnInput second = own(null, "BÜRO", part("CERTIFICATE", 1));

    assertThat(errors(print("single", List.of(), first, second)))
        .containsExactly(error("print.own[1].name", "DUPLICATE"));
    OutputProfilesInput both =
        new OutputProfilesInput(
            0L,
            print("single", List.of(), first),
            new ListInput("certificate-and-contents", List.of(), List.of(second)));
    assertThat(OutputProfilesValidation.validate(both, stored()).pdf().own()).hasSize(1);
  }

  /** Numbers of profiles, entries and copies are limited. */
  @Test
  @DisplayName("zu viele Profile, Einträge und Exemplare")
  void tooMany() {
    OwnInput[] profiles =
        IntStream.range(0, 21)
            .mapToObj(i -> own(null, "P" + i, part("CERTIFICATE", 1)))
            .toArray(OwnInput[]::new);
    assertThat(errors(print("single", List.of(), profiles)))
        .containsExactly(error("print.own", "TOO_MANY"));
    PartInput[] entries = Collections.nCopies(11, part("CERTIFICATE", 1)).toArray(PartInput[]::new);
    assertThat(errors(print("single", List.of(), own(null, "A", entries))))
        .containsExactly(error("print.own[0].parts", "TOO_MANY"));
    assertThat(
            errors(
                print(
                    "single",
                    List.of(),
                    own(
                        null,
                        "A",
                        part("CERTIFICATE", 9),
                        part("CONTENTS", 9),
                        part("CERTIFICATE", 3)))))
        .containsExactly(error("print.own[0].parts", "TOO_MANY"));
  }

  /**
   * Copies outside 1 to 9 are refused, without overflow for large values.
   *
   * @param copies the copies
   */
  @ParameterizedTest
  @CsvSource({"0", "-1", "10", "2147483647"})
  @DisplayName("Anzahl außerhalb 1 bis 9: RANGE")
  void copies(int copies) {
    assertThat(errors(print("single", List.of(), own(null, "A", part("CERTIFICATE", copies)))))
        .containsExactly(error("print.own[0].parts[0].copies", "RANGE"));
  }

  /** Unknown documents and IDs of other lists or profiles are refused. */
  @Test
  @DisplayName("unbekannte Dokumente und Kennungen: NOT_ALLOWED")
  void notAllowed() {
    assertThat(errors(print("single", List.of(), own(null, "A", part("certificate", 1)))))
        .containsExactly(error("print.own[0].parts[0].document", "NOT_ALLOWED"));
    assertThat(errors(print("certificate-and-contents", List.of())))
        .containsExactly(error("print.favouriteId", "NOT_ALLOWED"));
    assertThat(errors(print(STORED_ID, List.of())))
        .as("Favorit wird mit derselben Eingabe gelöscht")
        .containsExactly(error("print.favouriteId", "NOT_ALLOWED"));
    assertThat(errors(print("single", List.of(STORED_ID))))
        .containsExactly(error("print.blankPages", "NOT_ALLOWED"));
    assertThat(errors(print("single", List.of("single", "single"))))
        .containsExactly(error("print.blankPages", "NOT_ALLOWED"));
    assertThat(errors(new ListInput("single", Collections.singletonList((String) null), List.of())))
        .containsExactly(error("print.blankPages", "NOT_ALLOWED"));
    OwnInput foreign = own("0b0f7a52-0000-4000-8000-000000000002", "A", part("CERTIFICATE", 1));
    assertThat(errors(print("single", List.of(), foreign)))
        .containsExactly(error("print.own[0].id", "NOT_ALLOWED"));
    OwnInput once = own(STORED_ID, "A", part("CERTIFICATE", 1));
    OwnInput twice = own(STORED_ID, "B", part("CERTIFICATE", 1));
    assertThat(errors(print("single", List.of(), once, twice)))
        .containsExactly(error("print.own[1].id", "NOT_ALLOWED"));
  }

  /** Unchecked input never appears in a text, for example in a log. */
  @Test
  @DisplayName("Eingabe und gespeicherte Profile ohne Namen im Text")
  void redacted() {
    OwnInput input = own(null, "Geheim", part("CERTIFICATE", 1));
    assertThat(input.toString()).doesNotContain("Geheim");
    assertThat(print("single", List.of(), input).toString()).doesNotContain("Geheim");
    assertThat(new OwnProfile("id", "Geheim", false, List.of()).toString())
        .doesNotContain("Geheim");
  }

  /**
   * Validates a list for printing next to an empty list for PDF.
   *
   * @param print the list
   * @return the checked profiles
   */
  private static OutputProfileSettings validate(ListInput print) {
    return OutputProfilesValidation.validate(new OutputProfilesInput(0L, print, PDF), stored());
  }

  /**
   * The field errors of a list for printing.
   *
   * @param print the list
   * @return the errors
   */
  private static List<FieldError> errors(ListInput print) {
    return errors(new OutputProfilesInput(0L, print, PDF));
  }

  /**
   * The field errors of an input.
   *
   * @param input the input
   * @return the errors
   */
  private static List<FieldError> errors(OutputProfilesInput input) {
    return catchThrowableOfType(
            ValidationFailedException.class,
            () -> OutputProfilesValidation.validate(input, stored()))
        .errors();
  }

  /**
   * Stored profiles with one own profile for printing.
   *
   * @return the stored profiles
   */
  private static OutputProfileSettings stored() {
    OwnProfile own =
        new OwnProfile(
            STORED_ID, "Alt", false, List.of(new OutputPart(OutputDocument.CERTIFICATE, 1)));
    return new OutputProfileSettings(
        1,
        new ProfileList("complete", List.of(), List.of(own)),
        new ProfileList("certificate-and-contents", List.of(), List.of()));
  }

  /**
   * A list for printing.
   *
   * @param favourite the favourite
   * @param blankPages given profiles with blank pages
   * @param own the own profiles
   * @return the list
   */
  private static ListInput print(String favourite, List<String> blankPages, OwnInput... own) {
    return new ListInput(favourite, blankPages, List.of(own));
  }

  /**
   * An own profile without blank pages.
   *
   * @param id the ID, or {@code null}
   * @param name the name
   * @param parts the entries
   * @return the profile
   */
  private static OwnInput own(@Nullable String id, String name, PartInput... parts) {
    return new OwnInput(id, name, false, Arrays.asList(parts));
  }

  /**
   * An entry.
   *
   * @param document the document
   * @param copies the copies
   * @return the entry
   */
  private static PartInput part(String document, int copies) {
    return new PartInput(document, copies);
  }

  /**
   * A field error.
   *
   * @param field the field
   * @param code the code
   * @return the error
   */
  private static FieldError error(String field, String code) {
    return new FieldError(field, code);
  }
}

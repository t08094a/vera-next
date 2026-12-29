package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.mandate.internal.SignedDocuments.Details;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What belongs to a signed document (044 tasks.md T003; spec FR-001 to FR-003, FR-011, FR-034,
 * FR-040).
 */
class SignedDocumentRulesTest {

  private static final List<Integer> CLOSED = List.of(2, 1);

  /**
   * The errors of an input.
   *
   * @param kind the kind
   * @param version the version, or null
   * @param label the label, or null
   * @return field and code of each error
   */
  private static List<String> errors(
      SignedDocumentKind kind, @Nullable Integer version, @Nullable String label) {
    ValidationFailedException failure =
        catchThrowableOfType(
            ValidationFailedException.class,
            () ->
                SignedDocumentRules.checkedLabel(new Details(kind, version, label, false), CLOSED));
    return failure.errors().stream().map((FieldError e) -> e.field() + ":" + e.code()).toList();
  }

  /** The certificate needs a closed version, all others may have one. */
  @Test
  @DisplayName("Version: beim Versicherungsschein Pflicht, sonst freiwillig, immer abgeschlossen")
  void version() {
    assertThat(errors(SignedDocumentKind.CERTIFICATE, null, null))
        .containsExactly("versionNumber:REQUIRED");
    for (Integer unknown : List.of(3, 0, -1)) {
      assertThat(errors(SignedDocumentKind.CERTIFICATE, unknown, null))
          .containsExactly("versionNumber:UNKNOWN");
      assertThat(errors(SignedDocumentKind.RECEIPT, unknown, null))
          .containsExactly("versionNumber:UNKNOWN");
    }
    assertThat(
            SignedDocumentRules.checkedLabel(
                new Details(SignedDocumentKind.CERTIFICATE, 2, null, false), CLOSED))
        .isNull();
    assertThat(
            SignedDocumentRules.checkedLabel(
                new Details(SignedDocumentKind.SEPA_MANDATE, null, " ", false), CLOSED))
        .isNull();
  }

  /** Only other documents have a label, of 1 to 100 characters of one line. */
  @Test
  @DisplayName(
      "Bezeichnung: nur bei Sonstiges, 1 bis 100 Zeichen, eine Zeile, alle Fehler zugleich")
  void label() {
    assertThat(errors(SignedDocumentKind.OTHER, null, null)).containsExactly("label:REQUIRED");
    assertThat(errors(SignedDocumentKind.OTHER, null, " \t ")).containsExactly("label:REQUIRED");
    assertThat(errors(SignedDocumentKind.OTHER, null, "ä".repeat(101)))
        .containsExactly("label:LENGTH");
    for (String broken : List.of("a\nb", "a\u0000b", "a\u202Eb")) {
      assertThat(errors(SignedDocumentKind.OTHER, null, broken))
          .containsExactly("label:INVALID_CHARACTERS");
    }
    assertThat(errors(SignedDocumentKind.RECEIPT, null, "x")).containsExactly("label:NOT_ALLOWED");
    assertThat(errors(SignedDocumentKind.CERTIFICATE, null, "x"))
        .containsExactly("versionNumber:REQUIRED", "label:NOT_ALLOWED");
    String longest = "ä".repeat(100);
    assertThat(
            SignedDocumentRules.checkedLabel(
                new Details(SignedDocumentKind.OTHER, 1, " " + longest + " ", false), CLOSED))
        .isEqualTo(longest);
  }

  /** The kinds removed at the reduction, decided on 2026-12-29. */
  @Test
  @DisplayName("Aufbewahrung je Art: Versicherungsschein und SEPA-Mandat bleiben bei der Kürzung")
  void retention() {
    assertThat(SignedDocumentKind.removedAtReduction())
        .containsExactly(
            SignedDocumentKind.RECEIPT,
            SignedDocumentKind.CONSULTATION_RECORD,
            SignedDocumentKind.OTHER);
  }

  /** The label never appears in file name, log or text. */
  @Test
  @DisplayName("Dateiname, Protokollwert und Textdarstellung ohne Bezeichnung")
  void names() {
    SignedDocument document =
        new SignedDocument(
            "a".repeat(22),
            SignedDocumentKind.OTHER,
            2,
            "Geheim",
            LetterReference.MediaType.JPEG,
            1,
            Instant.EPOCH,
            false);

    assertThat(document.fileName(10042)).isEqualTo("Dokument-10042-V2.jpg");
    assertThat(document.logValue()).isEqualTo("OTHER V2 " + "a".repeat(22));
    assertThat(document.toString()).doesNotContain("Geheim");
    assertThat(new Details(SignedDocumentKind.OTHER, 2, "Geheim", false).toString())
        .doesNotContain("Geheim");
    SignedDocument plain =
        new SignedDocument(
            "b".repeat(22),
            SignedDocumentKind.RECEIPT,
            null,
            null,
            LetterReference.MediaType.PDF,
            1,
            Instant.EPOCH,
            false);
    assertThat(plain.fileName(10042)).isEqualTo("Empfangsbestaetigung-10042.pdf");
    assertThat(plain.logValue()).isEqualTo("RECEIPT " + "b".repeat(22));
  }
}

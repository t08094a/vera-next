package de.vera.next.mandate.internal.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks of a search (026 FR-005, FR-007; data-model.md: SearchRequest; tasks.md T009). */
class SearchRequestTest {

  private static final String MANDATE = "M".repeat(22);

  /**
   * Expects one field error.
   *
   * @param query the term
   * @param code the code
   */
  private static void refused(String query, String code) {
    assertThatThrownBy(() -> SearchRequest.of(query, null, null, null, null))
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            e -> assertThat(e.errors()).containsExactly(new FieldError("query", code)));
  }

  /** 2 to 100 characters without outer spaces are allowed. */
  @Test
  @DisplayName("Länge 2 bis 100 ohne äußere Leerzeichen")
  void length() {
    assertThat(SearchRequest.of("  ab  ", null, null, null, null).query()).isEqualTo("ab");
    assertThat(SearchRequest.of("a".repeat(100), null, null, null, null).query()).hasSize(100);
    refused("a", "TOO_SHORT");
    refused("  a  ", "TOO_SHORT");
    refused("a".repeat(101), "TOO_LONG");
    refused("a".repeat(60_000), "TOO_LONG");
    refused(null, "REQUIRED");
    refused("   ", "REQUIRED");
  }

  /**
   * Terms without letter or digit and control characters are refused.
   *
   * @param query the term
   */
  @ParameterizedTest
  @ValueSource(
      strings = {"--", "- / .", "%%", "ab\u0000c", "ab\nc", "ab\tc", "ab\u202Ec", "ab\u200Bc"})
  @DisplayName("ohne Buchstaben und Ziffern oder mit Steuerzeichen abgewiesen")
  void characters(String query) {
    refused(query, "INVALID_CHARACTERS");
  }

  /** The options must fit the area of the search (FR-007). */
  @Test
  @DisplayName("Version nur mit Mandat, archivierte nur ohne Mandat")
  void combinations() {
    assertThatThrownBy(() -> SearchRequest.of("ab", null, 1, null, null))
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            e ->
                assertThat(e.errors())
                    .containsExactly(new FieldError("versionNumber", "NOT_ALLOWED")));
    assertThatThrownBy(() -> SearchRequest.of("ab", MANDATE, null, true, null))
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            e ->
                assertThat(e.errors())
                    .containsExactly(new FieldError("includeArchived", "NOT_ALLOWED")));
    assertThat(SearchRequest.of("ab", MANDATE, 2, false, true).includeEarlierVersions()).isTrue();
  }

  /**
   * A malformed mandate ID is treated like an unknown mandate later, not as a field error.
   *
   * @param mandateId the ID
   */
  @ParameterizedTest
  @CsvSource({"kurz", "../../etc/passwd", "'{$ne:null}'"})
  @DisplayName("falsch geformte Mandatskennung ist kein Feldfehler")
  void malformedMandate(String mandateId) {
    assertThat(SearchRequest.of("ab", mandateId, null, null, null).mandateId())
        .isEqualTo(mandateId);
  }

  /** Neither the search nor its refusal shows the term (FR-016). */
  @Test
  @DisplayName("toString und Fehler ohne Suchbegriff")
  void hidesTerm() {
    assertThat(SearchRequest.of("geheim", null, null, null, null).toString())
        .doesNotContain("geheim");
    assertThatThrownBy(() -> SearchRequest.of("geheim\u0000", null, null, null, null))
        .hasMessageNotContaining("geheim");
  }
}

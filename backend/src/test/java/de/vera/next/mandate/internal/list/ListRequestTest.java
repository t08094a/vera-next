package de.vera.next.mandate.internal.list;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.ListedStatus;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks of a request for the list (028 FR-003; data-model.md: MandateListRequest; T021). */
class ListRequestTest {

  /**
   * A request with a term only.
   *
   * @param query the term
   * @return the unchecked request
   */
  private static ListRequest.Input term(@Nullable String query) {
    return new ListRequest.Input(query, null, null, null, null, null);
  }

  /**
   * A request with page and size only.
   *
   * @param page the page
   * @param size the size
   * @return the unchecked request
   */
  private static ListRequest.Input page(@Nullable Integer page, @Nullable Integer size) {
    return new ListRequest.Input(null, null, null, null, page, size);
  }

  /**
   * Expects field errors.
   *
   * @param input the unchecked request
   * @param errors the errors
   */
  private static void refused(ListRequest.Input input, FieldError... errors) {
    assertThatThrownBy(() -> ListRequest.of(input))
        .isInstanceOfSatisfying(
            ValidationFailedException.class, e -> assertThat(e.errors()).containsExactly(errors));
  }

  /** 2 to 100 characters without outer spaces are allowed. */
  @Test
  @DisplayName("Begriff: 2 bis 100 Zeichen ohne äußere Leerzeichen")
  void length() {
    assertThat(ListRequest.of(term("  ab  ")).query()).isEqualTo("ab");
    assertThat(ListRequest.of(term("a".repeat(100))).query()).hasSize(100);
    refused(term("a"), new FieldError("query", "TOO_SHORT"));
    refused(term("  a  "), new FieldError("query", "TOO_SHORT"));
    refused(term(""), new FieldError("query", "TOO_SHORT"));
    refused(term("a".repeat(101)), new FieldError("query", "TOO_LONG"));
  }

  /**
   * Terms without letter or digit and control characters are refused.
   *
   * @param query the term
   */
  @ParameterizedTest
  @ValueSource(strings = {"--", "- / .", "%%", "ab\u0000c", "ab\nc", "ab\u202Ec", "ab\u200Bc"})
  @DisplayName("Begriff: nur Satzzeichen oder Steuerzeichen abgewiesen")
  void characters(String query) {
    refused(term(query), new FieldError("query", "INVALID_CHARACTERS"));
  }

  /** Missing values give the default list. */
  @Test
  @DisplayName("fehlende Angaben ergeben die Voreinstellung")
  void defaults() {
    ListRequest request = ListRequest.of(term(null));

    assertThat(request.query()).isNull();
    assertThat(request.status()).isEqualTo(ListedStatus.RUNNING);
    assertThat(request.sort()).isEqualTo(ListSort.MANDATE_NUMBER);
    assertThat(request.direction()).isEqualTo(ListDirection.ASC);
    assertThat(request.page()).isZero();
    assertThat(request.size()).isEqualTo(50);
  }

  /** Given values are kept. */
  @Test
  @DisplayName("gesetzte Angaben bleiben erhalten")
  void values() {
    ListRequest request =
        ListRequest.of(
            new ListRequest.Input(
                "huber", ListedStatus.ALL, ListSort.CITY, ListDirection.DESC, 3, 20));

    assertThat(request)
        .isEqualTo(
            new ListRequest("huber", ListedStatus.ALL, ListSort.CITY, ListDirection.DESC, 3, 20));
  }

  /** Limits of page and size; all errors are named at once. */
  @Test
  @DisplayName("Seite 0 bis 100.000, Größe 1 bis 100")
  void pageLimits() {
    assertThat(ListRequest.of(page(100_000, 100)).page()).isEqualTo(100_000);
    assertThat(ListRequest.of(page(0, 1)).size()).isEqualTo(1);
    refused(page(-1, null), new FieldError("page", "OUT_OF_RANGE"));
    refused(page(100_001, null), new FieldError("page", "OUT_OF_RANGE"));
    refused(page(null, 0), new FieldError("size", "OUT_OF_RANGE"));
    refused(page(null, 101), new FieldError("size", "OUT_OF_RANGE"));
    refused(
        new ListRequest.Input("a", null, null, null, -1, 0),
        new FieldError("query", "TOO_SHORT"),
        new FieldError("page", "OUT_OF_RANGE"),
        new FieldError("size", "OUT_OF_RANGE"));
  }

  /** The term never reaches a log (FR-017). */
  @Test
  @DisplayName("toString ohne Begriff")
  void redacted() {
    ListRequest.Input input = term("Geheimwort");

    assertThat(input.toString()).doesNotContain("Geheimwort");
    assertThat(ListRequest.of(input).toString()).doesNotContain("Geheimwort");
  }
}

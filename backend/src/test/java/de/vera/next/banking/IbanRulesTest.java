package de.vera.next.banking;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * IBAN rules per SEPA country (007 FR-001 to FR-003, research R1, R2). The cases are shared with
 * the frontend test {@code ibanRules.test.ts}, so both sides judge alike (FR-002, SC-001).
 */
class IbanRulesTest {

  /** Shared cases of server and form. */
  private static final String CASES = "/iban/cases.json";

  private final IbanRules rules = IbanRules.sepa();

  /**
   * Reads the shared cases.
   *
   * @return iban, expected code or null, note
   * @throws IOException if the file cannot be read
   */
  static Stream<Arguments> sharedCases() throws IOException {
    try (InputStream stream = IbanRulesTest.class.getResourceAsStream(CASES)) {
      JsonNode root = JsonMapper.builder().build().readTree(stream);
      List<Arguments> cases = new ArrayList<>();
      for (JsonNode node : root.get("cases")) {
        JsonNode expected = node.get("expected");
        cases.add(
            Arguments.of(
                node.get("iban").asString(),
                expected.isNull() ? null : expected.asString(),
                node.get("note").asString()));
      }
      return cases.stream();
    }
  }

  /**
   * Every shared case gives the expected result.
   *
   * @param iban the IBAN of the case
   * @param expected the expected code, or null if valid
   * @param note what the case shows
   */
  @ParameterizedTest(name = "{2}")
  @MethodSource("sharedCases")
  @DisplayName("gemeinsame Testfälle von Server und Formular")
  void judgesLikeTheForm(String iban, @Nullable String expected, String note) {
    Optional<IbanViolation> violation = rules.check(iban);

    if (expected == null) {
      assertThat(violation).as(note).isEmpty();
    } else {
      assertThat(violation).as(note).contains(IbanViolation.valueOf(expected));
    }
  }

  /** The table covers exactly the 42 IBAN country codes of the SEPA schemes. */
  @Test
  @DisplayName("genau die Ländercodes des SEPA-Raums")
  void coversTheSepaCountries() {
    assertThat(rules.countries())
        .containsExactlyInAnyOrder(
            "AD", "AL", "AT", "BE", "BG", "CH", "CY", "CZ", "DE", "DK", "EE", "ES", "FI", "FR",
            "GB", "GI", "GR", "HR", "HU", "IE", "IS", "IT", "LI", "LT", "LU", "LV", "MC", "MD",
            "ME", "MK", "MT", "NL", "NO", "PL", "PT", "RO", "RS", "SE", "SI", "SK", "SM", "VA");
  }

  /** The expected length of a country is published for messages of the form. */
  @Test
  @DisplayName("Länge je Land ist abfragbar")
  void tellsTheLength() {
    assertThat(rules.lengthOf("DE")).hasValue(22);
    assertThat(rules.lengthOf("MT")).hasValue(31);
    assertThat(rules.lengthOf("US")).isEmpty();
  }
}

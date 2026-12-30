package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.shared.ValidationFailedException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Signing and checking of the check codes (047 FR-002 to FR-004, FR-018, FR-020; plan T-P1). */
class CheckCodesTest {

  /** 32 random-looking bytes in Base64; only a test value. */
  private static final String KEY = "q83vEjRWeJCrze8SNFZ4kKvN7xI0VniQq83vEjRWeJA=";

  /** Another key of 256 bits, all ones. */
  private static final String OTHER_KEY =
      Base64.getEncoder()
          .encodeToString("1".repeat(32).getBytes(java.nio.charset.StandardCharsets.US_ASCII));

  private static final String ORIGIN = "https://vera.example.org";

  /** Calculated with Python: HMAC-SHA-256 of the text in data-model.md, first 16 bytes. */
  private static final String EXPECTED = "10042.3.8D7B939A1BBE3AAEE08B822D64D4E576";

  private static final CheckCodes.SignedValues VALUES =
      new CheckCodes.SignedValues(
          10042,
          3,
          new BigDecimal("183200.00"),
          12,
          LocalDate.of(2026, 12, 22),
          Instant.parse("2026-12-22T09:15:00.123Z"));

  private final CheckCodes codes = new CheckCodes(KEY, "", ORIGIN);

  /** The link holds only number, version and signature, behind the fragment sign. */
  @Test
  @DisplayName("Verweis: Adresse der Prüfseite, dahinter nur Mandatsnummer, Version und Signatur")
  void link() {
    assertThat(codes.link(VALUES)).isEqualTo("https://vera.example.org/pruefung#" + EXPECTED);
    assertThat(new CheckCodes(KEY, "", ORIGIN + "/").link(VALUES))
        .isEqualTo("https://vera.example.org/pruefung#" + EXPECTED);
  }

  /** The code of a version matches it, in upper and lower case. */
  @Test
  @DisplayName("passt zur Version, auch in Kleinbuchstaben")
  void matches() {
    assertThat(codes.matches(codes.parse(EXPECTED), VALUES)).isTrue();
    assertThat(codes.matches(codes.parse(EXPECTED.toLowerCase(Locale.ROOT)), VALUES)).isTrue();
    assertThat(codes.parse(EXPECTED).mandateNumber()).isEqualTo(10042);
    assertThat(codes.parse(EXPECTED).versionNumber()).isEqualTo(3);
  }

  /** The signature covers every value (SC-004). */
  @Test
  @DisplayName("jede Veränderung an Nummer, Version, Summe, Anzahl, Datum oder Abschluss fällt auf")
  void tampered() {
    CheckCodes.CheckCode code = codes.parse(EXPECTED);
    List<CheckCodes.SignedValues> others =
        List.of(
            values(10043, 3, "183200.00", 12, VALUES.validFrom(), VALUES.closedAt()),
            values(10042, 4, "183200.00", 12, VALUES.validFrom(), VALUES.closedAt()),
            values(10042, 3, "183250.00", 12, VALUES.validFrom(), VALUES.closedAt()),
            values(10042, 3, "183200.00", 13, VALUES.validFrom(), VALUES.closedAt()),
            values(10042, 3, "183200.00", 12, VALUES.validFrom().plusDays(1), VALUES.closedAt()),
            values(10042, 3, "183200.00", 12, VALUES.validFrom(), VALUES.closedAt().plusMillis(1)));
    for (CheckCodes.SignedValues other : others) {
      assertThat(codes.matches(code, other)).as(other.toString()).isFalse();
    }
    String changed = EXPECTED.substring(0, EXPECTED.length() - 1) + "7";
    assertThat(codes.matches(codes.parse(changed), VALUES)).isFalse();
  }

  /** The database keeps milliseconds, and the scale of a sum is no part of its value. */
  @Test
  @DisplayName("Mikrosekunden und Nachkommastellen ändern den Code nicht")
  void storedPrecision() {
    CheckCodes.SignedValues beforeStorage =
        values(
            10042,
            3,
            "183200",
            12,
            VALUES.validFrom(),
            Instant.parse("2026-12-22T09:15:00.123456Z"));

    assertThat(codes.matches(codes.parse(EXPECTED), beforeStorage)).isTrue();
  }

  /** Former keys still check, but only the current one signs (research R4, plan T-P14). */
  @Test
  @DisplayName("frühere Schlüssel prüfen weiter, signiert wird mit dem aktuellen")
  void previousKeys() {
    CheckCodes afterChange = new CheckCodes(OTHER_KEY, " " + KEY + " , ", ORIGIN);

    assertThat(afterChange.matches(afterChange.parse(EXPECTED), VALUES)).isTrue();
    assertThat(afterChange.link(VALUES)).doesNotContain(EXPECTED);
    CheckCodes withoutFormer = new CheckCodes(OTHER_KEY, "", ORIGIN);
    assertThat(withoutFormer.matches(withoutFormer.parse(EXPECTED), VALUES)).isFalse();
  }

  /**
   * Malformed codes are refused at the field, without quoting them.
   *
   * @param code the malformed code
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "10042.3",
        "010042.3.8D7B939A1BBE3AAEE08B822D64D4E576",
        "0.3.8D7B939A1BBE3AAEE08B822D64D4E576",
        "10042.0.8D7B939A1BBE3AAEE08B822D64D4E576",
        "1234567890.3.8D7B939A1BBE3AAEE08B822D64D4E576",
        "10042.123456.8D7B939A1BBE3AAEE08B822D64D4E576",
        "10042.3.8D7B939A1BBE3AAEE08B822D64D4E57",
        "10042.3.8D7B939A1BBE3AAEE08B822D64D4E5760",
        "10042.3.8D7B939A1BBE3AAEE08B822D64D4E57G",
        " 10042.3.8D7B939A1BBE3AAEE08B822D64D4E576",
        "10042.3.8D7B939A1BBE3AAEE08B822D64D4E576\n",
        "https://vera.example.org/pruefung#10042.3.8D7B939A1BBE3AAEE08B822D64D4E576",
        "١٠٠٤٢.3.8D7B939A1BBE3AAEE08B822D64D4E576"
      })
  @DisplayName("falsch geformte Codes: Feldfehler INVALID_FORMAT")
  void malformed(String code) {
    assertThatThrownBy(() -> codes.parse(code))
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            failure ->
                assertThat(failure.errors())
                    .containsExactly(
                        new ValidationFailedException.FieldError("code", "INVALID_FORMAT")));
  }

  /** Missing, short and malformed keys stop the start without being named (plan T-P2). */
  @Test
  @DisplayName("Schlüssel: Pflicht, mindestens 256 Bit, nie in Fehler oder Text")
  void keys() {
    String shortKey = Base64.getEncoder().encodeToString(new byte[31]);
    for (String wrong : List.of("", shortKey, "kein-base64-%%%")) {
      assertThatThrownBy(() -> new CheckCodes(wrong, "", ORIGIN))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("VERA_CHECK_CODE_KEY")
          .satisfies(failure -> {
            if (!wrong.isEmpty()) {
              assertThat(failure).hasMessageNotContaining(wrong);
            }
          });
    }
    assertThatThrownBy(() -> new CheckCodes(KEY, KEY + "," + shortKey, ORIGIN))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("VERA_CHECK_CODE_PREVIOUS_KEYS")
        .hasMessageNotContaining(shortKey);
    assertThat(codes.toString()).doesNotContain(KEY);
    assertThat(codes.parse(EXPECTED).toString()).doesNotContain("8D7B");
  }

  /**
   * Signed values.
   *
   * @param mandateNumber the mandate number
   * @param version the version
   * @param total the total
   * @param positions the number of positions
   * @param validFrom from when it applies
   * @param closedAt when it was closed
   * @return the values
   */
  private static CheckCodes.SignedValues values(
      int mandateNumber,
      int version,
      String total,
      int positions,
      LocalDate validFrom,
      Instant closedAt) {
    return new CheckCodes.SignedValues(
        mandateNumber, version, new BigDecimal(total), positions, validFrom, closedAt);
  }
}

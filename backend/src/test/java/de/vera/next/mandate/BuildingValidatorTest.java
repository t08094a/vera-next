package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.BuildingInput;
import de.vera.next.shared.ValidationFailedException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Checks of a building (spec 016 FR-006; data-model.md: Building; tasks.md T034). */
class BuildingValidatorTest {

  private final PositionValidator validator =
      new PositionValidator(Clock.fixed(Instant.parse("2026-12-18T12:00:00Z"), ZoneOffset.UTC));

  /**
   * The errors of an input.
   *
   * @param input the input
   * @return the errors as {@code field:code}
   */
  private String errors(BuildingInput input) {
    try {
      validator.validateBuilding(input);
      return "";
    } catch (ValidationFailedException e) {
      return e.errors().stream()
          .map(error -> error.field() + ":" + error.code())
          .reduce("", (x, y) -> x + y + ";");
    }
  }

  /** A valid name is accepted and trimmed; 100 characters are allowed. */
  @Test
  @DisplayName("Gültige Bezeichnung wird angenommen und getrimmt, 100 Zeichen erlaubt")
  void valid() {
    assertThat(validator.validateBuilding(new BuildingInput("  Altenteil Oma  ")))
        .isEqualTo("Altenteil Oma");
    assertThat(validator.validateBuilding(new BuildingInput("x".repeat(100)))).hasSize(100);
  }

  /** Missing, too long and invalid names are rejected, including script and control characters. */
  @Test
  @DisplayName("Bezeichnung fehlt, zu lang, Steuer- oder Skriptzeichen: abgelehnt")
  void rejected() {
    assertThat(errors(new BuildingInput(null))).isEqualTo("name:REQUIRED;");
    assertThat(errors(new BuildingInput("   "))).isEqualTo("name:REQUIRED;");
    assertThat(errors(new BuildingInput("x".repeat(101)))).isEqualTo("name:LENGTH;");
    assertThat(errors(new BuildingInput("Haus\u0007"))).isEqualTo("name:INVALID_CHARACTERS;");
    assertThat(errors(new BuildingInput("Haus\u202Ezyx"))).isEqualTo("name:INVALID_CHARACTERS;");
  }
}

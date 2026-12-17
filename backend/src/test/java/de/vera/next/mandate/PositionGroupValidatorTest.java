package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.GroupDraft;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.PositionGroupInput;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Checks of a position group (spec 015 FR-001, FR-002; research R6; tasks.md T006, T017). */
class PositionGroupValidatorTest {

  private final PositionValidator validator =
      new PositionValidator(Clock.fixed(Instant.parse("2026-12-17T12:00:00Z"), ZoneOffset.UTC));

  /**
   * The errors of an input.
   *
   * @param input the input
   * @return the errors as {@code field:code}
   */
  private String errors(PositionGroupInput input) {
    try {
      validator.validateGroup(input);
      return "";
    } catch (ValidationFailedException e) {
      return e.errors().stream().map(FieldError::toString).reduce("", (x, y) -> x + y + ";");
    }
  }

  /** A valid room is accepted and trimmed. */
  @Test
  @DisplayName("Gültiger Raum wird angenommen und getrimmt")
  void validRoom() {
    GroupDraft draft =
        validator.validateGroup(
            new PositionGroupInput("householdContents", "KITCHEN", "  Küche  ", "3"));
    assertThat(draft.name()).isEqualTo("Küche");
    assertThat(draft.kind()).isEqualTo(GroupKind.KITCHEN);
    assertThat(draft.sortOrder()).isEqualTo(3);
  }

  /** Kinds per sum (research R2). */
  @Test
  @DisplayName("Arten je Summe: Räume unter 4, Ställe unter 2a, Gruppe überall mit Positionen")
  void kindsPerSum() {
    assertThat(GroupKind.CATTLE_STABLE.allowedFor("deadStock")).isTrue();
    assertThat(GroupKind.CATTLE_STABLE.allowedFor("householdContents")).isFalse();
    assertThat(GroupKind.BEDROOM.allowedFor("householdContents")).isTrue();
    assertThat(GroupKind.BEDROOM.allowedFor("deadStock")).isFalse();
    for (String sum :
        new String[] {
          "harvestValue",
          "deadStock",
          "deadStockCommercial",
          "deadStockSingleItems",
          "livestock",
          "householdContents"
        }) {
      assertThat(GroupKind.GENERAL.allowedFor(sum)).as(sum).isTrue();
    }
    assertThat(GroupKind.GENERAL.allowedFor("fireBrigadeCosts")).isFalse();
    assertThat(errors(new PositionGroupInput("deadStock", "BEDROOM", "Kammer", null)))
        .contains("KIND_NOT_ALLOWED");
  }

  /** Single values and unknown values are rejected. */
  @Test
  @DisplayName("Einzelwerte, unbekannte Werte und fehlende Angaben werden abgelehnt")
  void rejected() {
    assertThat(errors(new PositionGroupInput("clearanceAndSalvageCosts", "GENERAL", "X", null)))
        .contains("GROUPS_NOT_ALLOWED");
    assertThat(errors(new PositionGroupInput("nothing", "GENERAL", "X", null)))
        .contains("insuredSum")
        .contains("FORMAT");
    assertThat(errors(new PositionGroupInput("deadStock", "CASTLE", "X", null)))
        .contains("kind")
        .contains("FORMAT");
    assertThat(errors(new PositionGroupInput("deadStock", null, " ", null)))
        .contains("kind")
        .contains("name")
        .contains("REQUIRED");
    assertThat(errors(new PositionGroupInput("deadStock", "GENERAL", "x".repeat(101), null)))
        .contains("LENGTH");
    assertThat(errors(new PositionGroupInput("deadStock", "GENERAL", "Raum\u0007", null)))
        .contains("INVALID_CHARACTERS");
    assertThat(errors(new PositionGroupInput("deadStock", "GENERAL", "A", "10000")))
        .contains("sortOrder")
        .contains("RANGE");
    assertThat(
            validator
                .validateGroup(
                    new PositionGroupInput("deadStock", "GENERAL", "x".repeat(100), null))
                .name())
        .hasSize(100);
  }

  /** The group of a position must look like an ID. */
  @Test
  @DisplayName("Gruppen-ID einer Position muss wie eine ID aussehen")
  void groupIdFormat() {
    PositionInput input =
        new PositionInput(
            "GENERAL",
            "deadStock",
            "Tisch",
            "10",
            "1",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            "../../etc");
    assertThatThrownBy(() -> validator.validate(input))
        .isInstanceOf(ValidationFailedException.class)
        .hasMessageContaining("groupId");
  }
}

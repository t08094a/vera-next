package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.GroupDraft;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.HouseholdOrderInput;
import de.vera.next.mandate.internal.web.PositionGroupInput;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.shared.ValidationFailedException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Checks of a position group (spec 015 FR-001, FR-002; research R6; tasks.md T006, T017) and of the
 * order of the household contents (spec 016 FR-006b, FR-007; tasks.md T022).
 */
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
      return e.errors().stream()
          .map(error -> error.field() + ":" + error.code())
          .reduce("", (x, y) -> x + y + ";");
    }
  }

  /** ID of a building in the tests. */
  private static final String BUILDING = "B".repeat(22);

  /** A valid room is accepted and trimmed; it names its building (016 FR-005). */
  @Test
  @DisplayName("Gültiger Raum wird angenommen und getrimmt, mit Gebäude")
  void validRoom() {
    GroupDraft draft =
        validator.validateGroup(
            new PositionGroupInput("householdContents", "KITCHEN", "  Küche  ", null, BUILDING));
    assertThat(draft.name()).isEqualTo("Küche");
    assertThat(draft.kind()).isEqualTo(GroupKind.KITCHEN);
    assertThat(draft.sortOrder()).isNull();
    assertThat(draft.buildingId()).isEqualTo(BUILDING);
  }

  /** The building of a group: required under 4, not allowed elsewhere, an ID (016 FR-007). */
  @Test
  @DisplayName("Gebäude: Pflicht unter 4, sonst nicht erlaubt, Format einer ID")
  void building() {
    assertThat(errors(new PositionGroupInput("householdContents", "KITCHEN", "Küche", null, null)))
        .contains("buildingId:REQUIRED");
    assertThat(errors(new PositionGroupInput("deadStock", "GENERAL", "Halle", null, BUILDING)))
        .contains("buildingId:NOT_ALLOWED");
    assertThat(
            errors(new PositionGroupInput("householdContents", "KITCHEN", "Küche", null, "../x")))
        .contains("buildingId:FORMAT");
    assertThat(errors(new PositionGroupInput("deadStock", "GENERAL", "Halle", "3", null)))
        .isEmpty();
  }

  /** Under 4 the order is by drag and drop, so rooms have no sort order (016 FR-006b). */
  @Test
  @DisplayName("Sortierreihenfolge unter 4 nicht erlaubt")
  void noSortOrderUnderHousehold() {
    assertThat(
            errors(new PositionGroupInput("householdContents", "KITCHEN", "Küche", "3", BUILDING)))
        .contains("sortOrder:NOT_ALLOWED");
  }

  /** The new order of the household contents: buildings and IDs as IDs, limits (016 R13). */
  @Test
  @DisplayName("Reihenfolge im Hausrat: Gebäude 1 bis 20, Räume je Gebäude bis 50, IDs geprüft")
  void householdOrder() {
    HouseholdOrderInput valid =
        new HouseholdOrderInput(
            List.of(new HouseholdOrderInput.BuildingRooms(BUILDING, List.of("K".repeat(22)))));
    assertThat(validator.validateHouseholdOrder(valid).buildings()).hasSize(1);

    assertThat(orderErrors(new HouseholdOrderInput(null))).contains("buildings:REQUIRED");
    assertThat(orderErrors(new HouseholdOrderInput(List.of()))).contains("buildings:REQUIRED");
    List<HouseholdOrderInput.BuildingRooms> many = new ArrayList<>();
    for (int i = 0; i < 21; i++) {
      many.add(new HouseholdOrderInput.BuildingRooms(BUILDING, List.of()));
    }
    assertThat(orderErrors(new HouseholdOrderInput(many))).contains("buildings:TOO_MANY");
    assertThat(
            orderErrors(
                new HouseholdOrderInput(
                    List.of(new HouseholdOrderInput.BuildingRooms("<script>", List.of())))))
        .contains("buildingId:FORMAT");
    assertThat(
            orderErrors(
                new HouseholdOrderInput(
                    List.of(new HouseholdOrderInput.BuildingRooms(BUILDING, null)))))
        .contains("roomIds:REQUIRED");
    assertThat(
            orderErrors(
                new HouseholdOrderInput(
                    List.of(
                        new HouseholdOrderInput.BuildingRooms(BUILDING, List.of("x' OR 1=1"))))))
        .contains("roomIds:FORMAT");
    List<String> rooms = new ArrayList<>();
    for (int i = 0; i < 51; i++) {
      rooms.add("K".repeat(22));
    }
    assertThat(
            orderErrors(
                new HouseholdOrderInput(
                    List.of(new HouseholdOrderInput.BuildingRooms(BUILDING, rooms)))))
        .contains("roomIds:TOO_MANY");
  }

  /**
   * The errors of an order.
   *
   * @param input the input
   * @return the errors as {@code field:code}
   */
  private String orderErrors(HouseholdOrderInput input) {
    try {
      validator.validateHouseholdOrder(input);
      return "";
    } catch (ValidationFailedException e) {
      return e.errors().stream()
          .map(error -> error.field() + ":" + error.code())
          .reduce("", (x, y) -> x + y + ";");
    }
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

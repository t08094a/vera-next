package de.vera.next.mandate.internal.search;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.SingleItemDetails;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.search.PositionMatcher.Match;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The search and the filter of the list of positions follow the same rules (029 FR-002, SC-003,
 * research R2). {@value #CASES} holds the cases; the frontend applies the same file to its own
 * comparison (positionMatch.test.ts).
 */
class SearchCasesTest {

  /** The shared cases (029 data-model.md: Prüffälle). */
  private static final String CASES = "/mandate/search-cases.json";

  /**
   * Reads the cases.
   *
   * @return name and case
   * @throws IOException if the resource is unreadable
   */
  static Stream<Arguments> cases() throws IOException {
    try (InputStream in =
        Objects.requireNonNull(SearchCasesTest.class.getResourceAsStream(CASES), CASES)) {
      return JsonMapper.builder()
          .build()
          .readTree(in)
          .valueStream()
          .map(entry -> Arguments.of(entry.required("name").asString(), entry))
          .toList()
          .stream();
    }
  }

  /**
   * The matcher gives the expected places, or no hit.
   *
   * @param name the name of the case
   * @param entry the case
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("cases")
  @DisplayName("gemeinsame Prüffälle von Suche und Filter")
  void sameRules(String name, JsonNode entry) {
    List<String> surroundings =
        entry.required("surroundings").valueStream().map(JsonNode::asString).toList();
    JsonNode expected = entry.required("expected");

    List<Match> found =
        new PositionMatcher(SearchText.words(entry.required("term").asString()))
            .match(position(entry.required("position")), surroundings)
            .orElse(null);

    if (expected.isNull()) {
      assertThat(found).as(name).isNull();
    } else {
      assertThat(found)
          .as(name)
          .isEqualTo(
              expected
                  .valueStream()
                  .map(place -> new Match(place.required("field").asString(), text(place, "text")))
                  .toList());
    }
  }

  /**
   * The position of a case, in the format of the API.
   *
   * @param json the position
   * @return the position
   */
  private static Position position(JsonNode json) {
    String title = json.required("title").asString();
    JsonNode vehicle = json.get("vehicle");
    if (vehicle != null) {
      return TestPositions.vehicle(
          title,
          new VehicleDetails(
              text(vehicle, "registrationPlate"),
              text(vehicle, "manufacturer"),
              text(vehicle, "model"),
              VehicleType.valueOf(vehicle.required("vehicleType").asString()),
              null,
              text(vehicle, "vin")));
    }
    JsonNode machine = json.get("machine");
    if (machine != null) {
      return TestPositions.machine(
          title,
          new MachineDetails(
              text(machine, "manufacturer"),
              text(machine, "model"),
              text(machine, "serialNumber"),
              Integer.valueOf(machine.required("yearOfManufacture").asString()),
              text(machine, "variant"),
              MachineType.valueOf(machine.required("machineType").asString())));
    }
    JsonNode item = json.get("singleItem");
    if (item != null) {
      return TestPositions.singleItem(
          title,
          new SingleItemDetails(
              false,
              false,
              null,
              null,
              null,
              text(item, "model"),
              Integer.valueOf(item.required("yearOfManufacture").asString()),
              text(item, "registrationPlate"),
              text(item, "serialNumber")));
    }
    JsonNode harvest = json.get("harvest");
    if (harvest != null) {
      return TestPositions.harvest(
          title,
          new HarvestDetails(
              CropType.valueOf(harvest.required("cropType").asString()),
              null,
              null,
              null,
              null,
              null));
    }
    return TestPositions.general(
        title, text(json, "description"), text(json, "internalNote"), text(json, "publicNote"));
  }

  /**
   * An optional text.
   *
   * @param node the object
   * @param name the field
   * @return the text, null if missing
   */
  private static @Nullable String text(JsonNode node, String name) {
    JsonNode value = node.get(name);
    return value == null || value.isNull() ? null : value.asString();
  }
}

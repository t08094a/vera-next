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
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Which positions a term finds and where (026 FR-002 to FR-004, FR-009; SC-003; data-model.md:
 * Durchsuchte Angaben; tasks.md T007).
 */
class PositionMatcherTest {

  private static final Position TRACTOR =
      TestPositions.vehicle(
          "Vario 724",
          new VehicleDetails(
              "NEA-AB 123", "Fendt", "724 S4", VehicleType.TRACTOR, null, "WAM12345678901234"));

  private static final Position COMBINE =
      TestPositions.machine(
          "Große Maschine",
          new MachineDetails(
              "Claas",
              "Lexion 770",
              "C-77.001/9",
              2015,
              "Terra Trac",
              MachineType.COMBINE_HARVESTER));

  private static final Position ITEM =
      TestPositions.singleItem(
          "Einzelstück",
          new SingleItemDetails(
              false, false, null, null, null, "Radlader L20", 1998, "NEA-XY 9", "ES 55-1"));

  /**
   * Compares a position without surroundings.
   *
   * @param term the term
   * @param position the position
   * @param surroundings names around the position
   * @return the places, if it is a hit
   */
  private static Optional<List<Match>> match(
      String term, Position position, String... surroundings) {
    return new PositionMatcher(SearchText.words(term)).match(position, List.of(surroundings));
  }

  /**
   * Every searched field with a value that occurs only there.
   *
   * @return term, position and the name of the field
   */
  static Stream<Arguments> everyField() {
    Position texts =
        TestPositions.general("Titelwort", "Beschreibwort", "Internwort", "Externwort");
    return Stream.of(
        Arguments.of("titelwort", texts, null),
        Arguments.of("beschreibwort", texts, "description"),
        Arguments.of("internwort", texts, "internalNote"),
        Arguments.of("externwort", texts, "publicNote"),
        Arguments.of("neaab123", TRACTOR, "vehicle.registrationPlate"),
        Arguments.of("wam123", TRACTOR, "vehicle.vin"),
        Arguments.of("fendt", TRACTOR, "vehicle.manufacturer"),
        Arguments.of("s4", TRACTOR, "vehicle.model"),
        Arguments.of("zugmaschine", TRACTOR, "vehicle.vehicleType"),
        Arguments.of("c77001", COMBINE, "machine.serialNumber"),
        Arguments.of("claas", COMBINE, "machine.manufacturer"),
        Arguments.of("lexion", COMBINE, "machine.model"),
        Arguments.of("terra", COMBINE, "machine.variant"),
        Arguments.of("2015", COMBINE, "machine.yearOfManufacture"),
        Arguments.of("maehdrescher", COMBINE, "machine.machineType"),
        Arguments.of("neaxy9", ITEM, "singleItem.registrationPlate"),
        Arguments.of("es551", ITEM, "singleItem.serialNumber"),
        Arguments.of("radlader", ITEM, "singleItem.model"),
        Arguments.of("1998", ITEM, "singleItem.yearOfManufacture"),
        Arguments.of(
            "aufraeumarbeiten",
            TestPositions.harvest(
                "Hof", new HarvestDetails(CropType.CLEARANCE_WORK, null, null, null, null, null)),
            "harvest.cropType"));
  }

  /**
   * Every field is searched and named (SC-003).
   *
   * @param term a value of the field
   * @param position the position
   * @param field the expected name, null for the title
   */
  @ParameterizedTest
  @MethodSource("everyField")
  @DisplayName("jede Angabe aus FR-002 wird gefunden und genannt")
  void findsEveryField(String term, Position position, String field) {
    Optional<List<Match>> found = match(term, position);

    assertThat(found).isPresent();
    if (field == null) {
      assertThat(found.get()).isEmpty();
    } else {
      assertThat(found.get()).extracting(Match::field).containsExactly(field);
    }
  }

  /**
   * Separators and case of a registration plate do not matter (FR-004).
   *
   * @param term a spelling of the plate
   */
  @ParameterizedTest
  @ValueSource(strings = {"NEA-AB 123", "NEAAB123", "nea ab 123", "nea ab123", "ab-123", "B12"})
  @DisplayName("Kennzeichen in jeder Schreibweise")
  void findsPlateInEverySpelling(String term) {
    assertThat(match(term, TRACTOR)).isPresent();
  }

  /** The words may occur in different fields; all must occur (FR-003). */
  @Test
  @DisplayName("alle Wörter, auch in verschiedenen Angaben")
  void allWords() {
    assertThat(match("traktor fendt", TRACTOR)).isPresent();
    assertThat(match("traktor claas", TRACTOR)).isEmpty();
  }

  /**
   * Surroundings narrow the result but are no hit alone (FR-003).
   *
   * @param term the term
   * @param hit whether the position is a hit
   */
  @ParameterizedTest
  @CsvSource({
    "huber traktor, true",
    "maschinenhalle fendt, true",
    "huber, false",
    "maschinenhalle, false",
    "huber maschinenhalle, false",
    "maier traktor, false"
  })
  @DisplayName("Name, Gruppe und Gebäude grenzen nur ein")
  void surroundingsOnlyNarrow(String term, boolean hit) {
    assertThat(match(term, TRACTOR, "Huber, Anna", "Maschinenhalle").isPresent()).isEqualTo(hit);
  }

  /** Name, group and building are never named as the place (FR-009). */
  @Test
  @DisplayName("Fundstellen nur aus der Position")
  void placesOnlyFromPosition() {
    assertThat(match("huber fendt", TRACTOR, "Huber, Anna").orElseThrow())
        .containsExactly(new Match("vehicle.manufacturer", "Fendt"));
  }

  /**
   * Amount, quantity and insured sum are not searched (FR-002).
   *
   * @param term a value that is no searched field
   */
  @ParameterizedTest
  @ValueSource(strings = {"4711", "deadStock", "4711,00", "TRACTOR", "PPPP"})
  @DisplayName("Betrag, Summe, Kennungen und interne Namen finden nichts")
  void otherValuesAreNotSearched(String term) {
    assertThat(match(term, TRACTOR)).isEmpty();
  }

  /** The text of the internal remark never leaves the matcher (FR-009). */
  @Test
  @DisplayName("interne Bemerkung ohne Text")
  void hidesInternalNote() {
    Position position = TestPositions.general("Pflug", null, "Rechnung fehlt", null);

    assertThat(match("rechnung", position).orElseThrow())
        .containsExactly(new Match("internalNote", null));
  }

  /** At most three places; a word in the title needs none. */
  @Test
  @DisplayName("höchstens drei Fundstellen, keine für Wörter im Titel")
  void limitsPlaces() {
    Position many =
        TestPositions.vehicle(
            "Anhänger",
            new VehicleDetails("AB 1", "AB Werk", "AB Modell", VehicleType.TRAILER, null, "AB999"));

    assertThat(match("ab", many).orElseThrow()).hasSize(PositionMatcher.MAX_MATCHES);
    assertThat(match("anhänger", many).orElseThrow()).isEmpty();
  }

  /** A long text is cut around the found word (FR-009). */
  @Test
  @DisplayName("langer Text als Ausschnitt um das Wort, höchstens 160 Zeichen")
  void cutsLongTexts() {
    String text = "Wort ".repeat(100) + "Fundwort " + "Ende ".repeat(100) + "😀".repeat(50);
    Position position = TestPositions.general("Pflug", text, null, null);

    String excerpt = match("fundwort", position).orElseThrow().getFirst().text();

    assertThat(excerpt).contains("Fundwort").startsWith("…").endsWith("…");
    assertThat(excerpt.length()).isLessThanOrEqualTo(PositionMatcher.MAX_TEXT);
    String atEnd = match("ende", position).orElseThrow().getFirst().text();
    assertThat(atEnd.length()).isLessThanOrEqualTo(PositionMatcher.MAX_TEXT);
  }

  /** Neither places nor fields show their texts in logs. */
  @Test
  @DisplayName("toString ohne Werte")
  void hidesValues() {
    assertThat(match("fendt", TRACTOR).orElseThrow().toString()).doesNotContain("Fendt");
  }
}

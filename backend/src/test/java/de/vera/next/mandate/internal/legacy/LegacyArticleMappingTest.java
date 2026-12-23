package de.vera.next.mandate.internal.legacy;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleType;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Mapping of articles of the old system (024 FR-008, research R4). */
class LegacyArticleMappingTest {

  private final LegacyArticleMapping mapping = LegacyArticleMapping.standard();

  /** Every row of the table is read and maps to a sum of VERA next. */
  @Test
  @DisplayName("jede Zeile der Tabelle wird gelesen")
  void everyRow() throws IOException {
    List<String> rows;
    try (InputStream in =
        Objects.requireNonNull(
            LegacyArticleMapping.class.getResourceAsStream(LegacyArticleMapping.RESOURCE))) {
      rows =
          new String(in.readAllBytes(), StandardCharsets.UTF_8)
              .lines()
              .filter(line -> !line.startsWith("#") && !line.startsWith("articleIdPrefix"))
              .toList();
    }
    assertThat(rows).hasSizeGreaterThan(440);
    for (String row : rows) {
      String prefix = row.substring(0, row.indexOf(';'));
      assertThat(
              mapping.find(
                  prefix.length() == 13 ? prefix : prefix + "0".repeat(13 - prefix.length())))
          .as(prefix)
          .isPresent();
    }
  }

  /**
   * Groups of the catalog with their sum, kind and group.
   *
   * @param id the article ID
   * @param sum the expected sum
   * @param kind the expected kind
   * @param group the expected group, or {@code null}
   * @param crop the expected crop, or {@code null}
   * @param title the expected title, or {@code null} to skip
   */
  @ParameterizedTest
  @CsvSource({
    "1010001000010, harvestValue, HARVEST, , GRAIN, Getreide",
    "1010001000040, harvestValue, HARVEST, , SILAGE_MAIZE, Silomais",
    "1010001000031, harvestValue, HARVEST, , PURCHASED_FEED, Futter 2",
    "1010001000070, harvestValue, HARVEST, , CLEARANCE_WORK, Aufräumarbeiten",
    "2121002100010, deadStock, MACHINE, , , Anbaupflug",
    "2121302130010, deadStock, GENERAL, CATTLE_STABLE, , Viehstände mit Anbindung",
    "2121352135010, deadStock, GENERAL, PIG_STABLE, , Mastbuchten",
    "2121402140020, deadStock, GENERAL, , , Pflanzenschutzmittel",
    "2222002200999, deadStockCommercial, GENERAL, , , Sonstiges",
    "2323002300999, deadStockSingleItems, GENERAL, , , Sonstiges",
    "3030003000030, livestock, GENERAL, , , Milchkühe",
    "4140004100010, householdContents, GENERAL, LIVING_ROOM, , Möbel einschl. Polstergarnitur",
    "4140504150010, householdContents, GENERAL, BATHROOM, , ",
    "4140554155010, householdContents, GENERAL, HOUSEHOLD_MISC, , Bettzeug",
    "4140604160010, householdContents, GENERAL, HOUSEHOLD_NON_OWNER, , ",
  })
  @DisplayName("Artikel des Katalogs")
  void articles(
      String id, String sum, PositionKind kind, GroupKind group, CropType crop, String title) {
    LegacyArticleMapping.Article article = mapping.find(id).orElseThrow();

    assertThat(article.insuredSum()).isEqualTo(sum);
    assertThat(article.kind()).isEqualTo(kind);
    assertThat(article.group()).isEqualTo(group);
    assertThat(article.cropType()).isEqualTo(crop);
    assertThat(article.known()).isTrue();
    if (title != null) {
      assertThat(article.title()).isEqualTo(title);
    }
  }

  /** Vehicles with registration plate, machines with machine type, attributes by number. */
  @Test
  @DisplayName("Fahrzeuge, Maschinenarten und Attribute")
  void vehiclesAndAttributes() {
    LegacyArticleMapping.Article tractor = mapping.find("2121152115010").orElseThrow();
    assertThat(tractor.kind()).isEqualTo(PositionKind.VEHICLE);
    assertThat(tractor.vehicleType()).isEqualTo(VehicleType.TRACTOR);
    assertThat(tractor.attributes()).containsExactly("", "25", "10", "50", "", "", "", "999");

    LegacyArticleMapping.Article combine = mapping.find("2121102110010").orElseThrow();
    assertThat(combine.kind()).isEqualTo(PositionKind.MACHINE);
    assertThat(combine.machineType()).isEqualTo(MachineType.COMBINE_HARVESTER);

    assertThat(mapping.find("2121202120010").orElseThrow().machineType())
        .isIn(MachineType.INDOOR_AND_INSTALLATIONS, null);
    assertThat(mapping.find("2121002100999").orElseThrow().attributes().getFirst())
        .isEqualTo("998");
  }

  /** Unknown articles fall back to their group or sum, unknown sums are not found. */
  @Test
  @DisplayName("unbekannte Artikel: Gruppe oder Summe aus der ersten Ziffer")
  void unknown() {
    LegacyArticleMapping.Article inGroup = mapping.find("2121152115555").orElseThrow();
    assertThat(inGroup.known()).isFalse();
    assertThat(inGroup.insuredSum()).isEqualTo("deadStock");
    assertThat(inGroup.machineType()).isEqualTo(MachineType.LOADING_AND_TRANSPORT);

    LegacyArticleMapping.Article bySum = mapping.find("2999999999999").orElseThrow();
    assertThat(bySum.known()).isFalse();
    assertThat(bySum.insuredSum()).isEqualTo("deadStock");
    assertThat(bySum.kind()).isEqualTo(PositionKind.GENERAL);

    assertThat(mapping.find("8123456789012")).isEmpty();
    assertThat(mapping.find("9")).isEmpty();
  }

  /** Article IDs with group instance; empty and malformed IDs. */
  @Test
  @DisplayName("Artikel-ID mit #n, leer und fehlerhaft")
  void ids() {
    assertThat(LegacyArticleMapping.ArticleId.parse("2121302130010#2"))
        .hasValueSatisfying(id -> {
          assertThat(id.article()).isEqualTo("2121302130010");
          assertThat(id.instance()).isEqualTo("2");
          assertThat(id.group()).isEqualTo("2121302");
          assertThat(id.header()).isFalse();
        });
    assertThat(LegacyArticleMapping.ArticleId.parse("4140004100000").orElseThrow().header())
        .isTrue();
    assertThat(LegacyArticleMapping.ArticleId.parse("4140004100000").orElseThrow().instance())
        .isEmpty();
    assertThat(LegacyArticleMapping.ArticleId.parse("")).isEmpty();
    assertThat(LegacyArticleMapping.ArticleId.parse(" ")).isEmpty();
    assertThat(LegacyArticleMapping.ArticleId.parse("abc")).isEmpty();
    assertThat(LegacyArticleMapping.ArticleId.parse("4140554155010#"))
        .hasValueSatisfying(id -> assertThat(id.instance()).isEmpty());
    assertThat(LegacyArticleMapping.ArticleId.parse("12#a")).isEmpty();
    assertThat(LegacyArticleMapping.ArticleId.parse("12##")).isEmpty();
  }
}

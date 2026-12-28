package de.vera.next.mandate.internal.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.mandate.LegacyTemplate;
import de.vera.next.mandate.TemplateProperties;
import de.vera.next.mandate.TemplateRules;
import de.vera.next.shared.ValidationFailedException;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Rules for templates and the list of the old system (037 FR-001, FR-002, FR-016, FR-018). */
class PositionTemplateRulesTest {

  /** Most hits the selection of the form shows (contracts/ui.md). */
  private static final int SHOWN = 20;

  private final TemplateRules rules = new PositionTemplateRules();

  /**
   * Valid templates of every sum with positions.
   *
   * @param sum the sum
   * @param group the group, or {@code null}
   * @param kind the kind
   * @param machine the type of machine, or {@code null}
   * @param vehicle the type of vehicle, or {@code null}
   * @param crop the crop type, or {@code null}
   * @param unit the unit, or {@code null}
   */
  @ParameterizedTest
  @CsvSource({
    "harvestValue, , HARVEST, , , GRAIN, ",
    "deadStock, , MACHINE, SOIL_AND_CROP_CARE, , , METRE",
    "deadStock, , MACHINE, , , , ",
    "deadStock, , VEHICLE, , CAR, , ",
    "deadStock, CATTLE_STABLE, GENERAL, , , , CUBIC_METRE",
    "deadStockCommercial, , GENERAL, , , , ",
    "deadStockSingleItems, , MACHINE, , , , ",
    "livestock, , GENERAL, , , , ",
    "householdContents, KITCHEN, GENERAL, , , , ",
    "householdContents, HOUSEHOLD_MISC, GENERAL, , , , ",
  })
  @DisplayName("gültige Vorlagen jeder Summe")
  void valid(
      String sum,
      @Nullable String group,
      String kind,
      @Nullable String machine,
      @Nullable String vehicle,
      @Nullable String crop,
      @Nullable String unit) {
    TemplateProperties checked =
        rules.check(
            new TemplateProperties(sum, group, "  Titel ", kind, machine, vehicle, crop, unit));

    assertThat(checked)
        .isEqualTo(new TemplateProperties(sum, group, "Titel", kind, machine, vehicle, crop, unit));
  }

  /**
   * Invalid templates and their only error.
   *
   * @param sum the sum, or {@code null}
   * @param group the group, or {@code null}
   * @param title the title, or {@code null}
   * @param kind the kind, or {@code null}
   * @param machine the type of machine, or {@code null}
   * @param vehicle the type of vehicle, or {@code null}
   * @param crop the crop type, or {@code null}
   * @param unit the unit, or {@code null}
   * @param error the field and the code
   */
  @ParameterizedTest
  @CsvSource({
    ", , Titel, GENERAL, , , , , insuredSum:REQUIRED",
    "x, , Titel, GENERAL, , , , , insuredSum:FORMAT",
    "precautionaryCover, , Titel, GENERAL, , , , , insuredSum:SINGLE_VALUE",
    "deadStock, , Titel, , , , , , kind:REQUIRED",
    "deadStock, , Titel, x, , , , , kind:FORMAT",
    "harvestValue, , Titel, GENERAL, , , , , kind:KIND_NOT_ALLOWED",
    "deadStock, , Titel, HARVEST, , , GRAIN, , insuredSum:KIND_NOT_ALLOWED",
    "deadStock, , , GENERAL, , , , , title:REQUIRED",
    "deadStock, , '   ', GENERAL, , , , , title:REQUIRED",
    "deadStock, x, Titel, GENERAL, , , , , group:FORMAT",
    "deadStock, KITCHEN, Titel, GENERAL, , , , , group:KIND_NOT_ALLOWED",
    "livestock, CATTLE_STABLE, Titel, GENERAL, , , , , group:KIND_NOT_ALLOWED",
    "deadStock, GENERAL, Titel, GENERAL, , , , , group:KIND_NOT_ALLOWED",
    "deadStock, , Titel, MACHINE, x, , , , machineType:FORMAT",
    "deadStock, , Titel, GENERAL, SOIL_AND_CROP_CARE, , , , machineType:NOT_ALLOWED",
    "deadStock, , Titel, VEHICLE, , x, , , vehicleType:FORMAT",
    "deadStock, , Titel, MACHINE, , CAR, , , vehicleType:NOT_ALLOWED",
    "harvestValue, , Titel, HARVEST, , , , , cropType:REQUIRED",
    "harvestValue, , Titel, HARVEST, , , x, , cropType:FORMAT",
    "deadStock, , Titel, GENERAL, , , GRAIN, , cropType:NOT_ALLOWED",
    "deadStock, , Titel, GENERAL, , , , x, measureUnit:FORMAT",
    "deadStock, , Titel, VEHICLE, , , , METRE, measureUnit:NOT_ALLOWED",
    "harvestValue, , Titel, HARVEST, , , GRAIN, METRE, measureUnit:NOT_ALLOWED",
  })
  @DisplayName("ungültige Vorlagen mit Feld und Code")
  void invalid(
      @Nullable String sum,
      @Nullable String group,
      @Nullable String title,
      @Nullable String kind,
      @Nullable String machine,
      @Nullable String vehicle,
      @Nullable String crop,
      @Nullable String unit,
      String error) {
    assertThat(
            errors(new TemplateProperties(sum, group, title, kind, machine, vehicle, crop, unit)))
        .containsExactly(error);
  }

  /** 200 Zeichen sind erlaubt, 201 und Zeilenumbrüche nicht. */
  @Test
  @DisplayName("200 Zeichen sind erlaubt, 201 und Zeilenumbrüche nicht")
  void titleLimits() {
    assertThat(rules.check(titled("a".repeat(200))).title()).hasSize(200);
    assertThat(errors(titled("a".repeat(201)))).containsExactly("title:LENGTH");
    assertThat(errors(titled("a\nb"))).containsExactly("title:INVALID_CHARACTERS");
    assertThat(errors(titled("a\u0007b"))).containsExactly("title:INVALID_CHARACTERS");
  }

  /** alle Fehler werden zusammen gemeldet, ohne Werte. */
  @Test
  @DisplayName("alle Fehler werden zusammen gemeldet, ohne Werte")
  void allErrors() {
    assertThat(errors(new TemplateProperties("x", "y", null, "z", null, null, null, null)))
        .containsExactlyInAnyOrder(
            "insuredSum:FORMAT", "group:FORMAT", "title:REQUIRED", "kind:FORMAT");
  }

  /** Liste des Altsystems: 378 gültige Vorlagen ohne Sonstiges, Kopfzeilen und Doppel. */
  @Test
  @DisplayName("Liste des Altsystems: 378 gültige Vorlagen ohne Sonstiges, Kopfzeilen und Doppel")
  void legacyList() {
    List<LegacyTemplate> list = rules.legacyList();

    assertThat(list).hasSize(378);
    assertThat(list).extracting(LegacyTemplate::articleId).isSorted().doesNotHaveDuplicates();
    assertThat(list)
        .allSatisfy(
            entry -> assertThat(rules.check(entry.properties())).isEqualTo(entry.properties()));
    assertThat(list)
        .extracting(entry -> entry.properties().title())
        .doesNotContain("0", "Sonstiges", "Futter 2");
    assertThat(list)
        .extracting(entry ->
            entry.properties().insuredSum()
                + "|"
                + entry.properties().group()
                + "|"
                + String.valueOf(entry.properties().title()).toLowerCase(Locale.ROOT))
        .doesNotHaveDuplicates();
    assertThat(list)
        .contains(
            new LegacyTemplate(
                "2121302130010",
                new TemplateProperties(
                    "deadStock",
                    "CATTLE_STABLE",
                    "Viehstände mit Anbindung",
                    "GENERAL",
                    null,
                    null,
                    null,
                    null)));
  }

  /** jede Vorlage der Liste ist über ihren Titel unter den gezeigten Treffern (SC-002). */
  @Test
  @DisplayName("SC-002: jeder Titel der Liste hat höchstens 20 Treffer")
  void everyTemplateCanBeFound() {
    List<String> titles =
        rules.legacyList().stream()
            .map(entry -> String.valueOf(entry.properties().title()).toLowerCase(Locale.ROOT))
            .toList();

    assertThat(titles)
        .allSatisfy(title ->
            assertThat(titles.stream().filter(other -> other.contains(title)).count())
                .isLessThanOrEqualTo(SHOWN));
  }

  /**
   * A valid template with a title.
   *
   * @param title the title
   * @return the properties
   */
  private static TemplateProperties titled(String title) {
    return new TemplateProperties("deadStock", null, title, "GENERAL", null, null, null, null);
  }

  /**
   * The errors of a refused template.
   *
   * @param properties the properties
   * @return field and code of each error
   */
  private List<String> errors(TemplateProperties properties) {
    return catchThrowableOfType(ValidationFailedException.class, () -> rules.check(properties))
        .errors()
        .stream()
        .map(error -> error.field() + ":" + error.code())
        .toList();
  }
}

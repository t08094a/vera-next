package de.vera.next.mandate.internal.search;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.VehicleType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Labels of the types that the search compares (026 FR-002, tasks.md T006). */
class TypeLabelsTest {

  /**
   * Every vehicle type has a label.
   *
   * @param type the type
   */
  @ParameterizedTest
  @EnumSource(VehicleType.class)
  @DisplayName("jede Fahrzeugart hat eine Bezeichnung")
  void vehicles(VehicleType type) {
    assertThat(TypeLabels.of(type)).isNotBlank();
  }

  /**
   * Every machine type has a label.
   *
   * @param type the type
   */
  @ParameterizedTest
  @EnumSource(MachineType.class)
  @DisplayName("jede Maschinenart hat eine Bezeichnung")
  void machines(MachineType type) {
    assertThat(TypeLabels.of(type)).isNotBlank();
  }

  /**
   * Every crop type has a label, the same as its default title if it has one.
   *
   * @param type the type
   */
  @ParameterizedTest
  @EnumSource(CropType.class)
  @DisplayName("jede Fruchtart hat eine Bezeichnung, gleich der Vorgabe des Titels")
  void crops(CropType type) {
    String title = type.title();
    assertThat(TypeLabels.of(type)).isEqualTo(title == null ? "Sonderkultur" : title);
  }

  /** The label is the displayed one, not the name of the constant. */
  @Test
  @DisplayName("Traktor heißt „Traktor / Zugmaschine“")
  void tractor() {
    assertThat(TypeLabels.of(VehicleType.TRACTOR)).isEqualTo("Traktor / Zugmaschine");
  }
}

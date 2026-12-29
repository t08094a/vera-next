package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Dependencies of the office module (ADR 0041, research R1, R3). */
class OfficeModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /** office liest über mandate; kein Modul kennt office. */
  @Test
  @DisplayName("office nutzt mandate über dessen Schnittstelle; kein Modul nutzt office")
  void dependencies() {
    ApplicationModule office = MODULES.getModuleByName("office").orElseThrow();

    assertThat(
            office
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .containsExactlyInAnyOrder("shared", "audit", "identity", "mandate", "trustedperson");
    for (ApplicationModule other : MODULES) {
      assertThat(other.getDirectDependencies(MODULES).contains(office))
          .as(other.getIdentifier().toString())
          .isFalse();
    }
  }
}

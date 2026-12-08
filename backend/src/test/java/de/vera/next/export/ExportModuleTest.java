package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Module boundaries of {@code export} (tasks.md T007, 005 contracts/modules.md). */
class ExportModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /** Export nutzt nur shared, audit, identity und mandate; niemand nutzt export. */
  @Test
  @DisplayName("export nutzt nur shared, audit, identity und mandate; niemand nutzt export")
  void dependencies() {
    ApplicationModule export = MODULES.getModuleByName("export").orElseThrow();

    assertThat(
            export
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .isSubsetOf("shared", "audit", "identity", "mandate");
    assertThat(
            MODULES.stream()
                .filter(module -> module.getDirectDependencies(MODULES).contains(export))
                .map(module -> module.getIdentifier().toString()))
        .isEmpty();
  }
}

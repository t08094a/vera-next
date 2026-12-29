package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Dependencies of the catalog module (ADR 0034, research R1). */
class CatalogModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /** catalog nutzt für Vorschläge auch die Namen (048); niemand nutzt es. */
  @Test
  @DisplayName(
      "catalog nutzt nur shared, audit, identity, mandate und trustedperson; kein Modul nutzt es")
  void dependencies() {
    ApplicationModule catalog = MODULES.getModuleByName("catalog").orElseThrow();

    assertThat(
            catalog
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .containsExactlyInAnyOrder("shared", "audit", "identity", "mandate", "trustedperson");
    for (ApplicationModule other : MODULES) {
      if (!other.equals(catalog)) {
        assertThat(other.getDirectDependencies(MODULES).contains(catalog))
            .as(other.getIdentifier().toString())
            .isFalse();
      }
    }
  }
}

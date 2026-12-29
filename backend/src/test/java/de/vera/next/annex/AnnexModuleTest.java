package de.vera.next.annex;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Dependencies of the annex module (ADR 0036, research R1, R6). */
class AnnexModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /** annex kennt weder mandate noch contribution; nur diese beiden nutzen es. */
  @Test
  @DisplayName("annex nutzt weder mandate noch contribution; nur diese beiden nutzen annex")
  void dependencies() {
    ApplicationModule annex = MODULES.getModuleByName("annex").orElseThrow();

    assertThat(
            annex
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .containsExactlyInAnyOrder("shared", "audit", "identity", "organisation");
    for (ApplicationModule other : MODULES) {
      if (other.getDirectDependencies(MODULES).contains(annex)) {
        assertThat(other.getIdentifier().toString()).isIn("mandate", "contribution");
      }
    }
  }
}

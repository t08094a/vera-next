package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Dependencies of the contribution module (009 plan.md, module structure). */
class ContributionModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /**
   * contribution nutzt nur shared, audit, identity, mandate, banking und annex; niemand nutzt es.
   */
  @Test
  @DisplayName(
      "contribution nutzt nur shared, audit, identity, mandate, banking, annex; keiner nutzt es")
  void dependencies() {
    ApplicationModule contribution = MODULES.getModuleByName("contribution").orElseThrow();

    assertThat(
            contribution
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .isSubsetOf("shared", "audit", "identity", "mandate", "banking", "annex");
    for (ApplicationModule other : MODULES) {
      if (!other.equals(contribution)) {
        assertThat(other.getDirectDependencies(MODULES).contains(contribution))
            .as(other.getIdentifier().toString())
            .isFalse();
      }
    }
  }
}

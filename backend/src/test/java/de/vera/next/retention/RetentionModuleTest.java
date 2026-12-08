package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Module boundaries of {@code retention} (tasks.md T007, 004 contracts/modules.md). */
class RetentionModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /** Retention nutzt nur shared, audit, identity und mandate; niemand nutzt retention. */
  @Test
  @DisplayName("retention nutzt nur shared, audit, identity und mandate; niemand nutzt retention")
  void dependencies() {
    ApplicationModule retention = MODULES.getModuleByName("retention").orElseThrow();

    assertThat(
            retention
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .isSubsetOf("shared", "audit", "identity", "mandate");
    assertThat(
            MODULES.stream()
                .filter(module -> module.getDirectDependencies(MODULES).contains(retention))
                .map(module -> module.getIdentifier().toString()))
        .isEmpty();
  }
}

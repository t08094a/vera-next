package de.vera.next.question;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Dependencies of the module for the questions to the office (ADR 0045). */
class QuestionModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /** Only the maintenance tool knows the module; notices and questions stay apart. */
  @Test
  @DisplayName("question nutzt mandate über dessen Schnittstelle; nur maintenance nutzt question")
  void dependencies() {
    ApplicationModule question = MODULES.getModuleByName("question").orElseThrow();

    assertThat(
            question
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .containsExactlyInAnyOrder(
            "shared", "protection", "audit", "identity", "trustedperson", "mandate");
    assertThat(
            MODULES.stream()
                .filter(other -> other.getDirectDependencies(MODULES).contains(question))
                .map(other -> other.getIdentifier().toString()))
        .containsExactly("maintenance");
  }
}

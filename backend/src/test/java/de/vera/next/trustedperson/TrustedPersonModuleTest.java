package de.vera.next.trustedperson;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Dependencies of the module of the trusted person (023 research R1; tasks.md T032). */
class TrustedPersonModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /**
   * trustedperson uses only shared, audit, protection, identity and banking; identity does not know
   * it (the overview reads name and phone through its own port), mandate may use it.
   */
  @Test
  @DisplayName("trustedperson nutzt nur shared, audit, protection, identity, banking; kein Zyklus")
  void dependencies() {
    ApplicationModule trustedPerson = MODULES.getModuleByName("trustedperson").orElseThrow();
    ApplicationModule identity = MODULES.getModuleByName("identity").orElseThrow();

    assertThat(
            trustedPerson
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .isSubsetOf("shared", "audit", "protection", "identity", "banking");
    assertThat(identity.getDirectDependencies(MODULES).contains(trustedPerson)).isFalse();
  }
}

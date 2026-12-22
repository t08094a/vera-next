package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Dependencies of the organisation module (006 contracts/modules.md, research R2). */
class OrganisationModuleTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /** organisation nutzt nur shared, audit, identity und banking (IBAN des Briefkopfs, 021). */
  @Test
  @DisplayName(
      "organisation nutzt nur shared, audit, identity, banking; identity kennt organisation nicht")
  void dependencies() {
    ApplicationModule organisation = MODULES.getModuleByName("organisation").orElseThrow();
    ApplicationModule identity = MODULES.getModuleByName("identity").orElseThrow();

    assertThat(
            organisation
                .getDirectDependencies(MODULES)
                .uniqueModules()
                .map(module -> module.getIdentifier().toString()))
        .isSubsetOf("shared", "audit", "identity", "banking");
    assertThat(identity.getDirectDependencies(MODULES).contains(organisation)).isFalse();
  }
}

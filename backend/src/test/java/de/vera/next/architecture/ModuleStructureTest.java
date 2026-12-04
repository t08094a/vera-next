package de.vera.next.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import de.vera.next.VeraApplication;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Architecture test of the module boundaries (constitution III, research R12).
 *
 * <p>Spring Modulith checks that modules use each other only through their root packages, that
 * there are no cycles and that every module uses only the modules allowed in {@code
 * contracts/modules.md}.
 */
class ModuleStructureTest {

  /** Allowed dependencies per module, as in the table of contracts/modules.md. */
  private static final Map<String, Set<String>> ALLOWED =
      Map.of(
          "shared", Set.of(),
          "protection", Set.of("shared"),
          "audit", Set.of("shared", "protection"),
          "identity", Set.of("shared", "audit"),
          "mandate", Set.of("shared", "protection", "audit"),
          "web", Set.of("shared", "audit"),
          "maintenance", Set.of("shared", "identity", "mandate", "audit"));

  private static final ApplicationModules MODULES = ApplicationModules.of(VeraApplication.class);

  /** No module reaches into another module's internals, no cycles, only allowed dependencies. */
  @Test
  @DisplayName("Modulgrenzen und erlaubte Abhängigkeiten werden eingehalten")
  void verifiesModuleBoundaries() {
    MODULES.verify();
  }

  /** Exactly the modules of the plan and of the module contract exist. */
  @Test
  @DisplayName("genau die Module des Modulvertrags")
  void hasTheModulesOfThePlan() {
    assertThat(MODULES.stream().map(ApplicationModule::getIdentifier).map(Object::toString))
        .containsExactlyInAnyOrderElementsOf(ALLOWED.keySet());
  }

  /**
   * The controllers of the administration and the account creation use neither mandates nor the
   * change log, so they cannot expose mandate contents (002 FR-020, contracts/modules.md, plan
   * T-A5).
   */
  @Test
  @DisplayName(
      "Verwaltung und Kontoanlage greifen weder auf Mandate noch auf das Änderungsprotokoll zu")
  void administrationHasNoMandateContent() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(
                "de.vera.next.identity.internal.invitation",
                "de.vera.next.identity.internal.registration");

    ArchRuleDefinition.noClasses()
        .should()
        .dependOnClassesThat()
        .resideInAPackage("de.vera.next.mandate..")
        .orShould()
        .dependOnClassesThat()
        .haveFullyQualifiedName("de.vera.next.audit.ChangeRecord")
        .orShould()
        .dependOnClassesThat()
        .haveFullyQualifiedName("de.vera.next.audit.ChangeLog")
        .check(classes);
  }

  /** The declared dependencies of each module match the contract. */
  @Test
  @DisplayName("deklarierte Abhängigkeiten entsprechen dem Modulvertrag")
  void declaresTheAllowedDependenciesOfTheContract() {
    for (ApplicationModule module : MODULES) {
      String name = module.getIdentifier().toString();
      Set<String> declared =
          module.getAllowedDependencies(MODULES).stream()
              .map(dependency -> dependency.getTargetModule().getIdentifier().toString())
              .collect(Collectors.toSet());
      assertThat(declared).as(name).isEqualTo(ALLOWED.get(name));
    }
  }
}

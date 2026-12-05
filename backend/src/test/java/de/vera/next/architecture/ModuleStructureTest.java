package de.vera.next.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import de.vera.next.VeraApplication;
import de.vera.next.identity.AccountAdministration;
import de.vera.next.identity.AccountProvisioning;
import de.vera.next.identity.internal.administration.ManagedAccountView;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Locale;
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

  /**
   * Only test data creates accounts with a start password ({@code localDev} is not on the class
   * path of the tests; the interface itself forwards between its overloads).
   */
  private static final ArchRule PROVISION_ONLY_IN_TEST_DATA =
      ArchRuleDefinition.noClasses()
          .that()
          .resideOutsideOfPackage("de.vera.next.identity.localdev..")
          .and()
          .doNotBelongToAnyOf(AccountProvisioning.class)
          .should()
          .callMethodWhere(
              DescribedPredicate.describe(
                  "AccountProvisioning.provision",
                  (JavaMethodCall call) ->
                      call.getName().equals("provision")
                          && call.getTargetOwner().isAssignableTo(AccountProvisioning.class)));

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

  /**
   * Locking, unlocking, resetting and the reset by the person use no mandates and no change log
   * (003 contracts/modules.md: Architekturregeln, FR-003).
   */
  @Test
  @DisplayName(
      "Kontoverwaltung und Neueinrichtung greifen weder auf Mandate noch auf das Protokoll zu")
  void accountManagementHasNoMandateContent() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(
                "de.vera.next.identity.internal.administration",
                "de.vera.next.identity.internal.reset");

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

  /**
   * The answer of the account overview has no fields of factors and no mandate data (003
   * contracts/modules.md: Architekturregeln, FR-003).
   */
  @Test
  @DisplayName("Kontenübersicht ohne Faktoren und Mandatsangaben")
  void accountOverviewHasNoFactorsOrMandates() {
    assertThat(ManagedAccountView.class.isRecord()).isTrue();
    assertThat(
            Arrays.stream(ManagedAccountView.class.getRecordComponents())
                .map(RecordComponent::getName)
                .map(name -> name.toLowerCase(Locale.ROOT)))
        .noneMatch(name ->
            name.contains("password")
                || name.contains("recovery")
                || name.contains("passkey")
                || name.contains("credential")
                || name.contains("mandate")
                || name.contains("deadline"));
  }

  /**
   * The maintenance tool changes accounts only through the published interfaces of {@code
   * identity}, never through its internal services (003 contracts/modules.md).
   */
  @Test
  @DisplayName("Wartungswerkzeug nutzt nur die veröffentlichten Schnittstellen von identity")
  void maintenanceUsesOnlyPublishedInterfaces() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next.maintenance");

    ArchRuleDefinition.noClasses()
        .should()
        .dependOnClassesThat()
        .resideInAPackage("de.vera.next.identity.internal..")
        .check(classes);
    assertThat(AccountAdministration.class.isInterface()).isTrue();
  }

  /**
   * No production code creates accounts with a start password; only the test data of {@code
   * localDev} and the tests do (003 research R14, plan T-K12).
   */
  @Test
  @DisplayName("Produktionscode legt keine Konten mit Startpasswort an")
  void productionCodeDoesNotProvisionWithStartPassword() {
    JavaClasses production =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next");
    JavaClasses withTests = new ClassFileImporter().importPackages("de.vera.next");

    PROVISION_ONLY_IN_TEST_DATA.check(production);
    // The rule has teeth: the tests do create such accounts.
    assertThatThrownBy(() -> PROVISION_ONLY_IN_TEST_DATA.check(withTests))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("AccountProvisioning.provision");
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

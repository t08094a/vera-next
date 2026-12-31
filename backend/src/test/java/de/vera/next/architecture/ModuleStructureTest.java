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
      Map.ofEntries(
          Map.entry("shared", Set.of()),
          Map.entry("protection", Set.of("shared")),
          Map.entry("audit", Set.of("shared", "protection")),
          Map.entry("identity", Set.of("shared", "audit")),
          Map.entry(
              "mandate",
              Set.of(
                  "shared",
                  "protection",
                  "annex",
                  "audit",
                  "banking",
                  "organisation",
                  "identity",
                  "trustedperson",
                  "reference")),
          Map.entry("banking", Set.of("shared", "audit")),
          Map.entry("web", Set.of("shared", "audit")),
          Map.entry(
              "maintenance",
              Set.of("shared", "identity", "mandate", "audit", "trustedperson", "question")),
          Map.entry("retention", Set.of("shared", "audit", "identity", "mandate")),
          Map.entry("export", Set.of("shared", "audit", "identity", "mandate")),
          Map.entry("organisation", Set.of("shared", "audit", "identity", "banking")),
          Map.entry(
              "contribution", Set.of("shared", "audit", "identity", "mandate", "banking", "annex")),
          Map.entry("annex", Set.of("shared", "audit", "identity", "organisation")),
          Map.entry("reference", Set.of("shared", "audit")),
          Map.entry("catalog", Set.of("shared", "audit", "mandate", "identity", "trustedperson")),
          Map.entry("monitoring", Set.of("shared")),
          Map.entry(
              "question",
              Set.of("shared", "protection", "audit", "identity", "trustedperson", "mandate")),
          Map.entry("office", Set.of("shared", "audit", "identity", "mandate", "trustedperson")),
          Map.entry(
              "trustedperson", Set.of("shared", "audit", "protection", "identity", "banking")));

  /**
   * Published interface of {@code mandate} for the retention run only (004 contracts/modules.md).
   */
  private static final String MANDATE_RETENTION = "de.vera.next.mandate.MandateRetention";

  /** Published interface of {@code audit} for {@code mandate} only (004 contracts/modules.md). */
  private static final String CHANGE_LOG_RETENTION = "de.vera.next.audit.ChangeLogRetention";

  /** Published interface of {@code mandate} for {@code export} only (005 contracts/modules.md). */
  private static final String MANDATE_EXPORT = "de.vera.next.mandate.MandateExport";

  /**
   * Published interface of {@code identity} for {@code export} (005 contracts/modules.md) and, for
   * the names of the people who processed a notice, for {@code office} (046 plan); since 023 the
   * insurance certificate no longer needs the user name (021 FR-009, 023 FR-003).
   */
  private static final String ACCOUNT_DIRECTORY = "de.vera.next.identity.AccountDirectory";

  /** Published interface of {@code audit} for {@code mandate} only (005 contracts/modules.md). */
  private static final String CHANGE_LOG_EXPORT = "de.vera.next.audit.ChangeLogExport";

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
   * Outgoing HTTP connections exist only for the password range check (001 FR-054) and the download
   * of the bank directory (007 contracts/modules.md, plan T-B1, T-B11).
   */
  @Test
  @DisplayName(
      "HTTP-Clients nur in Passwortprüfung, Abruf des Bankleitzahlenverzeichnisses und der"
          + " Referenzwerte")
  void httpClientsOnlyInTheBankDirectoryDownload() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next");

    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackage("de.vera.next.banking.internal.download..")
        .and()
        .doNotHaveFullyQualifiedName("de.vera.next.reference.internal.BoundedHttp")
        .and()
        .doNotHaveFullyQualifiedName("de.vera.next.reference.internal.BoundedHttp$LimitedBody")
        .and()
        .doNotHaveFullyQualifiedName("de.vera.next.identity.internal.PwnedPasswordRangeCheck")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("java.net.http..", "org.springframework.web.client..")
        .orShould()
        .dependOnClassesThat()
        .haveFullyQualifiedName("java.net.HttpURLConnection")
        .orShould()
        .dependOnClassesThat()
        .haveFullyQualifiedName("org.springframework.web.reactive.function.client.WebClient")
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

  /**
   * Only the retention module uses {@code MandateRetention}, and only {@code mandate} uses {@code
   * ChangeLogRetention} (004 contracts/modules.md: Architekturregeln).
   */
  @Test
  @DisplayName("004: Löschschnittstellen nur für den vorgesehenen Nutzer")
  void retentionInterfacesHaveOneUser() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next");

    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackages("de.vera.next.retention..", "de.vera.next.mandate..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName(MANDATE_RETENTION)
        .check(classes);
    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackages("de.vera.next.mandate..", "de.vera.next.audit..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName(CHANGE_LOG_RETENTION)
        .check(classes);
  }

  /**
   * The web part of the retention module never asks for mandates, so neither the answer nor the
   * response time of setting a hold reveals whether a mandate exists (004 FR-011a, plan T-L6).
   */
  @Test
  @DisplayName("004: Webteil des Löschmoduls greift nicht auf Mandate zu")
  void retentionWebPartKnowsNoMandates() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next.retention.internal.web");

    ArchRuleDefinition.noClasses()
        .should()
        .dependOnClassesThat()
        .resideInAPackage("de.vera.next.mandate..")
        .allowEmptyShould(true)
        .check(classes);
  }

  /**
   * {@code mandate} and {@code audit} know nothing of the retention module (004
   * contracts/modules.md).
   */
  @Test
  @DisplayName("004: mandate und audit kennen das Löschmodul nicht")
  void mandateAndAuditDoNotKnowRetention() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next.mandate", "de.vera.next.audit");

    ArchRuleDefinition.noClasses()
        .should()
        .dependOnClassesThat()
        .resideInAPackage("de.vera.next.retention..")
        .check(classes);
  }

  /**
   * The beans of the retention run exist only in the retention process, never in the web
   * application, which has no credentials for it (004 contracts/modules.md, research R1).
   */
  @Test
  @DisplayName("004: Bausteine des Löschlaufs nur im Löschprozess")
  void retentionRunBeansOnlyInRetentionProcess() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next.retention.internal.run");

    ArchRuleDefinition.classes()
        .that()
        .areAnnotatedWith(org.springframework.stereotype.Component.class)
        .should()
        .beAnnotatedWith(
            DescribedPredicate.describe(
                "@ConditionalOnProperty(vera.retention.process)",
                annotation ->
                    annotation
                            .getRawType()
                            .isEquivalentTo(
                                org.springframework.boot.autoconfigure.condition
                                    .ConditionalOnProperty.class)
                        && Arrays.asList(
                                annotation
                                    .as(
                                        org.springframework.boot.autoconfigure.condition
                                            .ConditionalOnProperty.class)
                                    .name())
                            .contains("vera.retention.process")))
        .allowEmptyShould(true)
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

  /** The running mandates for the contribution file are read by {@code contribution} only (009). */
  @Test
  @DisplayName("009: Beitragsschnittstelle des Mandatsmoduls nur für contribution")
  void contributionInterfaceHasOneUser() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next");

    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackages("de.vera.next.contribution..", "de.vera.next.mandate..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName("de.vera.next.mandate.ContributionMandates")
        .check(classes);
  }

  /**
   * The export interfaces have one user each; the export module never decrypts itself and is the
   * only user of zip4j (005 contracts/modules.md, Architekturregeln). Since 023 the module {@code
   * trustedperson} also reads the change log with values, for the history of the own details (023
   * FR-009, FR-011); the certificate no longer needs the user names. Since 048 the module {@code
   * catalog} reads the user names of those who decided on a proposal. The account directory also
   * tells the transfer of mandates who can take them over (049 research R7), and the questions to
   * the office the user names of those who answered (050 FR-007).
   */
  @Test
  @DisplayName("005: Exportschnittstellen nur für den vorgesehenen Nutzer, zip4j nur im Export")
  void exportInterfacesHaveOneUser() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next");

    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackages("de.vera.next.export..", "de.vera.next.mandate..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName(MANDATE_EXPORT)
        .check(classes);
    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackages(
            "de.vera.next.export..",
            "de.vera.next.identity..",
            "de.vera.next.office..",
            "de.vera.next.catalog..",
            "de.vera.next.question..",
            "de.vera.next.mandate.internal.transfer..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName(ACCOUNT_DIRECTORY)
        .check(classes);
    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackages(
            "de.vera.next.mandate..", "de.vera.next.audit..", "de.vera.next.trustedperson..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName(CHANGE_LOG_EXPORT)
        .check(classes);
    ArchRuleDefinition.noClasses()
        .that()
        .resideInAPackage("de.vera.next.export..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage("de.vera.next.protection..")
        .check(classes);
    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackage("de.vera.next.export..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage("net.lingala.zip4j..")
        .check(classes);
  }

  /**
   * Only the office reads mandates of other people through {@code ReportedMandates}, {@code
   * OfficeQueries} and {@code CertificateChecks}, after it checked its role (046 research R3, R10;
   * 047 research R8). The questions to the office check with {@code ReportedMandates} whether a
   * trusted person may refer to one of her own mandates (050 research R3).
   */
  @Test
  @DisplayName("046, 047: Schnittstellen für die Geschäftsstelle nur für den vorgesehenen Nutzer")
  void officeInterfacesHaveOneUser() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.vera.next");

    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackages(
            "de.vera.next.office..", "de.vera.next.question..", "de.vera.next.mandate..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName("de.vera.next.mandate.ReportedMandates")
        .check(classes);
    ArchRuleDefinition.noClasses()
        .that()
        .resideOutsideOfPackages("de.vera.next.office..", "de.vera.next.mandate..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName("de.vera.next.mandate.OfficeQueries")
        .orShould()
        .dependOnClassesThat()
        .haveFullyQualifiedName("de.vera.next.mandate.CertificateChecks")
        .check(classes);
  }
}

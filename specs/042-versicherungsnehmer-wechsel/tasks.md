# Tasks: Wechsel des Versicherungsnehmers

**Input**: Design documents from `/specs/042-versicherungsnehmer-wechsel/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#83](https://github.com/t08094a/vera-next/issues/83)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Mandat übertragen, US2 Kündigung des Erwerbers, US3 Zahler, US4 Frist pflegen (spec.md)

Kurzformen: `BE` = backend/src/main/java/de/vera/next, `BT` = backend/src/test/java/de/vera/next, `FE` = frontend/src/features.

## Phase 1: Setup

- [X] T001 OpenAPI 1.43.0 nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api` in frontend/src/shared/api/schema.d.ts

## Phase 2: Foundational

**Purpose**: Eintrag im Mandatsinhalt mit Aufbewahrung, Export und der Ableitung des Standes je Version.

- [X] T002 [P] Test: Felder `policyholderChange.*` und ihre Klasse in BT/mandate/RetentionFieldsTest.java; Vorgänge, Felder und Werte im Export, Aushändigung nur im Vollexport in BT/export/internal/ExportFormatContractTest.java (FR-019, FR-020)
- [X] T003 [P] Test: `asOfVersion` stellt jedes Feld zur Person wieder her, auch bei mehreren Wechseln; alter Inhalt ohne Liste in BT/mandate/internal/PolicyholderChangesTest.java (FR-006)
- [X] T004 `PolicyholderChange` (data-model.md: `policyholderChanges.versionNumber`, `.reason`, `.effectiveOn`, `.knownOn`, `.documentsHandedOverOn`, `.previous`), Liste und `asOfVersion` in BE/mandate/internal/MandateContent.java, `PolicyholderChanges.java`; alle Kopiermethoden, `MandateService.update` und `MandateRetentionService` reichen sie weiter
- [X] T005 `ChangeAction.POLICYHOLDER_CHANGED` und `POLICYHOLDER_CHANGE_WITHDRAWN` in BE/audit/ChangeAction.java, `RetentionFields`, BE/export/internal/ExportFormat.java, Vertrag specs/005-export-finanzbehoerde/contracts/export-format.md

**Checkpoint**: Vorhandenes Verhalten unverändert, Eintrag lesbar und kürzbar.

## Phase 3: User Story 1 – Mandat übertragen (P1) 🎯 MVP

**Goal**: Wechsel erfassen, ändern, zurücknehmen, abschließen, Aushändigung berichtigen.

**Independent Test**: siehe spec.md User Story 1.

- [X] T006 [P] [US1] Test in BT/mandate/PolicyholderChangeIT.java: erfassen mit und ohne offene Version, ersetzen, zurücknehmen, verwerfen, gleicher Name, mehrere Wechsel, Grenztage und Negativfälle aus contracts/api.md, Version 1 offen, archiviert, veraltete Version, Protokoll, Tageszähler, Nummer/„Mitglied seit“/Positionen/Fotos unverändert (FR-001 bis FR-007, FR-019)
- [X] T007 [P] [US1] Test in BT/mandate/PolicyholderChangeIT.java: Aushändigung beim Abschluss Pflicht, erstes Datum bleibt, kein Widerspruch danach; Berichtigung mit `versionNumber` auch gekündigt und archiviert in BT/mandate/HandoverCorrectionIT.java (FR-008 bis FR-010)
- [X] T008 [P] [US1] Test: fremdes, gelöschtes, unbekanntes Mandat in BT/security/ForeignMandateAccessIT.java, Rollen in AuthorizationMatrixIT.java, keine Werte in Logs in MarkerValueLeakIT.java; Kürzung in BT/retention/internal/run/ReduceIT.java (FR-020, FR-021)
- [X] T009 [US1] `PolicyholderChangeService` und Prüfung (data-model.md: `policyholderChanges.reason`, `.effectiveOn`, `.knownOn`) in BE/mandate/internal/, `PolicyholderChangeController` und Antwort in BE/mandate/internal/web/
- [X] T010 [US1] `MandateVersions` (Abschluss, Verwerfen, geltender Stand), `VersionChanges`, `MandateDeadlines`, `HandoverCorrections` und `HandoverController` in BE/mandate/internal/ (data-model.md: `policyholderChanges.documentsHandedOverOn`)
- [X] T011 [US1] Test, dann Hinweis auf dem Schein in BT/document/InsuranceDocumentTest.java und BE/document (FR-007)
- [X] T012 [P] [US1] Test und Umsetzung der Seite in FE/mandates/PolicyholderChangePage.tsx samt Route in frontend/src/app/Router.tsx und BE/web/internal/FrontendRoutes.java (FR-001, FR-005, FR-021)
- [X] T013 [US1] Test und Umsetzung von Abschnitt, Schaltflächen, Zurücknehmen, Abschluss, Verwerfen, Versionshinweis und Berichtigung in FE/mandates/PolicyholderChangeSection.tsx, MandateDetailPage.tsx, CloseVersionDialog.tsx, VersionBar.tsx, HandoverCorrectionDialog.tsx

**Checkpoint**: Wechsel vollständig über Oberfläche und Schnittstelle.

## Phase 4: User Story 4 – Frist pflegen (P3, vorgezogen)

**Goal**: Einstellung mit Gültigkeitsbeginn; US2 braucht sie.

**Independent Test**: siehe spec.md User Story 4.

- [X] T014 [P] [US4] Test: Regeln, Untergrenze, Voreinstellung, Rollen, Verlauf in BT/organisation/ (FR-018)
- [X] T015 [US4] `AcquirerTerminationRules*` (data-model.md: `acquirer_termination_rules.periods.months`, `.validFrom`) in BE/organisation/, Endpunkte in AdminOrganisationController
- [X] T016 [US4] Test und Seite FE/admin/AcquirerTerminationRulesPage.tsx, AdminNav.tsx, Route in Router.tsx und FrontendRoutes.java

## Phase 5: User Story 2 – Kündigung des Erwerbers (P2)

**Goal**: Zwei Arten mit Frist, „Todesfall“ entfällt.

**Independent Test**: siehe spec.md User Story 2.

- [X] T017 [P] [US2] Test: Grenztage, Monatsende, Kenntnis, Erbfall, kein Wechsel in BT/mandate/internal/TerminationRulesTest.java; `DEATH` gelesen als regulär (FR-011, FR-012)
- [X] T018 [P] [US2] Test in BT/mandate/AcquirerTerminationIT.java: beide Arten, Rücknahme und Wiederaufnahme, offene Version, Sperren und Abschluss, Einstellung am ersten Tag der Frist (FR-011, FR-016, FR-018)
- [X] T019 [US2] `Termination`, `TerminationRules`, `AcquirerTerminations`, `MandateTerminations` in BE/mandate/internal/ (data-model.md: `termination.kind`, `.endsOn`, `.receivedOn`); Sperren in `PolicyholderChangeService` und `MandateVersions`
- [X] T020 [US2] Test und Umsetzung in FE/mandates/TerminationDialog.tsx, TerminationSection.tsx, terminationApi.ts

## Phase 6: User Story 3 – Zahler (P2)

**Goal**: Jede Lastschrift gehört zu genau einer Person.

**Independent Test**: siehe spec.md User Story 3.

- [X] T021 [P] [US3] Test: Zahler bei offenem Wechsel, Vorjahr, letztem Tag des Jahres, zwei Wechseln, Kündigung des Erwerbers; Referenz und Unterschrift in BT/mandate/internal/PolicyholderChangesTest.java (FR-013, FR-014, FR-017)
- [X] T022 [P] [US3] Test in BT/contribution/ContributionPayerIT.java: Vorschau und Datei, Ende vor dem Bezugstag mit vollem Beitrag (FR-013 bis FR-017, SC-003)
- [X] T023 [US3] `CollectionPeriod`, `RunningMandate`, `ContributionMandatesService` in BE/mandate/ und `CollectionCalculator` in BE/contribution/internal/ (data-model.md: `RunningMandate.mandateReference`, `.signedOn`)

## Phase 7: Polish & Cross-Cutting

- [X] T024 E2E us62 (US1 bis US4) in frontend/e2e/us62-versicherungsnehmer-wechsel.spec.ts, us5-kuendigen.spec.ts ohne Todesfall, Testkonten in .github/workflows/ci.yml
- [X] T025 [P] „Geändert durch 042“ in specs/001, 009, 020, 027, 030, 033 und 039
- [X] T026 [P] README von mandate, contribution, organisation, audit und export, docs/data-retention.md, docs/risk-acceptance.md (R-33), docs/operations/security-inventory.md, docs/release-notes.md, docs/adr/0037-wechsel-des-versicherungsnehmers.md
- [X] T027 security-review.md mit Nachweis je Bedrohung (plan.md T-W1 bis T-W10)
- [ ] T028 `./gradlew -p backend check`, `cd frontend && npm run check`, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py

## Phase 8: Convergence

- [X] T029 Ausschluss wegen Nichtzahlung ablehnen, solange eine Kündigung des Erwerbers gilt, in BE/mandate/internal/MandateTerminations.java und FE/mandates/MandateDetailPage.tsx per FR-014, FR-016 (contradicts)
- [X] T030 Einzugsermächtigung jedes bisherigen Versicherungsnehmers auch am aktiven Mandat widerrufbar machen in BE/mandate/internal/MandateService.java und FE/mandates/PolicyholderChangeSection.tsx per FR-014 (partial)
- [X] T031 Kündigung des Erwerbers an ihren Wechsel binden (data-model.md: `termination.changeVersion`) in BE/mandate/internal/Termination.java und AcquirerTerminations.java per FR-016 (partial)
- [X] T032 Wechsel ablehnen, wenn die offene Version schon einen anderen Namen trägt, in BE/mandate/internal/PolicyholderChangeService.java per FR-006, SC-003 (contradicts)

## Dependencies

- T001 vor allen Aufgaben der Oberfläche. T002 bis T005 vor US1.
- US1 vor US2 und US3; US4 vor US2, weil die Frist aus der Einstellung kommt. US3 nach US2 (FR-014).
- T024 bis T028 zuletzt; T026 vor T027.

## Parallel Example

T002 und T003, T006 bis T008, T017 und T018 sowie T021 und T022 betreffen verschiedene Dateien oder unabhängige Testfälle.

## Implementation Strategy

MVP ist US1, wird aber nicht allein ausgeliefert: Ohne US3 zöge VERA für das Vorjahr und nach einer Kündigung des Erwerbers vom
falschen Konto ein. Alles kommt in einem PR.

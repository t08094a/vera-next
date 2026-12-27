# Tasks: Mandatsanlage mit Entwurf und Aushändigung

**Input**: Design documents from `/specs/033-mandatsanlage-aushaendigung/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#163](https://github.com/t08094a/vera-next/issues/163)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung
geschrieben und muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Anlage ohne Summen, US2 Aushändigung beim Abschluss, US3 Name im Titel, US4 Zeitraum
  pflegen (spec.md)

Kurzformen: `BE` = backend/src/main/java/de/vera/next, `BT` = backend/src/test/java/de/vera/next, `FE` =
frontend/src/features.

## Phase 1: Setup

- [X] T001 OpenAPI 1.36.0 nach contracts/api.md einschließlich der zwei Texte zu #132 in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api` in frontend/src/shared/api/schema.d.ts

## Phase 2: Foundational

**Purpose**: Die Höchstzahl der Tage, die der Abschluss (US2) und die Verwaltung (US4) brauchen.

- [X] T002 [P] Test `HandoverRulesPeriodTest` und `HandoverRulesValidationTest` in BT/organisation/internal/: Voreinstellung 20, Eintrag gilt bis zum nächsten, Grenztage; Negativfälle aus contracts/api.md
- [X] T003 `HandoverRules` (veröffentlicht), `HandoverRulesPeriod`, `HandoverRulesInput`, `HandoverRulesValidation`, `HandoverRulesService`, `OrganisationStore.handoverRules()` und ID `handover_rules` in BE/organisation/ (data-model.md: `handover_rules.periods`, `handover_rules.periods[].validFrom`, `handover_rules.periods[].days`, `handover_rules.version`); Prüfung eines Kalendertags als `CalendarDays` aus `SingleItemRulesValidation` ausgelagert und gemeinsam genutzt (research R5)

**Checkpoint**: Voreinstellung lesbar, Prüfung grün.

## Phase 3: User Story 1 – Mandat ohne Versicherungssummen anlegen (P1) 🎯 MVP

**Goal**: Anlage ohne Beträge; Summen 5 bis 7 im Entwurf.

**Independent Test**: Mandat ohne `insuredSums` anlegen → neun Summen 0,00 €; danach 5 bis 7 bearbeiten.

- [X] T004 [P] [US1] Test Anlage ohne `insuredSums` → alle Summen `0.00` in BT/mandate/CreateMandateIT.java; Änderung ohne `insuredSums` → 422 `REQUIRED` in BT/mandate/UpdateMandateIT.java; `MandateInputValidationTest` für beide Fälle
- [X] T005 [US1] `MandateInputValidator`: Anlage und Änderung getrennt, fehlende Summen bei der Anlage neunmal `0.00` (data-model.md: `mandates.insuredSums`) in BE/mandate/internal/validation/MandateInputValidator.java und MandateService.java
- [X] T006 [P] [US1] Test: Anlageformular ohne Summen, ohne Laden der Prüfgrenzen, ohne `insuredSums` in der Anfrage auch bei altem Entwurf; Bearbeiten ohne Hinweis „nur ein Betrag, keine Positionen“ in FE/mandates/MandateForm.test.tsx, MandateCreatePage.test.tsx
- [X] T007 [US1] `MandateForm`, `MandateCreatePage`, `mandateFormValues` in FE/mandates/ nach contracts/ui.md

**Checkpoint**: Anlage ohne Beträge über Oberfläche und Schnittstelle.

## Phase 4: User Story 2 – Aushändigung beim Abschließen von Version 1 (P1)

**Goal**: Pflichtdatum im Abschluss, sonst nirgends.

**Independent Test**: Version 1 ohne, mit künftigem, zu altem und gültigem Datum abschließen; danach Widerspruch.

- [X] T008 [P] [US2] Test in BT/mandate/MandateHandoverIT.java: `REQUIRED`, `FORMAT`, `DATE_RANGE` (morgen, 21 Tage), gültig heute und 20 Tage zurück; abgewiesen → nichts gespeichert; Anlage vor mehr als 20 Tagen → gültig; Summen 5 bis 7 auf 0,00 €; ab Version 2 ohne Datum in Ordnung, mit Datum `NOT_ALLOWED`; Änderungsprotokoll; geänderte Höchstzahl ab ihrem Tag; ObjectionIT mit Datum aus dem Abschluss
- [X] T009 [P] [US2] Test: `documentsHandedOverOn` in Anlage und Änderung → 400; Antwort mit `documentsHandedOverOn` in BT/mandate/MandateHandoverIT.java
- [X] T010 [US2] `MandateVersions.close` mit Datum, `VersionStepResult` und `storeStep` mit Datum, `CloseRequest` in BE/mandate/internal/ (data-model.md: `mandates.documentsHandedOverOn`)
- [X] T011 [US2] Datum aus `MandateInput`, `ValidatedMandate`, `MandateDeadlines`, `MandateView`, `MandateService.update` entfernen; `MandateResponse.documentsHandedOverOn`; Seeder in backend/src/localDev und Test-Helfer in BT/ umstellen
- [X] T012 [US2] `documentsHandoverDays` in `GET /api/organisation/sum-limits` mit Test in BE/organisation/internal/web/ und BT/organisation/HandoverRulesIT.java
- [X] T013 [P] [US2] Test des Dialogs (Pflichtfeld nur bei Version 1, Hinweis mit Tagen, Fehlertexte, Anfrage) in FE/mandates/CloseVersionDialog.test.tsx; Formular und Entwurf ohne Datum in MandateForm.test.tsx und FE/drafts/
- [X] T014 [US2] `CloseVersionDialog`, `VersionBar`, `versionsApi`, `MandateForm`, `MandateDetailPage`, `fieldMessages` in FE/mandates/, FE/drafts/draftFields.ts, backend/src/main/resources/mandate/draft-fields.json
- [X] T026 [US2] Tests zuerst: übernommenes und ersetztes Mandat ohne Datum abschließbar, mit Datum `NOT_ALLOWED`, kein Widerspruch in BT/mandate/LegacyImportIT.java; Dialog ohne Feld in FE/mandates/CloseVersionDialog.test.tsx; Abschluss in frontend/e2e/us43-altsystem-uebernahme.spec.ts
- [X] T027 [US2] `OpenVersion.takenOver` (data-model.md: `mandates.openVersion.takenOver`) in BE/mandate/internal/OpenVersion.java, MandateImports.java, MandateVersions.java und web/MandateResponse.java; OpenAPI und Typen; `CloseVersionDialog` in FE/mandates/
- [X] T028 [US2] Test zuerst, dann Bestand: vor 033 übernommene Mandate mit offener Version 1 beim Start kennzeichnen (data-model.md: `mandates.openVersion.takenOver`) in BT/mandate/internal/TakenOverBootstrapIT.java, BT/audit/ChangeLogExportIT.java, BE/mandate/internal/TakenOverBootstrap.java und BE/audit/ChangeLogExport.java

**Checkpoint**: Das Datum entsteht nur beim Abschluss von Version 1; Widerspruch unverändert.

## Phase 5: User Story 3 – Mandatsnummer und Name im Titel (P2)

**Goal**: Überschrift mit Nummer und Name.

**Independent Test**: Mandatsseite einer Person und einer Firma; Adresse und Fenstertitel ohne Namen.

- [X] T015 [P] [US3] Test Überschrift für Person und Firma, Fenstertitel ohne Namen in FE/mandates/MandateDetailPage.test.tsx
- [X] T016 [US3] Überschrift in FE/mandates/MandateDetailPage.tsx

**Checkpoint**: Überschrift auch direkt nach der Anlage.

## Phase 6: User Story 4 – Zeitraum der Aushändigung pflegen (P3)

**Goal**: Höchstzahl der Tage mit Gültigkeitsdatum in der Verwaltung.

**Independent Test**: Ab einem Tag eine andere Zahl speichern; vorher gilt die alte, ab dann die neue.

- [X] T017 [P] [US4] Test `HandoverRulesIT` in BT/organisation/: Voreinstellung, Änderung mit Verlauf und Sicherheitsereignis, ohne Unterschied, ohne erneute Anmeldung, veraltet, ungültig; Endpunkte in BT/security/AuthorizationMatrixIT.java
- [X] T018 [US4] `OrganisationService.changeHandoverRules` mit gemeinsamem `replaceSetting` (research R5), Endpunkte und Ansichten in BE/organisation/internal/
- [X] T019 [P] [US4] Test der Verwaltungsseite in FE/admin/HandoverRulesPage.test.tsx
- [X] T020 [US4] `HandoverRulesPage`, `organisationApi`, Verlaufstext in `OrganisationPage`, Menü und Route in FE/admin/, frontend/src/app/ und BE/web/internal/FrontendRoutes.java

**Checkpoint**: Einstellung wirkt auf den Abschluss.

## Phase 7: Polish & Cross-Cutting

- [X] T021 E2E: neuer Ablauf us55 (US1 bis US4) und Anpassung der betroffenen Abläufe und Helfer (Überschrift, Abschluss von Version 1, Anlage ohne Summen, Verwaltungsseiten) in frontend/e2e/
- [X] T022 [P] „Geändert durch 033“ in specs/001-mandatsverwaltung/spec.md (FR-016, FR-017, FR-071), data-model.md, contracts/ui.md, specs/017-summen-aus-positionen/spec.md (FR-005) und contracts/ui.md, specs/020-versionierung-versicherungsschein/spec.md (FR-004, FR-005, FR-011), contracts/api.md und ui.md
- [X] T023 [P] README der Module BE/mandate/README.md und BE/organisation/README.md, kurzer Eintrag in docs/release-notes.md
- [X] T024 security-review.md mit Nachweis je Bedrohung (plan.md T-H1 bis T-H8) in specs/033-mandatsanlage-aushaendigung/
- [X] T025 `./gradlew -p backend check`, `cd frontend && npm run check`, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py

## Dependencies

- T001 vor allen Aufgaben der Oberfläche. T002/T003 vor US2 und US4.
- US1 und US3 sind unabhängig. US2 braucht nur die Voreinstellung (Phase 2), nicht US4.
- T021 bis T025 zuletzt.

## Parallel Example

T004 und T006 (US1), T008 und T013 (US2), T017 und T019 (US4) betreffen verschiedene Dateien.

## Implementation Strategy

MVP ist US1; US2 folgt sofort, weil beide dasselbe Formular ändern. US3 und US4 danach. Alles in einem PR,
weil Schnittstelle und Oberfläche zusammen geändert werden müssen.

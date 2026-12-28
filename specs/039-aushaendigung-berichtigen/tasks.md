# Tasks: Datum der Aushändigung berichtigen

**Input**: Design documents from `/specs/039-aushaendigung-berichtigen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#176](https://github.com/t08094a/vera-next/issues/176)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und
muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Falsches Datum berichtigen, US2 Auch nach Fristablauf, Kündigung und Archivierung (spec.md)

Kurzformen: `BE` = backend/src/main/java/de/vera/next, `BT` = backend/src/test/java/de/vera/next, `FE` =
frontend/src/features.

## Phase 1: Setup

- [X] T001 OpenAPI 1.40.0 nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api` in frontend/src/shared/api/schema.d.ts

## Phase 2: Foundational

**Purpose**: Eintrag im Änderungsprotokoll und eine gemeinsame Regel für das Datum.

- [X] T002 [P] Test: `documentsHandoverReason` ist nicht aufbewahrungspflichtig in BT/mandate/RetentionFieldsTest.java; Vorgang `AUSHAENDIGUNG_BERICHTIGT` und Feld der Begründung nur im Vollexport in BT/export/internal/ExportFormatContractTest.java (FR-006, FR-013)
- [X] T003 `ChangeAction.HANDOVER_CORRECTED` in BE/audit/ChangeAction.java, Klasse des Felds in BE/mandate/internal/RetentionFields.java (data-model.md: `change_log.documentsHandoverReason`), Vorgang und Feld in BE/export/internal/ExportFormat.java, Vertrag in specs/005-export-finanzbehoerde/contracts/export-format.md
- [X] T004 [P] Test der Regel (Grenztage, `REQUIRED`, `FORMAT`, `DATE_RANGE`) in BT/mandate/internal/HandoverDatesTest.java
- [X] T005 `HandoverDates` in BE/mandate/internal/HandoverDates.java auslagern (data-model.md: `mandates.documentsHandedOverOn`), `MandateVersions.close` darauf umstellen; `MandateHandoverIT` bleibt unverändert grün (FR-002)

**Checkpoint**: Abschluss verhält sich wie vorher, Vorgangsart und Klasse stehen.

## Phase 3: User Story 1 – Falsches Datum berichtigen (P1) 🎯 MVP

**Goal**: Berichtigung mit Begründung, Nachfrage und Nachweis; der Widerspruch rechnet mit dem neuen Datum.

**Independent Test**: Version 1 mit falschem Datum abschließen, berichtigen, danach einen Widerspruch erfassen, der nur mit
dem richtigen Datum möglich ist.

- [X] T006 [P] [US1] Test in BT/mandate/HandoverCorrectionIT.java: Zeitraum aus `GET`; gültige Berichtigung samt Grenztagen, auch lange nach dem Abschluss und mit geänderter Höchstzahl der Tage; Negativfälle aus contracts/api.md, ohne Bestätigung, veraltete Version; abgewiesen → nichts gespeichert, Sicherheitsereignis ohne Werte; Eintrag mit altem und neuem Datum, Begründung, Benutzer und Zeitpunkt; mehrere Berichtigungen; offene Version 2 und Verwerfen; Rückrollen, wenn das Protokoll scheitert; Tagesgrenze (FR-001 bis FR-003, FR-005, FR-006, FR-015)
- [X] T007 [P] [US1] Test: Widerspruch nach der Berichtigung möglich, nicht mehr möglich und mit Eingang vor dem neuen Datum abgewiesen in BT/mandate/HandoverCorrectionIT.java (FR-008)
- [X] T008 [P] [US1] Test: fremdes, gelöschtes und unbekanntes Mandat in BT/security/ForeignMandateAccessIT.java, Rollen in BT/security/AuthorizationMatrixIT.java, Datum und Begründung nicht in Logs und Ereignissen in BT/security/MarkerValueLeakIT.java (FR-007, FR-011)
- [X] T009 [US1] `HandoverCorrections`, Speicherschritt in `MandateService`, `MandateRepository` und `MandateDocument`, Dauer der Frist nur noch in `MandateDeadlines`, wiederverwendbare Prüfung des Freitexts in `MandateInputValidator` in BE/mandate/internal/ (data-model.md: `mandates.documentsHandedOverOn`, `change_log.documentsHandoverReason`)
- [X] T010 [US1] `HandoverController` mit beiden Endpunkten in BE/mandate/internal/web/HandoverController.java
- [X] T011 [P] [US1] Test des Dialogs in FE/mandates/HandoverCorrectionDialog.test.tsx: Zeitraum, Pflichtfelder, Nachfrage mit altem und neuem Datum und jeder Folge aus contracts/ui.md, Meldungen des Servers am Feld mit erhaltenen Eingaben, Ladefehler, Abbrechen, nichts im Browser-Speicher; Schaltfläche in FE/mandates/MandateDetailPage.test.tsx (FR-004, FR-007)
- [X] T012 [US1] `handoverApi.ts`, `HandoverCorrectionDialog.tsx` und Schaltfläche in `MandateDetailPage.tsx` in FE/mandates/ nach contracts/ui.md
- [X] T013 [US1] Test, dann Hinweis im Dialog „Version abschließen“ in FE/mandates/CloseVersionDialog.test.tsx und HandoverField.tsx (FR-012)

**Checkpoint**: Berichtigung über Oberfläche und Schnittstelle, Widerspruch mit neuem Datum.

## Phase 4: User Story 2 – Auch nach Fristablauf, Kündigung und Archivierung (P2)

**Goal**: Berichtigung, solange das Datum gespeichert ist; nie an Mandaten ohne Datum.

**Independent Test**: Datum an einem gekündigten und einem archivierten Mandat berichtigen; andere Angaben bleiben
unveränderbar.

- [X] T014 [P] [US2] Test in BT/mandate/HandoverCorrectionIT.java: abgelaufene Frist wieder offen, gekündigt, archiviert (Status, Kündigung, Inhalt unverändert, andere Änderung weiter `ARCHIVED`), ohne Datum, übernommen, Version 1 offen, reduziert, eingeschränkt, Löschlauf während der Berichtigung (FR-009, FR-010)
- [X] T015 [P] [US2] Test: Begründung und beide Daten nach der Reduzierung gelöscht in BT/retention/internal/run/ReduceIT.java; Verlauf im Vollexport mit, im Export für die Finanzbehörde ohne Berichtigung in BT/mandate/MandateExportIT.java und BT/export/FullExportIT.java (FR-013)
- [X] T016 [P] [US2] Test: Schaltfläche und Hinweistext bei archivierten, gekündigten, reduzierten und übernommenen Mandaten in FE/mandates/MandateDetailPage.test.tsx
- [X] T017 [US2] Ausnahme für archivierte Mandate in BE/mandate/internal/MandateService.java und Hinweistext in FE/mandates/MandateDetailPage.tsx

**Checkpoint**: Alle Zustände aus data-model.md abgedeckt.

## Phase 5: Polish & Cross-Cutting

- [X] T018 Test, dann mitgelieferte Antwort in backend/src/main/resources/organisation/faq.json anpassen (FR-012) in BT/organisation/internal/FaqDefaultsTest.java
- [X] T019 E2E us59 (US1 und US2) in frontend/e2e/us59-aushaendigung-berichtigen.spec.ts, Testkonto e2e.132 in .github/workflows/ci.yml; vorhandene Abläufe auf geänderte Texte prüfen
- [X] T020 [P] „Geändert durch 039“ in specs/001-mandatsverwaltung/spec.md (FR-017, FR-028, FR-068, FR-071) und data-model.md, specs/033-mandatsanlage-aushaendigung/spec.md (FR-007, FR-009, SC-003, Assumptions, Out of Scope), data-model.md und contracts/ui.md
- [X] T021 [P] README der Module BE/mandate/README.md, BE/audit/README.md und BE/export/README.md, docs/data-retention.md, docs/risk-acceptance.md (R-11, neu R-30), docs/release-notes.md
- [X] T022 security-review.md mit Nachweis je Bedrohung (plan.md T-B1 bis T-B9) in specs/039-aushaendigung-berichtigen/
- [X] T023 `./gradlew -p backend check`, `cd frontend && npm run check`, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py

## Dependencies

- T001 vor T011 und T012. T002 bis T005 vor US1.
- US2 baut auf dem Speicherschritt aus US1 auf (T009).
- FR-014 hat hier keine Aufgabe: Sie gehört zu #83.
- T018 bis T023 zuletzt; T021 vor T022.

## Parallel Example

T002 und T004 (Grundlagen), T006 bis T008 und T011 (US1), T014 bis T016 (US2) betreffen verschiedene Dateien oder
unabhängige Testfälle.

## Implementation Strategy

MVP ist US1. US2 folgt sofort, weil die Zulässigkeit bei archivierten Mandaten im selben Speicherschritt steht. Alles in
einem PR, weil Schnittstelle und Oberfläche zusammen geändert werden müssen.

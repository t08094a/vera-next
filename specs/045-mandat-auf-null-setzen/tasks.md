# Tasks: Gekündigtes Mandat vorzeitig auf 0,00 € setzen

**Input**: Design documents from `/specs/045-mandat-auf-null-setzen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#94](https://github.com/t08094a/vera-next/issues/94)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Auf 0,00 € setzen, US2 Kein Beitrag, US3 Rücknahme, US4 Berichtigungen (spec.md)

Kurzformen: `BE` = backend/src/main/java/de/vera/next, `BT` = backend/src/test/java/de/vera/next, `FE` = frontend/src/features.

## Phase 1: Setup

- [X] T001 OpenAPI 1.46.0 nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api` in frontend/src/shared/api/schema.d.ts

## Phase 2: Foundational

**Purpose**: Die neuen Angaben am Mandat; jeder Leser sieht nur geltende Versionen.

- [X] T002 [P] Test: `zeroVersion` und `liftedVersions` überstehen Speichern, Lesen und jede Kopie; fehlende Felder in altem Bestand; ein Ausschluss übernimmt `zeroVersion` in BT/mandate/internal/MandateDocumentTest.java und BT/mandate/internal/TerminationHistoryTest.java
- [X] T003 [P] Test: Klasse der Felder `versionLifted` und `versionNumber` in BT/mandate/RetentionFieldsTest.java, Vorgang, Aufhebungstag und Grund im Export in BT/export/internal/ExportFormatContractTest.java (FR-018, FR-019)
- [X] T004 `LiftedVersion` (data-model.md: `liftedVersions.number`, `.liftedAt`, `.reason`) und `Termination.zeroVersion` (data-model.md: `termination.zeroVersion`) in BE/mandate/internal/; alle Kopien in MandateDocument.java, MandateService.java, MandateImports.java, MandateRetentionService.java reichen sie weiter, die Löschung entfernt sie
- [X] T005 `latest`, `heads` und `lastClosings` in BE/mandate/internal/MandateVersionStore.java ohne aufgehobene Versionen; Aufrufer MandateVersions.java, PolicyholderChangeService.java, SearchMandates.java, ReviewCandidates.java, web/MandateResponse.java; nächste Nummer aus allen Versionen (FR-013, FR-014)
- [X] T006 `ChangeAction.MANDATE_ZEROED` in BE/audit/ChangeAction.java, `RetentionFields`, `ExportedVersion`, BE/export/internal/ExportFormat.java und ExportWriter.java, Vertrag specs/005-export-finanzbehoerde/contracts/export-format.md

**Checkpoint**: Vorhandenes Verhalten unverändert.

## Phase 3: User Story 1 – Mandat auf 0,00 € setzen (P1) 🎯 MVP

**Goal**: Ein Schritt erzeugt die abgeschlossene Version mit Dokument; danach ist der Versicherungsschein gesperrt.

**Independent Test**: siehe spec.md User Story 1.

- [X] T007 [P] [US1] Test in BT/mandate/ZeroVersionIT.java: Inhalt, Summen, Art, Dokument, vorige Version unverändert, Fotos noch da, Grenztage, jeder 409- und 422-Fall aus contracts/api.md, Sperren von Version und Wechsel, Stammdaten änderbar, zwei Fenster, Protokoll, Tageszähler (FR-001 bis FR-009, FR-018, FR-020)
- [X] T008 [P] [US1] Test: fremdes, gelöschtes, unbekanntes Mandat in BT/security/ForeignMandateAccessIT.java, Rollen in AuthorizationMatrixIT.java, keine Werte in Logs in MarkerValueLeakIT.java (FR-020)
- [X] T009 [P] [US1] Test, dann Satz zum Ende des Schutzes auf Seite 1, auch mit längsten Eingaben, in BT/mandate/internal/document/InsuranceDocumentTest.java und BE/mandate/internal/document/ (FR-008)
- [X] T010 [US1] `ZeroVersions` mit Möglichkeiten und Setzen in BE/mandate/internal/ZeroVersions.java (data-model.md: 0-€-Version `validFrom`), `ContributionFloors` ohne offene Version, `versionStep` speichert die Nummer an der Kündigung, Sperre `ZEROED` in MandateVersions.java und PolicyholderChangeService.java
- [X] T011 [US1] `ZeroVersionController` und `Mandate.zeroVersion` in BE/mandate/internal/web/
- [X] T012 [US1] Test und Umsetzung in FE/mandates/ZeroVersionDialog.tsx, zeroVersionApi.ts, TerminationSection.tsx, VersionBar.tsx, MandateDetailPage.tsx und PolicyholderChangePage.tsx samt Hinweisen zum Beitrag (FR-004, FR-005, FR-007)

**Checkpoint**: Mandat lässt sich auf 0,00 € setzen; die Rücknahme fehlt noch.

## Phase 4: User Story 2 – Kein Beitrag bis Ende Februar (P1)

**Goal**: Weder Datei noch Liste, wenn die 0-€-Version bis zum Stichtag gilt.

**Independent Test**: siehe spec.md User Story 2.

- [X] T013 [P] [US2] Test in BT/contribution/ContributionZeroVersionIT.java: 28.02., 29.02., 01.03., Jahr der Kündigung, ohne Stand am Stichtag, mit und ohne Einzugsermächtigung, Kündigung des Erwerbers, Ausschluss danach, von Hand geleertes Mandat bleibt auf der Liste (FR-010 bis FR-012, SC-002)
- [X] T014 [US2] Auslassen in BE/mandate/internal/ContributionMandatesService.java

## Phase 5: User Story 3 – Kündigung zurücknehmen (P1)

**Goal**: Die vorige Version gilt rückwirkend, die 0-€-Version ist aufgehoben.

**Independent Test**: siehe spec.md User Story 3.

- [X] T015 [P] [US3] Test in BT/mandate/ZeroVersionRevocationIT.java: Inhalt, Summen, Fotos und Stammdaten nach der Rücknahme, Übersicht, Historie, nächste Version Nummer und Vergleich, Suche, Überprüfung, Export, Protokoll; Beitrag in BT/contribution/ContributionZeroVersionIT.java (FR-013, FR-014, FR-018, FR-019, SC-003, SC-004)
- [X] T016 [P] [US3] Test, dann Schonung der Fotos in BT/mandate/ZeroVersionRevocationIT.java und BE/mandate/internal/OrphanPhotoCleanup.java (FR-009)
- [X] T017 [US3] Wiederherstellen in BE/mandate/internal/ZeroVersions.java, `revoke` in MandateTerminations.java, Speichern von Inhalt und Aufhebung in MandateService.java und MandateRepository.java
- [X] T018 [US3] `LIFTED` in BE/mandate/internal/web/VersionController.java, Historie ohne aufgehobene in MandateVersions.java, Aufhebung in MandateExportService.java
- [X] T019 [US3] Test und Umsetzung in FE/mandates/RevocationDialog.tsx, VersionHistory.tsx, MandateVersionPage.tsx (FR-014, FR-017)

## Phase 6: User Story 4 – Irrtümer berichtigen (P2)

**Goal**: Beide Berichtigungen aus 030 behandeln die 0-€-Version richtig.

**Independent Test**: siehe spec.md User Story 4.

- [X] T020 [P] [US4] Test in BT/mandate/ZeroVersionRevocationIT.java: Kündigung irrtümlich; Rücknahme irrtümlich ohne, mit offener und mit späterer Version, danach erneutes Setzen; `revocationUndo.zeroVersion` (FR-015 bis FR-017)
- [X] T021 [US4] `removeErroneous`, `undoRevocation` in BE/mandate/internal/MandateTerminations.java, BE/mandate/internal/web/RevocationUndoResponse.java
- [X] T022 [US4] Test und Umsetzung der Nachfragen in FE/mandates/TerminationSection.tsx (FR-017)

## Phase 7: Polish & Cross-Cutting

- [X] T023 E2E us65 (US1 bis US4) in frontend/e2e/us65-mandat-auf-null-setzen.spec.ts, Testkonten in .github/workflows/ci.yml
- [X] T024 [P] „Geändert durch 045“ in specs/001, 009, 020, 021, 027, 030 und 042
- [X] T025 [P] README von mandate, contribution, export und audit, docs/data-retention.md, docs/operations/security-inventory.md, docs/release-notes.md, docs/adr/0040-mandat-auf-null-setzen.md
- [X] T026 security-review.md mit Nachweis je Bedrohung (plan.md T-N1 bis T-N8); SC-001 mit 100 Positionen gemessen (0,3 s für das Setzen)
- [X] T027 `./gradlew -p backend check`, `cd frontend && npm run check`, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py

## Dependencies

- T001 vor allen Aufgaben der Oberfläche. T002 bis T006 vor US1.
- US1 vor US2, US3 und US4; US4 nach US3 (gleiches Wiederherstellen).
- T023 bis T027 zuletzt; T025 vor T026.

## Parallel Example

T002 und T003, T007 bis T009 sowie T015 und T016 betreffen verschiedene Dateien.

## Implementation Strategy

MVP ist US1, wird aber nicht allein ausgeliefert: Ohne US2 stünde das Mandat auf der Liste, ohne US3 gingen Positionen verloren. Alles
kommt in einem PR.

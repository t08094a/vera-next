# Tasks: Versionierung des Versicherungsscheins

**Input**: Design documents from `/specs/020-versionierung-versicherungsschein/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#54](https://github.com/t08094a/vera-next/issues/54) mit #55, #56

**Tests**: Pflicht nach Konstitution VI/VII (Test-First, alle Testschichten). Jede Aufgabe mit
„Test“ wird vor der zugehörigen Umsetzung geschrieben und muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Version erstellen und abschließen, US2 Stammdaten ohne Version, US3 Historie
  und Versionsliste, US4 Zurücksetzen, US5 Zusammenfassung (spec.md)

## Phase 1: Setup

- [X] T001 E2E-Seeds `e2e.%02g` bis 93 in .github/workflows/ci.yml
- [X] T002 OpenAPI 1.22.0 nach contracts/api.md (vorhandene Codes `ARCHIVED`, `USAGE_LIMIT_EXCEEDED`; Endpunkte, `Mandate.openVersion`/`lastVersion`, `VersionSummary`, `VersionListEntry`, `MandateVersion`, `History`, Fehlercodes, `versionValidFromMonths`) in specs/001-mandatsverwaltung/contracts/openapi.yaml; Frontend-Typen mit `cd frontend && npm run generate:api`
- [X] T003 Test und Umsetzung der Datenbankrechte auf `mandate_versions`: Anwendung `insert`/`find`/`remove`, kein `update`; Löschprozess `find`/`update`/`remove` (research R2) in deploy/mongodb/app-role.js und deploy/mongodb/retention-role.js; Test in backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java

## Phase 2: Foundational

**Purpose**: Netto-Vergleich, Speicherung der Versionen und Test-Helfer; alle Stories brauchen sie
(research R1, R4, R13).

- [X] T004 [P] Test `VersionChangesTest` in backend/src/test/java/de/vera/next/mandate/internal/VersionChangesTest.java: Beispiel aus #54 (V1 neu Pos1–Pos4; V2 entfernt Pos1, ändert Pos3, neu Pos5; V3 entfernt Pos5, ändert Pos2) je Schritt; angelegt und wieder entfernt → kein Eintrag; geändert und zurückgeändert → kein Eintrag; Feldänderungen alt/neu, Gruppenwechsel als Name; Gruppe/Raum/Gebäude neu, umbenannt, entfernt; Einzelwerte, `vatDeductible`, `commercialOperation`, `policyholder.name`, `publicNote`, Gesamtsumme; V1 gegen leer (data-model.md: `VersionSummary.positions`, `VersionSummary.groups`, `VersionSummary.buildings`, `VersionSummary.values`, `VersionSummary.totals`)
- [X] T005 `VersionChanges.between(base, draft)` und `VersionSummary` (Records, `toString()` geschwärzt) in backend/src/main/java/de/vera/next/mandate/internal/VersionChanges.java und VersionSummary.java (research R4)
- [X] T006 [P] Test Speicherung in backend/src/test/java/de/vera/next/mandate/internal/MandateVersionStoreIT.java: einfügen, lesen in Nummernfolge, eindeutig je (`mandateId`, `number`), Entschlüsseln mit falscher Nummer oder falschem Mandat abgewiesen (data-model.md: `MandateVersion.number`, `MandateVersion.content`, `MandateVersion.summary`; FR-021)
- [X] T007 `MandateVersion` (data-model.md: alle Felder von `MandateVersion`), `VersionKind`, `MandateVersionRepository` (insert, find, remove je Mandat; kein update), eindeutiger Index (`mandateId`, `number`) in `MandateIndexes`, Verschlüsselung mit zugeordneten Daten `mandateId`+`number` über `ContentProtection` in backend/src/main/java/de/vera/next/mandate/internal/
- [X] T008 `MandateDocument.openVersion` (data-model.md: `MandateDocument.openVersion`) mit BSON-Abbildung, Klasse TECHNICAL in backend/src/main/java/de/vera/next/mandate/internal/RetentionFields.java; Test-Helfer `closeVersion`/`openVersion` in backend/src/test/java/de/vera/next/mandate/MandateIntegrationSupport.java und frontend/e2e/support/mandates.ts

**Checkpoint**: `VersionChangesTest`, `MandateVersionStoreIT`, `DatabaseRoleIT` grün.

## Phase 3: User Story 1 – Version erstellen und abschließen (Priority: P1) 🎯 MVP

**Goal**: V1 bei der Anlage, „Versicherungsschein aktualisieren“, Abschluss mit „gültig ab“,
Verwerfen, Sperre außerhalb einer Version, wirksamer Stand für Beitrag und Export.

**Independent Test**: Mandat anlegen, Position erfassen, V1 abschließen → Positionen gesperrt;
V2 öffnen, ändern, abschließen → V1 unverändert; V3 öffnen, verwerfen → Stand von V2.

- [X] T009 [P] [US1] Test `MandateVersionsIT` (Teil US1) in backend/src/test/java/de/vera/next/mandate/MandateVersionsIT.java: Anlage → `openVersion` 1; Abschluss V1 mit „gültig ab“ des Mandats; Positionen/Gruppen/Gebäude/Reihenfolge/Fotos ohne offene Version `409 VERSION_NOT_OPEN`; zweites Öffnen `VERSION_ALREADY_OPEN`; „gültig ab“ gestern, nach Grenze, vor Vorversion → `DATE_RANGE`, heute und letzter Tag erlaubt; ohne Änderung `NO_CHANGES`; Verwerfen V2 → Stand V1, V1 nicht verwerfbar (`FIRST_VERSION`); gleichzeitiger Abschluss → einer `STALE_VERSION`; archiviert → keine Version öffnen, offene bleibt (FR-020); `validFrom` des Mandats nach Abschluss von V1 → `VERSION_NOT_OPEN`; fremdes Mandat 404; Änderungsprotokoll mit `VERSION_OPENED`/`VERSION_CLOSED`/`VERSION_DISCARDED` (data-model.md: `MandateVersion.validFrom`, `MandateVersion.kind`, `MandateDocument.openVersion`)
- [X] T010 [US1] `MandateVersions` (öffnen, abschließen in einer Transaktion mit Schnappschuss, Zusammenfassung, Art, Gesamtsummen; verwerfen ab V2) und Anlage mit `openVersion` 1 in backend/src/main/java/de/vera/next/mandate/internal/MandateVersions.java und MandateService.java (research R7, R8; FR-001, FR-002, FR-005, FR-017)
- [X] T011 [US1] Sperre: `MandateService.changeContent` verlangt `openVersion`; `PUT /api/mandates/{id}` weist geänderte Felder des Versicherungsscheins ohne offene Version mit `VERSION_NOT_OPEN` am Feld ab, Stammdaten immer; `validFrom` des Mandats nur bei offener V1, sonst `VERSION_NOT_OPEN` (data-model.md: Abgrenzung Versicherungsschein/Stammdaten, `MandateContent.validFrom`; research R3) in backend/src/main/java/de/vera/next/mandate/internal/MandateService.java
- [X] T012 [P] [US1] Einstellung `versionValidFromMonths` (data-model.md: `sum_limits.versionValidFromMonths`) mit Prüfung, Verlauf `VERSION_VALID_FROM_MONTHS`, veröffentlichter Schnittstelle `VersionRules` in backend/src/main/java/de/vera/next/organisation/ (VersionRules.java, internal/ClearanceLimitValidation.java, OrganisationStore.java, OrganisationService.java, web/); Test in backend/src/test/java/de/vera/next/organisation/SumLimitsIT.java
- [X] T013 [US1] `VersionController` (öffnen, abschließen, verwerfen) und `MandateResponse.openVersion`/`lastVersion` in backend/src/main/java/de/vera/next/mandate/internal/web/ (contracts/api.md); Änderungsgrenze `MANDATE_CHANGE` für alle Vorgänge; Endpunkte in backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java
- [X] T014 [US1] Wirksamer Stand `MandateService.effective()` (research R6; FR-018) für `ContributionMandatesService`, `MandateExportService` (Vollexport mit Entwurf und `entwurf: true`, FR-015) und `MandateDepreciation`; Tests in backend/src/test/java/de/vera/next/contribution/ContributionIT.java und backend/src/test/java/de/vera/next/mandate/MandateExportIT.java (offene V1 fehlt, Entwurf von V2 wirkt nicht; abgeschlossene V2 mit „gültig ab“ in einem Monat wirkt heute nicht, ab dem Stichtag schon; V1 mit „gültig ab“ in der Zukunft zählt erst ab diesem Tag)
- [X] T015 [P] [US1] `VersionBootstrap` (Bestand: abgeschlossene V1 aus aktuellem Inhalt, wiederholbar, eindeutiger Index) mit Test in backend/src/main/java/de/vera/next/mandate/internal/VersionBootstrap.java und backend/src/test/java/de/vera/next/mandate/VersionBootstrapIT.java (research R8)
- [X] T016 [US1] Bestehende Backend-Tests auf abgeschlossene V1 umstellen, wo Beitrag, Export, Aufbewahrung oder Archivierung den wirksamen Stand brauchen (Helfer aus T008), und Seeder mit abgeschlossener V1 in backend/src/localDev/java/de/vera/next/mandate/localdev/LocalRetentionSeeder.java
- [X] T017 [P] [US1] Test und Umsetzung der Versionsleiste und des Abschluss-Dialogs (Status, Entwurf-Kennzeichnung, „Versicherungsschein aktualisieren“, „Version abschließen …“ mit „gültig ab“ ab V2 und Bestätigung, „Version verwerfen …“ ab V2, Hinweis bei V1) in frontend/src/features/mandates/VersionBar.tsx, CloseVersionDialog.tsx, versionsApi.ts (+ .test.tsx) (contracts/ui.md)
- [X] T018 [US1] Sperre in der Oberfläche: ohne offene Version keine Aktionen an Positionen, Gruppen, Räumen, Gebäuden (Hinweis), Felder des Versicherungsscheins im Mandatsformular nur lesbar; Tests in frontend/src/features/mandates/PositionsSection.tsx, MandateForm.tsx, MandateDetailPage.tsx (+ .test.tsx)
- [X] T019 [US1] E2E-Tests für Beitrag, Export, Aufbewahrung und Prüfgrenzen auf abgeschlossene V1 umstellen (Helfer aus T008) in frontend/e2e/

**Checkpoint**: US1 vollständig; Versionen entstehen, sind gesperrt und wirken erst nach Abschluss.

## Phase 4: User Story 2 – Stammdaten ohne Version ändern (Priority: P1)

**Goal**: Stammdaten jederzeit; Stand zum Abschluss in der Version.

**Independent Test**: Nach V1 Anschrift ändern → keine Version; V1 zeigt alte Anschrift; während
offener V2 geändert → V2 trägt die neue.

- [X] T020 [P] [US2] Test in backend/src/test/java/de/vera/next/mandate/MandateVersionsIT.java: Stammdaten ohne offene Version änderbar, keine Version, Änderungsprotokoll; Schnappschuss mit Stammdaten zum Abschluss, auch bei Änderung während offener Version; Beitrag nutzt aktuelle Bankverbindung (data-model.md: `MandateVersion.content`; FR-004)
- [X] T021 [US2] Stammdaten-Weg ohne Sperre bestätigen und Schnappschuss beim Abschluss mit aktuellem Inhalt in backend/src/main/java/de/vera/next/mandate/internal/MandateVersions.java; Hinweis im Mandatsformular, welche Felder ohne Version änderbar sind, in frontend/src/features/mandates/MandateForm.tsx (+ Test)

**Checkpoint**: US1 und US2 vollständig (MVP).

## Phase 5: User Story 3 – Historie je Position und Versionsliste (Priority: P2)

**Goal**: Versionen mit Art, „gültig ab“, Abschluss; Stand einer Version; Historie je Element.

**Independent Test**: Beispiel aus #54 → Historie exakt wie im Issue.

- [X] T022 [P] [US3] Test `VersionHistoryTest` (Beispiel aus #54, Gruppen/Räume/Gebäude umbenannt, entfernte Elemente mit Bezeichnung) in backend/src/test/java/de/vera/next/mandate/internal/VersionHistoryTest.java (data-model.md: Historie)
- [X] T023 [US3] `VersionHistory` aus den Zusammenfassungen in backend/src/main/java/de/vera/next/mandate/internal/VersionHistory.java (research R5; FR-008, FR-009)
- [X] T024 [US3] `GET …/versions`, `GET …/versions/{number}`, `GET …/history` mit Lesezugriff (ADR 0007) in backend/src/main/java/de/vera/next/mandate/internal/web/VersionController.java; Tests in backend/src/test/java/de/vera/next/mandate/MandateVersionsIT.java (Besitz, Lesezugriff, Stand einer Version mit Stammdaten zum Abschluss; FR-012, FR-022)
- [X] T025 [US3] Abschnitt „Versionen“ (Liste, aufklappbare Zusammenfassung, „Ansehen“ nur lesbar, mit Summen samt Kennzeichnung netto/brutto (018) und Hinweisen der Prüfgrenzen (013) dieser Version, FR-016; „gilt ab …“ für künftige Versionen, FR-012) und Historie an der Position in frontend/src/features/mandates/VersionHistory.tsx, MandateVersionPage.tsx, PositionsSection.tsx, Route in frontend/src/app/Router.tsx (+ Tests) (contracts/ui.md)

**Checkpoint**: US3 vollständig.

## Phase 6: User Story 4 – Zurücksetzen (Priority: P2)

**Goal**: Position, Gruppe, Raum, Gebäude auf den Stand zu Beginn der Version.

**Independent Test**: Position zweimal ändern, zurücksetzen → Stand zu Beginn, nicht in der
Vorschau; neue entfernt; entfernte wiederhergestellt.

- [X] T026 [P] [US4] Test in backend/src/test/java/de/vera/next/mandate/MandateVersionsIT.java: Zurücksetzen geänderter, neuer, entfernter Position; Gruppe mit Positionen; Raum, Gebäude; unbekannt/fremd/unverändert → `NOT_CHANGED`; ohne offene Version `VERSION_NOT_OPEN`; Änderungsprotokoll `VERSION_ITEM_RESET` (FR-010)
- [X] T027 [US4] Zurücksetzen in backend/src/main/java/de/vera/next/mandate/internal/MandateVersions.java und `POST …/versions/open/reset` in web/VersionController.java (research R7)
- [X] T028 [US4] Kennzeichen „neu“/„geändert“, „Zurücksetzen“, Liste „In dieser Version entfernt“ mit „Wiederherstellen“ in frontend/src/features/mandates/PositionsSection.tsx (+ Test) (contracts/ui.md)

**Checkpoint**: US4 vollständig.

## Phase 7: User Story 5 – Änderungszusammenfassung (Priority: P2)

**Goal**: Vorschau vor dem Abschluss, gespeichert und abrufbar.

**Independent Test**: angelegt und entfernt, geändert und zurückgeändert, eine echte Änderung →
Vorschau nennt nur die echte; nach Abschluss unverändert abrufbar.

- [X] T029 [P] [US5] Test in backend/src/test/java/de/vera/next/mandate/MandateVersionsIT.java: `Mandate.openVersion.preview` netto; gespeicherte Zusammenfassung gleich der Vorschau beim Abschluss; danach unveränderlich (FR-011)
- [X] T030 [US5] Vorschau in `MandateResponse.openVersion.preview` über `VersionChanges` in backend/src/main/java/de/vera/next/mandate/internal/web/MandateResponse.java
- [X] T031 [US5] Vorschau im Abschluss-Dialog (neu, entfernt, geändert mit Feldern alt → neu, Gruppen/Räume/Gebäude, Werte, Gesamtsumme, Art) in frontend/src/features/mandates/CloseVersionDialog.tsx und VersionSummaryView.tsx (+ Tests)

**Checkpoint**: alle Stories vollständig.

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T032 [P] Aufbewahrung und Löschung: Kürzung der Schnappschüsse und Zusammenfassungen (nicht pflichtige Felder), Löschung mit dem Mandat (X+11, Fehlanlage, Widerspruch), erneute Löschung nach Wiederherstellung, eingeschränkte Verarbeitung in backend/src/main/java/de/vera/next/mandate/internal/MandateRetentionService.java und MandateService.java; Tests in backend/src/test/java/de/vera/next/retention/internal/run/ReduceIT.java, EraseIT.java, RestoreRunIT.java, backend/src/test/java/de/vera/next/mandate/ErroneousDeletionIT.java und ObjectionIT.java (FR-014; data-model.md „Aufbewahrung“)
- [X] T033 [P] Export: `versionen[]` mit Zusammenfassung (Finanzbehörde nur pflichtige Einträge), Vollexport mit Entwurf in backend/src/main/java/de/vera/next/export/internal/ExportFormat.java und ExportWriter.java; Tests in backend/src/test/java/de/vera/next/export/internal/ExportFormatContractTest.java (FR-015)
- [X] T034 [P] Feld „gültig ab höchstens … Monate“ in frontend/src/features/admin/SumLimitsPage.tsx (+ Test); Label im Verlauf in frontend/src/features/admin/OrganisationPage.tsx
- [X] T035 [P] Vorbelegung „Erste Abschreibung zum“ nach „gültig ab“ der offenen Version (research R11) in frontend/src/features/mandates/PositionForm.tsx (+ Test)
- [X] T036 E2E `us39-versionierung.spec.ts` (Konto `e2e.93`): Anlage, V1 abschließen, Sperre, Stammdaten ändern, V2 mit Zurücksetzen und Vorschau, abschließen, Historie, V3 verwerfen in frontend/e2e/us39-versionierung.spec.ts
- [X] T037 [P] Doku: ADR docs/adr/0020-versionierung-des-versicherungsscheins.md; Modul-README backend/src/main/java/de/vera/next/mandate/README.md; Hinweise „ergänzt durch 020“ in specs/001-mandatsverwaltung/spec.md, specs/004-aufbewahrung-loeschung/spec.md, specs/005-export-finanzbehoerde/spec.md, specs/009-sepa-einzug/spec.md; docs/data-retention.md (Versionen in Speicherdauer und Auskunftsverfahren, FR-022); Abschnitt „Feature 020“ in docs/release-notes.md
- [X] T038 Sicherheitsprüfung gegen T-V1 bis T-V9 aus plan.md in specs/020-versionierung-versicherungsschein/security-review.md; `MarkerValueLeakIT` um Version, Zusammenfassung und Historie erweitern in backend/src/test/java/de/vera/next/security/MarkerValueLeakIT.java (FR-021)
- [X] T039 Volle Prüfung: `cd frontend && npm run check`, `cd backend && ../gradlew check`, ganze E2E-Suite auf frischem Stack (Konten bis `e2e.93`), Abläufe 3–9 aus specs/020-versionierung-versicherungsschein/quickstart.md

## Dependencies & Execution Order

- T002 (OpenAPI, Typen) vor allen Frontend-Aufgaben; T003 vor T006.
- Phase 2: T004 → T005; T006 → T007; T008 nach T007.
- US1: T009 → T010 → T011 → T013; T012 parallel; T014 nach T010; T016 nach T014; T017/T018 nach T013; T019 nach T016.
- US2 nach US1 (gleiche Dienste). US3, US4, US5 nach US1, untereinander unabhängig (alle berühren `MandateVersionsIT` und `VersionController`, daher nacheinander).
- Polish nach den Stories; T036 nach US1–US5.

## Parallel Examples

```text
Phase 2: T004 VersionChangesTest | T006 MandateVersionStoreIT
US1:     T009 MandateVersionsIT | T012 Einstellung | T015 Bootstrap | T017 Versionsleiste
US3:     T022 VersionHistoryTest
Polish:  T032 Aufbewahrung | T033 Export | T034 Prüfgrenzen | T035 Abschreibung | T037 Doku
```

## Implementation Strategy

MVP = Phase 2 + US1 + US2: Versionen entstehen, sind gesperrt, wirken erst nach Abschluss, und
Stammdaten bleiben frei. Danach US3 (Nachvollziehbarkeit), US5 (Vorschau) und US4 (Zurücksetzen),
dann Aufbewahrung, Export, E2E und Doku. Ein PR für das Feature; wegen der Testanpassungen (T016,
T019) lohnt ein Review nach US1.

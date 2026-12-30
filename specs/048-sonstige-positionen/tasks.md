# Tasks: „Sonstige“ Positionen vorschlagen und auswerten

**Input**: Design documents from `/specs/048-sonstige-positionen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#90](https://github.com/t08094a/vera-next/issues/90)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt**: `MandateRepository`, `BM/office`, Dokumente (#73, #75 laufen parallel).

## Phase 1: Setup

- [x] T001 Zugänge `e2e.150`, `e2e.151`, `e2eadmin.36` in .github/workflows/ci.yml: gemeinsame Endwerte `VERA_SEED_EXTRA_ACCOUNTS` 155 und `VERA_SEED_EXTRA_ADMINS` 37.
- [x] T002 Schnittstelle nach contracts/api.md in API (1.50.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.

## Phase 2: Foundational

- [x] T003 Test in BT/audit/DatabaseRoleIT.java, danach Rechte für `position_template_proposals` und `position_assignments` in deploy/mongodb/app-role.js (data-model.md).
- [x] T004 Test in BT/security/{AuthorizationMatrixIT,HttpSurfaceIT}.java (Geschäftsführer und Administrator ja, Schreibkraft und Vertrauensperson nein, auch lesend; `/vorschlaege` erreichbar), danach Regeln vor `/api/office/**` in BM/identity/internal/SecurityConfiguration.java, Seiten in BM/web/internal/FrontendRoutes.java (FR-005, T-S1).
- [x] T005 [P] `OTHER_POSITIONS_READ` in BM/audit/SecurityEventType.java, `TEMPLATE_PROPOSAL` und `OTHER_POSITIONS_READ` in BM/shared/UsageKind.java und BM/web/internal/MongoUsageLimiter.java mit Tests (FR-023, FR-024).
- [x] T006 Test BT/mandate/FreePositionsIT.java (FR-013, data-model.md „FreePositions“): laufende, gekündigte, abgelaufene, archivierte, gekürzte, eingeschränkte Mandate, offene Version, Vorlage, freie Gruppe, unlesbares Mandat, `isFree`, `kept`; danach BM/mandate/FreePositions.java und BM/mandate/internal/FreePositionsService.java.

**Checkpoint**: Rechte und Lese-Schnittstelle stehen.

## Phase 3: User Story 1 - Freie Position für alle vorschlagen (Priority: P1) 🎯 MVP

**Goal**: Haken im Formular, Vorschlag gemeinsam mit der Position.

**Independent Test**: Mit und ohne Haken anlegen; nur die erste Position steht unter „Meine Vorschläge“.

- [x] T007 [US1] Test BT/catalog/PositionProposalsIT.java, Teil Vertrauensperson (FR-001 bis FR-004, T-S6, T-S7, T-S9): anlegen, bearbeiten ohne weitere Änderung, mit Vorlage, zweiter offener, zugeordnet, freie Gruppe, Regeln der Vorlage, `togetherOrNotAtAll`, Grenze, Liste, zurückziehen, fremd und unbekannt gleich.
- [x] T008 [US1] BM/mandate/PositionProposed.java, `proposeTemplate` in BM/mandate/internal/web/PositionInput.java, Prüfung und Veröffentlichung in BM/mandate/internal/{MandatePositions,MandateService}.java (research R2), bis die Teile von T007 zum Speichern übersetzen.
- [x] T009 [US1] BM/catalog/internal/{Proposal,ProposalStore,ProposalRecorder,OwnProposals}.java nach data-model.md „Sammlung `position_template_proposals`“ (`openPositionId`, `status`, `reason`, `expiresAt`), Indizes in TemplateIndexes, BM/catalog/internal/web/ProposalController.java, bis T007 grün ist.
- [x] T010 [US1] Test in BT/mandate/PositionTemplateIT.java, danach `PositionTemplates` um Zuordnung und offenen Vorschlag erweitern, `GET /api/mandates/{id}/positions/{positionId}/template` in BM/mandate/internal/web/PositionController.java, BM/catalog/internal/TemplateDirectory.java (FR-003, FR-019).
- [x] T011 [P] [US1] Tests, danach Haken und Stand in FS/features/mandates/PositionForm.tsx, `proposeTemplate` in backend/src/main/resources/mandate/draft-fields.json, FS/features/mandates/{OwnProposalsPage.tsx,proposalsApi.ts}, Route `/vorschlaege` in FS/app/Router.tsx (contracts/ui.md).

**Checkpoint**: Vorschläge entstehen und lassen sich zurückziehen.

## Phase 4: User Story 2 - Über Vorschläge entscheiden (Priority: P1)

**Goal**: Annehmen, zusammenführen, ablehnen; die Vertrauensperson erfährt es.

**Independent Test**: Drei Vorschläge je anders entscheiden; Auswahlliste und Hinweis prüfen.

- [x] T012 [US2] Test BT/catalog/PositionProposalsIT.java, Teil Entscheidung (FR-005 bis FR-012, FR-022, T-S1, T-S8, T-S10): beide Rollen, Schreibkraft, annehmen mit und ohne Änderung, gleiche Vorlage, voller Katalog, zusammenführen, zurückgezogene Vorlage, ablehnen, `reasonRules`, `simultaneousDecisions`, gelöschte Position, Verlauf, Ereignis, Zahl, Hinweis und Bestätigung, Name der Vorschlagenden, Ablauf.
- [x] T013 [US2] BM/catalog/internal/{AssignmentStore,ProposalDecisions}.java nach data-model.md „Sammlung `position_assignments`“, `PROPOSAL_*` in TemplateHistory, Rollenprüfung in Author, BM/catalog/internal/web/OfficeProposalController.java, Abhängigkeiten in BM/catalog/package-info.java, bis T012 grün ist.
- [x] T014 [P] [US2] Tests, danach FS/features/office/{ProposalListPage,ProposalDecision,ProposalsMenuLink}.tsx, FS/features/office/proposalsApi.ts, FS/features/mandates/ProposalNotice.tsx, je eine Ergänzung in FS/app/{Layout,Router}.tsx und MandateListPage.tsx, neue Aktionen in FS/features/admin/PositionTemplateHistory.tsx (contracts/ui.md).

**Checkpoint**: Der Weg vom Vorschlag zur Vorlage ist geschlossen.

## Phase 5: User Story 3 - Alle „Sonstigen“ auswerten (Priority: P2)

**Goal**: Freie Positionen über alle Mandate, gleiche und ähnliche beieinander.

**Independent Test**: Künstliche Mandate anlegen, Zeilen nachrechnen.

- [x] T015 [P] [US3] Test BT/catalog/internal/TitleGroupsTest.java (FR-014, FR-015, T-S13, data-model.md „Zeile der Auswertung“), danach BM/catalog/internal/TitleGroups.java.
- [x] T016 [US3] Test BT/catalog/OtherPositionsIT.java, Teil Auswertung (FR-013, FR-016, FR-023, T-S1, T-S2, T-S4): Zeilen, Rollen, `withoutReferences`, Protokoll vor Ausgabe, ohne Protokoll keine Daten, Grenze; BT/catalog/OtherPositionsLoadIT.java (SC-004).
- [x] T017 [US3] BM/catalog/internal/OtherPositions.java und BM/catalog/internal/web/OtherPositionsController.java, bis T016 grün ist.
- [x] T018 [P] [US3] Tests, danach FS/features/office/{OtherPositionsPage.tsx,otherPositionsApi.ts} mit Route und Verweis (contracts/ui.md).

**Checkpoint**: Die Auswertung ist nutzbar.

## Phase 6: User Story 4 - Freie Positionen einer Vorlage zuordnen (Priority: P2)

**Goal**: Zeilen zuordnen und die Zuordnung aufheben, ohne ein Mandat zu ändern.

**Independent Test**: Zwei Zeilen zuordnen, Mandate vorher und nachher vergleichen.

- [x] T019 [US4] Test BT/catalog/OtherPositionsIT.java, Teil Zuordnung (FR-017 bis FR-022, T-S5): vorhandene und neue Vorlage, andere Summe, zurückgezogene Vorlage, verschwundene Zeile, 101 Zeilen, `mandatesUnchanged`, offenes Formular bleibt gültig, „Zugeordnet“, aufheben, Verlauf, Ereignis; BT/mandate Vollexport nennt die Vorlage, Finanzbehörde nicht.
- [x] T020 [US4] Zuordnen und Aufheben in BM/catalog/internal/OtherPositions.java und OtherPositionsController, `POSITIONS_ASSIGNED` und `ASSIGNMENTS_REMOVED` in TemplateHistory, BM/mandate/internal/MandateExportService.java, bis T019 grün ist.
- [x] T021 [US4] Test BT/catalog/AssignmentCleanupIT.java (FR-026, T-S12), danach BM/catalog/internal/AssignmentCleanup.java (research R9).
- [x] T022 [P] [US4] Tests, danach FS/features/office/AssignmentDialog.tsx und „Zugeordnet“ in OtherPositionsPage.tsx (contracts/ui.md).

**Checkpoint**: Alle Stories sind nutzbar.

## Phase 7: Abschluss

- [x] T023 E2E frontend/e2e/us68-sonstige-positionen.spec.ts (SC-001 bis SC-003, SC-005): vorschlagen, annehmen, Hinweis, auswerten, zuordnen, Schreibkraft abgewiesen, axe und 320 Bildpunkte, Browser-Speicher.
- [x] T024 [P] docs/adr/0043-sonstige-positionen.md, Nachtrag in docs/adr/0007-read-access-log.md; README in BM/catalog und BM/mandate; specs/001 (FR-015, contracts/modules.md), specs/037 (Verweis auf #90).
- [x] T025 [P] docs/release-notes.md, docs/data-retention.md, docs/risk-acceptance.md (R-38), docs/operations/security-inventory.md, docs/operations/atlas-rolle-veraapp.md.
- [x] T026 BT/security/MarkerValueLeakIT.java um Vorschlag, Begründung und Auswertung ergänzen (FR-025, T-S11); specs/048-sonstige-positionen/security-review.md: Threat Model gegen Umsetzung prüfen.
- [x] T027 `./gradlew -p backend check`, `npm run check` in frontend, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py, us68 und berührte E2E-Tests lokal nach quickstart.md.

## Dependencies

- T001 bis T006 vor allem anderen. US1 vor US2. US3 braucht nur T006. US4 braucht `AssignmentStore` (T013) und US3.
- T027 zuletzt.

## Parallel Example

- Phase 2: T005 neben T004. US1: T011 neben T009. US2: T014 neben T013. US3: T015 und T018. US4: T022 neben T020. Abschluss: T024, T025.

## Implementation Strategy

US1 und US2 sind der nutzbare Kern, US3 und US4 räumen den Bestand auf. Ausgeliefert wird alles in einem PR.

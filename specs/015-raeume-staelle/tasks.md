# Tasks: Räume, Ställe und Gruppen als Untergruppen

**Input**: Design documents from `/specs/015-raeume-staelle/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/

**Tests**: Pflicht nach Konstitution VI/VII (Test-First, alle Testschichten).

## Phase 1: Setup

- [X] T001 OpenAPI auf 1.18.0 heben: Operationen `createPositionGroup`, `updatePositionGroup`, `deletePositionGroup`, Schemas `PositionGroupInput`, `PositionGroup`, `GroupKind`, Felder `Mandate.positionGroups`, `PositionInput.groupId`, `Position.groupId` und Fehlercodes laut contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml; `npm run generate:api` für frontend/src/shared/api/schema.d.ts

## Phase 2: Foundational

- [X] T002 [P] Test `PositionGroupTest` (Konstruktor, Werte fürs Änderungsprotokoll, `GroupKind.allowedFor(insuredSum)`) in backend/src/test/java/de/vera/next/mandate/internal/PositionGroupTest.java
- [X] T003 `GroupKind` mit Summen je Wert (data-model.md: GroupKind; research R2) und `PositionGroup` (data-model.md: PositionGroup.id, .insuredSum, .kind, .name, .sortOrder, .createdAt) in backend/src/main/java/de/vera/next/mandate/internal/GroupKind.java und PositionGroup.java
- [X] T004 `MandateContent.groups` (data-model.md: MandateContent.groups; fehlt → leer), `withGroups`, `values()` um `groups.<id>.*`; `Position.groupId` (data-model.md: Position.groupId) inkl. `putValues` und `with…`-Methoden in backend/src/main/java/de/vera/next/mandate/internal/MandateContent.java, Position.java, PositionDraft.java; Lesen alter Inhalte ohne Felder per Test in MandateContentTest
- [X] T005 Aufbewahrung (research R7): `groups.*.insuredSum|kind|name`, `positions.*.groupId` wie Titel, `groups.*.sortOrder` wie Sortierreihenfolge in backend/src/main/java/de/vera/next/mandate/internal/RetentionFields.java (+ RetentionFieldsTest)

**Checkpoint**: Datenmodell steht, alte Mandate lesbar.

## Phase 3: User Story 1 - Häusliches Inventar nach Räumen (P1) 🎯 MVP

**Goal**: Räume unter Summe 4 anlegen, Positionen zuordnen, gruppierte Anzeige mit Zwischensumme.

**Independent Test**: zwei Räume, je zwei Positionen; Zwischensummen stimmen, Summe 4 unverändert.

- [X] T006 [P] [US1] Test `PositionGroupValidatorTest` (Art je Summe, Einzelwerte → `GROUPS_NOT_ALLOWED`, Bezeichnung `REQUIRED`/`LENGTH`/`INVALID_CHARACTERS`, Sortierreihenfolge) in backend/src/test/java/de/vera/next/mandate/internal/validation/PositionGroupValidatorTest.java
- [X] T007 [US1] Gruppenprüfung (umgesetzt als `PositionValidator.validateGroup`) mit Regeln aus research R6 (data-model.md: PositionGroup.kind, .name, .sortOrder) in backend/src/main/java/de/vera/next/mandate/internal/validation/PositionGroupValidator.java
- [X] T008 [P] [US1] Test `MandatePositionGroupsIT`: anlegen, `DUPLICATE` (ohne Groß-/Kleinschreibung), `TOO_MANY` bei 51, fremdes Mandat 404, veraltete Version 409, Änderungsprotokoll, Position mit `groupId` zuordnen, `GROUP_NOT_IN_SUM` bei fremder Summe/unbekannter ID in backend/src/test/java/de/vera/next/mandate/MandatePositionGroupsIT.java
- [X] T009 [US1] Dienst `MandatePositionGroups.add` über `MandateService.changeContent` in backend/src/main/java/de/vera/next/mandate/internal/MandatePositionGroups.java
- [X] T010 [US1] Zuordnung prüfen in `MandatePositions.add/update` (research R4) in backend/src/main/java/de/vera/next/mandate/internal/MandatePositions.java; `PositionInput.groupId` in validation/PositionValidator.java und web/PositionInput.java
- [X] T011 [US1] `PositionGroupController` (POST), `PositionGroupInput`, `PositionGroupResponse`, `MandateResponse.positionGroups`, `PositionResponse.groupId` in backend/src/main/java/de/vera/next/mandate/internal/web/
- [X] T012 [P] [US1] Test `positionGroups.test.ts` (Gruppieren je Summe, Reihenfolge, Zwischensumme, „ohne Raum“/„ohne Gruppe“, Bezeichnung mit Art) in frontend/src/features/mandates/positionGroups.test.ts
- [X] T013 [US1] `positionGroups.ts` (Gruppierung, Zwischensummen, Arten und Texte je Summe) (einschließlich der Anfragen, statt eigener `positionGroupsApi.ts`) in frontend/src/features/mandates/
- [X] T014 [US1] Dialog `PositionGroupForm.tsx` (Art, Bezeichnung vorbelegt, Sortierreihenfolge, Fehlertexte) und Schaltfläche „Raum oder Gruppe hinzufügen“ mit Auswahl der Summe (contracts/ui.md) in frontend/src/features/mandates/PositionGroupForm.tsx, PositionsSection.tsx (+ PositionGroups.test.tsx)
- [X] T015 [US1] Auswahl der Gruppe im Positionsformular, geleert bei Summenwechsel, in frontend/src/features/mandates/PositionForm.tsx (+ Test in PositionsSection.test.tsx)
- [X] T016 [US1] Gruppierte Liste mit Zwischensummen in PositionsSection.tsx und Detailseite/Druckansicht in frontend/src/features/mandates/MandateDetailPage.tsx (+ MandateDetailPage.test.tsx)

**Checkpoint**: US1 vollständig nutzbar.

## Phase 4: User Story 2 - Ställe und freie Gruppen unter anderen Summen (P1)

**Goal**: Ställe unter 2a, freie Gruppen unter 1, 2a–2c und 3.

**Independent Test**: zwei Ställe unter 2a und eine freie Gruppe unter 3; Anzeige und Summen.

- [X] T017 [P] [US2] Tests für Stallarten unter 2a, `GENERAL` unter allen Summen mit Positionen, Raumart unter 2a → `KIND_NOT_ALLOWED` in PositionGroupValidatorTest.java und MandatePositionGroupsIT.java
- [X] T018 [US2] Arten je Summe im Dialog (Raumarten/Stallarten + „Gruppe“, nur „Gruppe“ → Auswahl ausgeblendet) in frontend/src/features/mandates/PositionGroupForm.tsx (+ Test)
- [X] T019 [US2] Summe 2 Zwischensumme (012) unverändert mit Gruppen unter 2a–2c prüfen in frontend/src/features/mandates/sumGroups.test.ts

## Phase 5: User Story 3 - Ordnen, verschieben, löschen (P2)

**Goal**: Gruppen umbenennen, ordnen, löschen ohne Verlust von Positionen.

**Independent Test**: Gruppe mit drei Positionen löschen → Positionen stehen ohne Gruppe.

- [X] T020 [P] [US3] Tests in MandatePositionGroupsIT: ändern (Bezeichnung, Art, Sortierreihenfolge, `IMMUTABLE` bei Summenwechsel), löschen leer, löschen mit Positionen ohne Bestätigung → `CONFIRMATION_REQUIRED`, mit Bestätigung → Positionen ohne Gruppe, Summen gleich
- [X] T021 [US3] `MandatePositionGroups.update/remove` (research R5) und PUT/DELETE in PositionGroupController.java
- [X] T022 [US3] Bearbeiten und Löschen mit Bestätigungsdialog in frontend/src/features/mandates/PositionsSection.tsx (+ Test)

## Phase 6: Polish

- [X] T023 [P] Export: `gruppen` und `positionen[].gruppe` in backend/src/main/java/de/vera/next/export/internal/ExportGroups.java und ExportPositions.java (+ ExportFormatContractTest) und specs/005-export-finanzbehoerde/contracts/export-format.md
- [X] T024 [P] `AuthorizationMatrixIT` um die drei Operationen
- [X] T025 E2E `us34-raeume-staelle.spec.ts` (Konto e2e.88) in frontend/e2e/ und Konten in .github/workflows/ci.yml bis 88
- [X] T026 [P] docs/release-notes.md (Feature 015), Modul-README mandate falls vorhanden
- [X] T027 security-review.md (T-G1 bis T-G6) in specs/015-raeume-staelle/
- [ ] T028 Abgleich Raum- und Stallarten mit den Vorlagen und einem Mandat der Sicherung auf „buero“ (SC-001)
- [X] T029 Volle Prüfung: `../gradlew check`, `npm run check`, quickstart.md

## Dependencies & Execution Order

- Phase 1 → Phase 2 → US1 → US2 (baut auf Validator und Dialog auf) → US3 → Polish.
- [P]-Aufgaben einer Phase berühren verschiedene Dateien.

## Parallel Example: User Story 1

```text
T006 PositionGroupValidatorTest | T008 MandatePositionGroupsIT | T012 positionGroups.test.ts
```

## Implementation Strategy

MVP = Phase 1–3 (Räume unter Summe 4). Danach US2 (weitere Summen), US3 (Pflege), Polish. Ein PR
für das ganze Feature.

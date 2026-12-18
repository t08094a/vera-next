# Tasks: Standardgruppen im Häuslichen Inventar, eigene Räume und Gebäude

**Input**: Design documents from `/specs/016-hausrat-standardgruppen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: Pflicht nach Konstitution VI/VII (Test-First, alle Testschichten). Jede Aufgabe mit
„Test“ wird vor der zugehörigen Umsetzung geschrieben und muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Standardgruppen, US2 weitere Räume, US3 Gebäude (spec.md)

## Phase 1: Setup

- [X] T001 OpenAPI auf 1.19.0 heben laut contracts/api.md: Operationen `createBuilding`, `updateBuilding`, `deleteBuilding`, `reorderHousehold`, Schemas `BuildingInput`, `Building`, `HouseholdOrderInput`, Feld `Mandate.buildings`, `PositionGroup.buildingId`, `PositionGroupInput.buildingId`, `GroupKind` um `HOUSEHOLD_MISC`/`HOUSEHOLD_NON_OWNER`, Fehlercodes in specs/001-mandatsverwaltung/contracts/openapi.yaml; danach `npm run generate:api` für frontend/src/shared/api/schema.d.ts

## Phase 2: Foundational

**Purpose**: Datenmodell und Normalisierung alter Inhalte; alle Stories bauen darauf auf.

- [X] T002 [P] Test `BuildingTest` (`toString()` ohne Werte, `putValues` mit `buildings.<id>.name|position`) in backend/src/test/java/de/vera/next/mandate/internal/BuildingTest.java
- [X] T003 [P] Test `MandateContentNormalizationTest` mit gespeicherten Inhalten vor 010, aus 010 und aus 015: erstes Gebäude „Wohnhaus“ mit `FIRST_BUILDING_ID` und zwei Standardgruppen mit aus Gebäude-ID und Art abgeleiteten IDs, fehlende Standardgruppe eines weiteren Gebäudes wird ergänzt und hat bei zwei Lesevorgängen dieselbe ID, Räume ohne `buildingId` → erstes Gebäude, Räume aus 015 einmal nach Sortierreihenfolge/Bezeichnung/Anlagezeit geordnet und `sortOrder` geleert (Invariante 7), Positionen unter 4 ohne `groupId` → `HOUSEHOLD_MISC` des ersten Gebäudes, keine Position fällt weg, Summe 4 gleich (SC-002), zweimal normalisieren ändert nichts (auch nicht die Reihenfolge), `values()` von altem und normalisiertem Inhalt erzeugen keine Scheineinträge (T-B9), „erstes Gebäude“ = erster Eintrag der Liste `buildings`, `groups.<id>.position` je Raum in backend/src/test/java/de/vera/next/mandate/internal/MandateContentNormalizationTest.java
- [X] T004 [P] Test-Ergänzung `PositionGroupTest`: `PositionGroup.standardGroupId` liefert für dieselbe Gebäude-ID und Art immer dieselbe 22-stellige Base64url-ID, für andere Gebäude oder Art eine andere; `GroupKind.isStandard()`, Standardarten nur unter `householdContents`, `putValues` mit `groups.<id>.buildingId` in backend/src/test/java/de/vera/next/mandate/internal/PositionGroupTest.java
- [X] T005 `GroupKind` um `HOUSEHOLD_MISC` und `HOUSEHOLD_NON_OWNER` mit fester Bezeichnung und `isStandard()` (data-model.md: GroupKind; research R2) in backend/src/main/java/de/vera/next/mandate/internal/GroupKind.java
- [X] T006 `PositionGroup.buildingId` und `GroupDraft.buildingId` (data-model.md: PositionGroup.buildingId), `PositionGroup.standardGroupId(buildingId, kind)` (data-model.md: PositionGroup.id für Standardgruppen; research R3), `putValues` um `groups.<id>.buildingId` in backend/src/main/java/de/vera/next/mandate/internal/PositionGroup.java und GroupDraft.java
- [X] T007 [P] `Building` (data-model.md: Building.id, Building.name, Building.createdAt; kein Sortierfeld) und `BuildingDraft` in backend/src/main/java/de/vera/next/mandate/internal/Building.java und BuildingDraft.java
- [X] T008 `MandateContent.buildings` (data-model.md: MandateContent.buildings), `MAX_BUILDINGS`, `withBuildings`, `withHouseholdOrder` (research R13), `values()` um `buildings.<id>.name|position` und `groups.<id>.position` und Normalisierung im kompakten Konstruktor nach den Invarianten 1–7 von data-model.md (research R3); angelegte Standardgruppen tragen die feste Bezeichnung ihrer Art und keine Sortierreihenfolge (data-model.md: PositionGroup.name, PositionGroup.sortOrder für Standardgruppen) in backend/src/main/java/de/vera/next/mandate/internal/MandateContent.java; alle Aufrufe des Konstruktors (u. a. Mandat anlegen) bleiben gültig
- [X] T009 Aufbewahrung (research R10): `buildings.*.name`, `buildings.*.position`, `groups.*.buildingId` und `groups.*.position` aufbewahrungspflichtig, ID-Ersetzung für `buildings.` in backend/src/main/java/de/vera/next/mandate/internal/RetentionFields.java; `withoutNotMandatory` übernimmt `buildingId` und die Reihenfolge von Gebäuden und Räumen in MandateRetentionService.java; Tests in backend/src/test/java/de/vera/next/mandate/RetentionFieldsTest.java
- [X] T010 Test-Ergänzung `MandatePositionGroupsIT`: GET auf ein neues und ein altes Mandat (Inhalt aus 015) liefert `buildings` mit genau einem Gebäude „Wohnhaus“, `positionGroups` mit `buildingId` unter 4 in Listenreihenfolge und die zwei Standardgruppen in backend/src/test/java/de/vera/next/mandate/MandatePositionGroupsIT.java
- [X] T011 Antworten: `BuildingResponse`, `MandateResponse.buildings` (in ihrer Reihenfolge), `PositionGroupResponse.buildingId`, `positionGroups` in Listenreihenfolge in backend/src/main/java/de/vera/next/mandate/internal/web/

**Checkpoint**: Jedes Mandat hat ein Gebäude mit zwei Standardgruppen; alte Mandate lesbar, Summen und Reihenfolge der Räume gleich.

## Phase 3: User Story 1 - Standardgruppen sind in jedem Mandat da (P1) 🎯 MVP

**Goal**: Unter Summe 4 stehen ohne Zutun „Sonstiges häusliches Inventar“ und „Nicht Hauseigent. o. häusliches Inventar“; sie nehmen Positionen auf und lassen sich weder löschen noch umbenennen.

**Independent Test**: neues und altes Mandat öffnen; zwei Standardgruppen, kein Gebäude sichtbar, Positionen ohne Raum in „Sonstiges häusliches Inventar“, Summe 4 gleich; Ändern/Löschen einer Standardgruppe abgelehnt.

- [X] T012 [P] [US1] Test-Ergänzung `MandatePositionsIT`: Position unter 4 ohne `groupId` → `HOUSEHOLD_MISC` des ersten Gebäudes; Wechsel einer Position nach 4 ohne `groupId` ebenso; Zuordnung zu `HOUSEHOLD_NON_OWNER`; Mandat mit altem Inhalt liefert Standardgruppen und gleiche Summe 4 in backend/src/test/java/de/vera/next/mandate/MandatePositionsIT.java
- [X] T013 [P] [US1] Test-Ergänzung `MandatePositionGroupsIT`: `PUT`/`DELETE` auf eine Standardgruppe → `group`/`STANDARD_GROUP`; Anlegen mit Standardart → `kind`/`KIND_NOT_ALLOWED` in backend/src/test/java/de/vera/next/mandate/MandatePositionGroupsIT.java
- [X] T014 [US1] `groupId` unter 4 setzen, wenn sie fehlt (research R6; data-model.md: Position.groupId) in backend/src/main/java/de/vera/next/mandate/internal/MandatePositions.java
- [X] T015 [US1] Standardgruppen sperren: `MandatePositionGroups.update/remove` → `STANDARD_GROUP`; `PositionValidator.validateGroup` lehnt Standardarten ab (data-model.md: GroupKind) in backend/src/main/java/de/vera/next/mandate/internal/MandatePositionGroups.java und validation/PositionValidator.java
- [X] T016 [P] [US1] Test-Ergänzung `positionGroups.test.ts`: Summe 4 mit einem Gebäude flach (Räume, dann `HOUSEHOLD_MISC`, dann `HOUSEHOLD_NON_OWNER`), kein „ohne Raum“ unter 4, „ohne Gruppe“ unter anderen Summen unverändert, Bezeichnungen der Standardgruppen, `kindsFor` ohne Standardarten in frontend/src/features/mandates/positionGroups.test.ts
- [X] T017 [US1] `positionGroups.ts`: Standardarten mit Bezeichnungen, Reihenfolge der Teile unter 4, `ungroupedLabel` nur noch für andere Summen, `kindsFor` ohne Standardarten in frontend/src/features/mandates/positionGroups.ts
- [X] T018 [US1] Positionsliste: Summe 4 immer gelistet, Standardgruppen ohne „Bearbeiten“/„Löschen“ (contracts/ui.md) in frontend/src/features/mandates/PositionsSection.tsx (+ PositionGroups.test.tsx)
- [X] T019 [US1] Positionsformular unter 4: Auswahl ohne „ohne Raum“, vorbelegt mit „Sonstiges häusliches Inventar“ des ersten Gebäudes, auch beim Wechsel der Summe nach 4, in frontend/src/features/mandates/PositionForm.tsx (+ neuer Test frontend/src/features/mandates/PositionForm.test.tsx)
- [X] T020 [US1] Druck (research R8, contracts/ui.md „Druck“): Klasse für Räume und Standardgruppen ohne Positionen unter 4, ausgeblendet unter `@media print`; Summe 4 ohne Positionen druckt nur „4. Häusliches Inventar: 0,00 €“; Aktionsschaltflächen im Druck ausgeblendet; andere Summen wie 015, in frontend/src/print.css und frontend/src/features/mandates/PositionsSection.tsx (+ Test der Klassen in PositionsSection.test.tsx)
- [X] T021 [US1] Tests aus 015, die „ohne Raum“ erwarten, auf „Sonstiges häusliches Inventar“ umstellen in frontend/src/features/mandates/PositionGroups.test.tsx, positionGroups.test.ts und frontend/e2e/us34-raeume-staelle.spec.ts

**Checkpoint**: US1 vollständig nutzbar; Mandate mit einem Gebäude sehen aus wie im Altsystem.

## Phase 4: User Story 2 - Weitere Räume hinzufügen (P1)

**Goal**: Räume neben den Standardgruppen anlegen, per Drag & Drop ordnen (neu ans Ende) und Positionen zwischen Räumen und Standardgruppen verschieben.

**Independent Test**: drei Räume anlegen, den letzten per Drag & Drop an den Anfang ziehen, einen vierten anlegen (steht als letzter Raum); Position aus „Sonstiges häusliches Inventar“ in einen Raum verschieben, Summe 4 gleich; Raum „Sonstiges häusliches Inventar“ abgelehnt.

- [X] T022 [P] [US2] Test-Ergänzung `PositionGroupValidatorTest`: `buildingId` (data-model.md: PositionGroup.buildingId) unter 4 fehlt → `REQUIRED`, unter anderen Summen gesetzt → `NOT_ALLOWED`, ungültiges Format abgelehnt; `sortOrder` unter 4 → `NOT_ALLOWED`, unter anderen Summen wie 015; `HouseholdOrderInput` mit unbekannten Feldern, leerer Gebäudeliste, mehr als 20 Gebäuden oder mehr als 50 Räumen je Gebäude abgelehnt in backend/src/test/java/de/vera/next/mandate/PositionGroupValidatorTest.java
- [X] T023 [P] [US2] Test-Ergänzung `MandatePositionGroupsIT`: unbekanntes Gebäude → `UNKNOWN_BUILDING`; Raum „sonstiges häusliches inventar“ → `DUPLICATE`; 50 Räume plus Standardgruppen erlaubt, 51. Raum → `TOO_MANY`; neuer Raum steht als letzter Raum seines Gebäudes; Position aus Standardgruppe in Raum verschieben, Summe 4 gleich in backend/src/test/java/de/vera/next/mandate/MandatePositionGroupsIT.java
- [X] T024 [P] [US2] Test `MandateHouseholdOrderIT` (ein Gebäude): Räume umordnen → Reihenfolge gespeichert, Protokoll `groups.<id>.position`; `rooms`/`NOT_A_PERMUTATION` bei fehlendem, doppeltem, fremdem Raum oder Standardgruppe; `buildings`/`NOT_A_PERMUTATION` bei falschem Gebäude; fremdes Mandat 404, veraltete Version 409; Summe 4 unverändert in backend/src/test/java/de/vera/next/mandate/MandateHouseholdOrderIT.java
- [X] T025 [US2] `buildingId`- und `sortOrder`-Regeln in `PositionValidator.validateGroup`, `validateHouseholdOrder`, `PositionGroupInput.buildingId` (data-model.md: PositionGroup.buildingId, PositionGroup.sortOrder unter 4 leer) und `HouseholdOrderInput` in backend/src/main/java/de/vera/next/mandate/internal/validation/PositionValidator.java, web/PositionGroupInput.java und web/HouseholdOrderInput.java
- [X] T026 [US2] `MandatePositionGroups.add/update`: Gebäude muss existieren, neuer Raum ans Ende der Räume seines Gebäudes, Raum mit neuer `buildingId` ans Ende der Räume des neuen Gebäudes (FR-006b), Eindeutigkeit je Gebäude unter 4 (research R5), Grenze von 50 ohne Standardgruppen (research R7) in backend/src/main/java/de/vera/next/mandate/internal/MandatePositionGroups.java
- [X] T027 [US2] Dienst `MandateHouseholdOrder.reorder` über `MandateService.changeContent` mit `MandateContent.withHouseholdOrder` (data-model.md: MandateContent.buildings; research R13) in backend/src/main/java/de/vera/next/mandate/internal/MandateHouseholdOrder.java und `HouseholdOrderController` (`PUT /api/mandates/{mandateId}/household-order`) in web/HouseholdOrderController.java
- [X] T028 [P] [US2] Test `householdOrder.test.ts` (reine Funktion, research R13): Raum auf obere/untere Kante eines anderen Raums desselben Gebäudes ergibt die neue Reihenfolge, Ablegen am alten Platz ergibt keine Änderung (keine Anfrage), Ablegen auf eine Standardgruppe setzt den Raum als letzten Raum davor, Ergebnis nennt jedes Gebäude und jeden Raum genau einmal; Ergänzung `positionGroups.test.ts` (Räume in Listenreihenfolge, `reorderHousehold` baut die vollständige Gliederung) in frontend/src/features/mandates/
- [X] T029 [P] [US2] Test `useHouseholdDrag.test.tsx` mit gemocktem Element-Adapter von Pragmatic Drag and Drop: Räume werden mit ihrem Ziehgriff als `draggable` und als `dropTargetForElements` angemeldet, Standardgruppen nicht; beim Unmount wieder abgemeldet; das Ablegen im Monitor ruft `reorderHousehold` mit dem Ergebnis von `householdOrder.ts` auf, bei unveränderter Reihenfolge keine Anfrage in frontend/src/features/mandates/useHouseholdDrag.test.tsx
- [X] T030 [US2] Abhängigkeiten `@atlaskit/pragmatic-drag-and-drop` und `@atlaskit/pragmatic-drag-and-drop-hitbox` in frontend/package.json und package-lock.json aufnehmen; dabei Lizenz (Apache-2.0), Unterabhängigkeiten und `npm audit` prüfen und das Ergebnis in specs/016-hausrat-standardgruppen/research.md R13 nachtragen
- [X] T031 [US2] Reine Funktion `householdOrder.ts` (mit `reorderWithEdge`) und Anbindung `useHouseholdDrag.ts` (`draggable`, `dropTargetForElements`, `monitorForElements`, `attachClosestEdge`, Aufräumen beim Unmount) in frontend/src/features/mandates/; Einfügestelle als CSS-Klasse in einer gebündelten CSS-Datei, keine eingebetteten Stile; `reorderHousehold` in positionGroups.ts
- [X] T032 [US2] Räume mit Ziehgriff und „Nach oben“/„Nach unten“ (contracts/ui.md „Reihenfolge von Gebäuden und Räumen“; gesperrt beim Speichern, 409 → Mandat neu laden), Standardgruppen ohne Griff; Ziehgriffe, Pfeilschaltflächen und Einfügestelle im Druck ausgeblendet (frontend/src/print.css) in frontend/src/features/mandates/PositionsSection.tsx (+ PositionsSection.test.tsx)
- [X] T033 [US2] Raumdialog unter 4: sendet `buildingId` des einzigen Gebäudes, kein Feld „Sortierreihenfolge“, keine Standardarten, Fehlertext `DUPLICATE` „Diese Bezeichnung gibt es in diesem Gebäude schon.“ in frontend/src/features/mandates/PositionGroupForm.tsx und positionGroups.ts (+ PositionGroups.test.tsx)

**Checkpoint**: US1 + US2 decken das Altsystem ab, Räume per Drag & Drop geordnet.

## Phase 5: User Story 3 - Weitere Gebäude hinzufügen (P2)

**Goal**: Weitere Gebäude mit eigenen Standardgruppen, neu immer am Ende; ab zwei Gebäuden Gliederung nach Gebäuden; Gebäude und Räume über Gebäude hinweg per Drag & Drop; Gebäude löschen.

**Independent Test**: zweites Gebäude anlegen (steht am Ende), Räume und Positionen zuordnen, Anzeige je Gebäude mit Zwischensumme; Gebäude per Drag & Drop vor „Wohnhaus“ ziehen, Raum in das andere Gebäude ziehen; zweites Gebäude löschen → Gebäudeebene verschwindet.

- [X] T034 [P] [US3] Test `BuildingValidatorTest`: Bezeichnung (data-model.md: Building.name) `REQUIRED`/`LENGTH`/`INVALID_CHARACTERS` inkl. Skript- und Steuerzeichen, unbekannte Felder in `BuildingInput` abgelehnt in backend/src/test/java/de/vera/next/mandate/BuildingValidatorTest.java
- [X] T035 [P] [US3] Test `MandateBuildingsIT`: anlegen mit zwei Standardgruppen und am Ende der Liste, `DUPLICATE` (ohne Groß-/Kleinschreibung), 21. Gebäude → `TOO_MANY`, ändern, löschen leer, löschen mit Positionen ohne Bestätigung → `CONFIRMATION_REQUIRED`, mit Bestätigung → Räume, Standardgruppen, Positionen und Fotos weg, Summe 4 kleiner; letztes Gebäude → `LAST_BUILDING`; Löschen des ersten Gebäudes → das nächste ist erstes; fremdes Mandat 404, unbekanntes Gebäude 404, veraltete Version 409; Änderungsprotokoll `buildings.<id>.*`; gleicher Raumname in zwei Gebäuden erlaubt; Raum per `buildingId` verschieben → Positionen wandern mit, Raum steht als letzter im neuen Gebäude in backend/src/test/java/de/vera/next/mandate/MandateBuildingsIT.java
- [X] T036 [P] [US3] Test-Ergänzung `MandateHouseholdOrderIT` (mehrere Gebäude): Gebäude umordnen, Protokoll `buildings.<id>.position`, danach Position ohne `groupId` → „Sonstiges häusliches Inventar“ des neuen ersten Gebäudes; Raum in anderes Gebäude an bestimmte Stelle → Raum mit Positionen dort, beide Gebäudezwischensummen ändern sich, Summe 4 gleich; Position einer Standardgruppe und einem Raum des zweiten Gebäudes zuordnen (FR-008) → angenommen, beide Gebäudezwischensummen ändern sich, Summe 4 gleich; gleicher Raumname im Zielgebäude → `name`/`DUPLICATE`; drittes Gebäude nach dem Umordnen am Ende in backend/src/test/java/de/vera/next/mandate/MandateHouseholdOrderIT.java
- [X] T037 [US3] `PositionValidator.validateBuilding` (data-model.md: Building.name) und `BuildingInput` in backend/src/main/java/de/vera/next/mandate/internal/validation/PositionValidator.java und web/BuildingInput.java
- [X] T038 [US3] Dienst `MandateBuildings.add` (ans Ende, mit zwei Standardgruppen mit fester Bezeichnung und `standardGroupId`; data-model.md: PositionGroup.name für Standardgruppen)`/update/remove` über `MandateService.changeContent`, Fotos nach erfolgreicher Änderung löschen (research R4; data-model.md: MandateContent.buildings, Zustandsänderungen) in backend/src/main/java/de/vera/next/mandate/internal/MandateBuildings.java; `MandateHouseholdOrder.reorder` prüft beim Wechsel eines Raums die Eindeutigkeit im Zielgebäude
- [X] T039 [US3] `BuildingController` (POST, PUT, DELETE mit `confirmContentsDeleted`) in backend/src/main/java/de/vera/next/mandate/internal/web/BuildingController.java
- [X] T040 [P] [US3] Test `buildings.test.ts` (Anfragen, Fehlertexte) und Ergänzung `positionGroups.test.ts` (mehrere Gebäude: Abschnitte in Reihenfolge, Zwischensumme je Gebäude, zurück zu flach bei einem Gebäude) und `householdOrder.test.ts` (Gebäude auf Kante eines anderen Gebäudes, Raum in anderes Gebäude zwischen zwei Räume und in ein Gebäude ohne Räume) in frontend/src/features/mandates/
- [X] T041 [US3] `buildings.ts` (API und Texte) und Gliederung nach Gebäuden in `positionGroups.ts` in frontend/src/features/mandates/
- [X] T042 [US3] Dialog `BuildingForm.tsx` mit Hinweis beim zweiten Gebäude und Schaltfläche „Gebäude hinzufügen“ (contracts/ui.md) in frontend/src/features/mandates/BuildingForm.tsx und PositionsSection.tsx (+ BuildingForm.test.tsx)
- [X] T043 [US3] Gebäudeabschnitte mit Ziehgriff und „Nach oben“/„Nach unten“, Räume über Gebäude hinweg ziehbar (contracts/ui.md „Reihenfolge von Gebäuden und Räumen“), „Bearbeiten“/„Löschen“ (nur bei mehreren Gebäuden), Bestätigung mit Anzahl Räume und Positionen, Druckklasse für Gebäude ohne Positionen, Ziehgriffe und Pfeilschaltflächen der Gebäude im Druck ausgeblendet, in frontend/src/features/mandates/PositionsSection.tsx (+ PositionsSection.test.tsx)
- [X] T044 [US3] Raumdialog: Auswahl „Gebäude“ bei mehreren Gebäuden, beim Anlegen vorbelegt mit dem ersten Gebäude, beim Ändern mit dem Gebäude des Raums; Ändern verschiebt den Raum ans Ende des neuen Gebäudes, in frontend/src/features/mandates/PositionGroupForm.tsx (+ PositionGroups.test.tsx)
- [X] T045 [US3] Positionsformular: Auswahl gegliedert nach Gebäude (`optgroup`), Gebäudebezeichnung mit `<script>` wird als Text gezeigt (T-B7), in frontend/src/features/mandates/PositionForm.tsx (+ PositionForm.test.tsx)

**Checkpoint**: Alle Stories nutzbar.

## Phase 6: Polish & Cross-Cutting

- [X] T046 [P] Export (research R9): `gebaeude` in der Reihenfolge der Gebäude, `gruppen[].gebaeude` mit Räumen in ihrer Reihenfolge, `positionen[].gebaeude`, Arten `SONSTIGES_HAUSRAT`/`NICHT_HAUSEIGENTUM` in backend/src/main/java/de/vera/next/export/internal/ExportGroups.java und ExportPositions.java; Tests in ExportFormatContractTest.java und MandateExportIT.java; Beschreibung in specs/005-export-finanzbehoerde/contracts/export-format.md
- [X] T047 [P] `AuthorizationMatrixIT` um `createBuilding`, `updateBuilding`, `deleteBuilding`, `reorderHousehold` in backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java
- [X] T048 [P] `MandateModuleTest` ergänzen: Gebäude anlegen, ändern und löschen sowie Reihenfolge im Hausrat ändern über die Dienste des Moduls `mandate` (`MandateBuildings`, `MandateHouseholdOrder`), andere Module ersetzt; Änderungsprotokoll und Verschlüsselung werden aufgerufen (Konstitution VII) in backend/src/test/java/de/vera/next/mandate/MandateModuleTest.java
- [X] T049 E2E `us35-gebaeude-standardgruppen.spec.ts` (Konto e2e.89): US1 Standardgruppen und Position darin, US2 Raum anlegen, Räume per Drag & Drop mit der Maus und per „Nach oben“ umordnen, Position verschieben, US3 zweites Gebäude (am Ende), Gebäude umordnen, Raum ins andere Gebäude ziehen, Gebäude löschen; Ziehen mit Playwright `dragTo` (Drag & Drop des Browsers in Chromium); Druck mit `emulateMedia({ media: 'print' })` (leere Teile unsichtbar) in frontend/e2e/us35-gebaeude-standardgruppen.spec.ts; Konten in .github/workflows/ci.yml bis 89
- [X] T050 [P] ADR „Gebäude, Standardgruppen, Normalisierung beim Lesen und Drag & Drop mit Pragmatic Drag and Drop“ in docs/adr/0017-gebaeude-und-standardgruppen.md; Modul-README in backend/src/main/java/de/vera/next/mandate/README.md; docs/release-notes.md (Feature 016, Hinweis auf `gruppen`/`gebaeude` im Export)
- [X] T051 security-review.md (T-B1 bis T-B10) in specs/016-hausrat-standardgruppen/security-review.md
- [X] T052 Abgleich mit dem Altsystem auf „buero“ (SC-004): Mandat der Sicherung mit Gebäude im Raumnamen nacherfassen, Zwischensumme je Raum und Summe 4 vergleichen; dabei SC-005 (zweites Gebäude mit drei Räumen in unter 2 Minuten) messen; Ergebnis in specs/016-hausrat-standardgruppen/research.md (R12) nachtragen
- [X] T053 Volle Prüfung: `../gradlew check`, `npm run check`, Schritte aus specs/016-hausrat-standardgruppen/quickstart.md

## Phase 7: Nachtrag – Namenskonflikt bei Räumen (Jochen 2026-12-18, FR-007, FR-007a)

**Goal**: Räume mit identischen Namen sind erlaubt; VERA weist an den Räumen und im Raumdialog auf den Namenskonflikt hin.

**Independent Test**: zweiten Raum „Küche“ im selben Gebäude anlegen → Hinweis im Dialog, gespeichert, Hinweis an beiden Räumen; einen umbenennen → Hinweis weg.

- [X] T054 [P] [US2] Test-Ergänzung: zweiter Raum „Küche“ im selben Gebäude angenommen (`MandatePositionGroupsIT`); Raum mit der Bezeichnung einer Standardgruppe weiter `DUPLICATE`; Raum per `buildingId` oder `reorderHousehold` in ein Gebäude mit gleichnamigem Raum angenommen (`MandateBuildingsIT`, `MandateHouseholdOrderIT`); Gruppen anderer Summen weiter eindeutig in backend/src/test/java/de/vera/next/mandate/
- [X] T055 [US2] `MandatePositionGroups.requireUniqueName`: unter `householdContents` nur gegen die Standardgruppen des Gebäudes prüfen (research R5); Namensprüfung in `MandateHouseholdOrder` entfernen in backend/src/main/java/de/vera/next/mandate/internal/
- [X] T056 [P] [US2] Test `positionGroups.test.ts` (`conflictingRoomIds`: gleiche Bezeichnung ohne Groß-/Kleinschreibung im selben Gebäude, nicht über Gebäude hinweg, nicht unter anderen Summen) und `PositionGroups.test.tsx` (Hinweis an beiden Räumen, Hinweis im Raumdialog, Speichern möglich) in frontend/src/features/mandates/
- [X] T057 [US2] `conflictingRoomIds` in positionGroups.ts, Hinweis in PositionsSection.tsx (`role="status"`, im Druck ausgeblendet über frontend/src/print.css) und im Raumdialog PositionGroupForm.tsx (contracts/ui.md „Namenskonflikt“)
- [X] T058 [P] Doku: OpenAPI-Beschreibungen (specs/001-mandatsverwaltung/contracts/openapi.yaml), specs/005-export-finanzbehoerde/contracts/export-format.md, docs/release-notes.md, Modul-README, security-review.md (T-B5)
- [X] T060 [US2] Nur das Zieh-Symbol „⠿“ ist ziehbar, die Abschnitte sind nur noch Ziele, damit der Text der Positionen markierbar bleibt (Befund der Code-Review); `iconRef` in frontend/src/features/mandates/useHouseholdDrag.ts, Symbol in PositionsSection.tsx, Test in useHouseholdDrag.test.tsx, E2E `us35`
- [X] T059 Volle Prüfung: `../gradlew check`, `npm run check`, E2E `us34` und `us35`

## Dependencies & Execution Order

- Phase 1 → Phase 2 → US1 → US2 → US3 → Polish.
- US2 braucht `buildingId` aus Phase 2 und die gesperrten Standardgruppen aus US1 (T015).
- US3 braucht die Eindeutigkeit je Gebäude und die Reihenfolge aus US2 (T025–T027, T031) und die Liste aus US1 (T017, T018).
- T030 (Abhängigkeiten installieren) vor T029, weil der Test Module der Bibliothek mockt; T028 und T029 (Tests) vor T031 (Code).
- T021 vor T049 (us34 läuft im selben E2E-Lauf).
- [P]-Aufgaben einer Phase berühren verschiedene Dateien.

## Parallel Examples

```text
Phase 2: T002 BuildingTest | T003 MandateContentNormalizationTest | T004 PositionGroupTest | T007 Building.java
US1:     T012 MandatePositionsIT | T013 MandatePositionGroupsIT | T016 positionGroups.test.ts
US2:     T022 PositionGroupValidatorTest | T023 MandatePositionGroupsIT | T024 MandateHouseholdOrderIT | T028 householdOrder.test.ts | T029 useHouseholdDrag.test.tsx
US3:     T034 BuildingValidatorTest | T035 MandateBuildingsIT | T036 MandateHouseholdOrderIT | T040 buildings.test.ts
Polish:  T046 Export | T047 AuthorizationMatrixIT | T050 Doku
```

## Implementation Strategy

MVP = Phase 1–3 (Standardgruppen, bestehende Mandate ohne Umstellung). Danach US2 (Räume neben
Standardgruppen, Drag & Drop), US3 (Gebäude), Polish. Ein PR für das ganze Feature; die
Normalisierung (T003, T008) zuerst und einzeln prüfen, weil sie jedes Mandat beim Lesen betrifft.

# Tasks: Summen nur aus Positionen

**Input**: Design documents from `/specs/017-summen-aus-positionen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#98](https://github.com/t08094a/vera-next/issues/98)

**Tests**: Pflicht nach Konstitution VI/VII (Test-First, alle Testschichten). Jede Aufgabe mit
„Test“ wird vor der zugehörigen Umsetzung geschrieben und muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Summen folgen immer den Positionen, US2 Mandatsformular ohne Eingabe der
  Summen 1 bis 4 (spec.md)

## Phase 1: Setup

- [X] T001 OpenAPI auf 1.20.0 heben laut contracts/api.md: Beschreibungen von `MandateInput.insuredSums`, `Mandate.positions`, `Mandate.content`; `COMPUTED_FROM_POSITIONS` in der 422-Beschreibung von `POST /api/mandates` und `PUT /api/mandates/{mandateId}` in specs/001-mandatsverwaltung/contracts/openapi.yaml; danach `npm run generate:api` für frontend/src/shared/api/schema.d.ts (nur Beschreibungen, kein Typ ändert sich)

## Phase 2: Foundational

**Purpose**: Berechnung der Summen und Testdaten, die nach 017 noch möglich sind. Beide Stories
bauen darauf auf. Ohne umgestellte Test-Helfer scheitern nach T003/T012 fast alle Tests, die
Mandate anlegen (plan.md: Risiken).

- [X] T002 [P] Test `PositionSumsTest` umschreiben: `apply` setzt jede Positionssumme ohne Positionen auf `0.00`, auch wenn der Eingangswert ≠ 0 ist (data-model.md: InsuredSums.harvestValue, InsuredSums.deadStock, InsuredSums.deadStockCommercial, InsuredSums.deadStockSingleItems, InsuredSums.livestock, InsuredSums.householdContents); Summen mit Positionen = Σ Betrag × Anzahl mit zwei Nachkommastellen; Einzelwerte bleiben unverändert (data-model.md: InsuredSums.precautionaryCover, InsuredSums.fireBrigadeCosts, InsuredSums.clearanceAndSalvageCosts); `POSITION_SUMS` und `SINGLE_VALUES` disjunkt, zusammen `FIELDS`; Fälle für 015/016: alle Positionen unter 4 in mehreren Gebäuden zählen in backend/src/test/java/de/vera/next/mandate/PositionSumsTest.java
- [X] T003 `InsuredSums.POSITION_SUMS` mit den Feldern aus data-model.md: InsuredSums.harvestValue, InsuredSums.deadStock, InsuredSums.deadStockCommercial, InsuredSums.deadStockSingleItems, InsuredSums.livestock, InsuredSums.householdContents (Regel „Σ Betrag × Anzahl, ohne Positionen 0.00“) in backend/src/main/java/de/vera/next/mandate/internal/MandateContent.java; `PositionSums.apply` setzt alle Positionssummen aus den Positionen, ohne Positionen `0.00`; `PositionSums.computed` und seine Aufrufer entfernen; Javadoc von `PositionSums` und `MandateContent` (`@param insuredSums`) auf 017 FR-001 umstellen (research R1) in backend/src/main/java/de/vera/next/mandate/internal/PositionSums.java
- [X] T004 Backend-Test-Helfer (research R8, Umsetzung 2026-12-19): `MandateTestData.valid()` mit `0.00` für die sechs Positionssummen; die Gesamtsumme 3400.00 tragen die Einzelwerte 5 bis 7 (2000 / 1300.80 / 99.20, Aufräumungskosten unter jedem erlaubten Höchstanteil). Ein eigener Positions-Helfer war nicht nötig: Tests, die Summen 1 bis 4 ≠ 0 brauchen, legen ihre Positionen schon selbst an (Prinzip VIII) in backend/src/test/java/de/vera/next/mandate/MandateTestData.java
- [X] T005 Backend-Tests auf T004 umgestellt: Erwartungen an die alten Summen 1 bis 4 von `valid()` durch Einzelwerte ersetzt (`CreateMandateIT`, `MandateInputValidationTest`, `ExportContentIT`, `MandateExportIT` inkl. Verlauf über `precautionaryCover`, `UpdateMandateIT` Szenarien 5/6 über Einzelwerte, `MandatePositionsIT` inkl. 0,00 nach Entfernen der letzten Position, `MarkerValueLeakIT` Markerwert in `precautionaryCover`), `RetentionTestMandates` mit `0.00` für 1 bis 4 und `ReduceIT` entsprechend; `TotalSumsTest` und `ClearanceCapTest` prüfen reine Rechenfunktionen und bleiben unter backend/src/test/java/de/vera/next/
- [X] T006 [P] E2E-Helfer (research R8): `createMandate` in frontend/e2e/support/session.ts und die Mandats-Helfer in frontend/e2e/support/mandates.ts legen das Mandat mit `0.00` für 1 bis 4 an und danach je Summe ≠ 0 eine Position (Betrag, Anzahl 1; unter 1 mit Erntewert-Eingaben aus 014), damit Gesamtsummen in us21, us31, us32 gleich bleiben

**Checkpoint**: `PositionSumsTest` grün; die übrigen Backend-Tests legen Summen nur noch über
Positionen an und sind mit dem Stand vor T012 grün.

## Phase 3: User Story 1 - Summen 1 bis 4 folgen immer den Positionen (Priority: P1) 🎯 MVP

**Goal**: Die Summen 1 bis 4 sind nach jeder Speicherung die Summe ihrer Positionen, ohne
Positionen 0,00 €, auch nach Löschen über Raum, Gruppe oder Gebäude. Ein abweichender Wert über
die API wird abgelehnt; bestehende Mandate zeigen die berechneten Summen.

**Independent Test**: Positionen unter 2a und 4 anlegen, dann einzeln, über einen Raum und über
ein Gebäude löschen bzw. nach 2b verschieben → 2a und 4 zeigen 0,00 €, Gesamtsumme fällt;
`PUT`/`POST` mit abweichender Summe → 422 `COMPUTED_FROM_POSITIONS`.

- [X] T007 [P] [US1] Test-Ergänzung `MandatePositionsIT`: letzte Position unter 2a löschen → `insuredSums.deadStock` = `0.00`, `totalSumNew` fällt um ihren Betrag, `totalSumPrevious` = alter Wert (US1 Szenario 1, 001 FR-019; data-model.md: TotalSums.totalSumNew, TotalSums.totalSumPrevious); einzige Position unter 2a nach 2b verschieben → 2a `0.00`, 2b = Betrag × Anzahl (US1 Szenario 3) in backend/src/test/java/de/vera/next/mandate/MandatePositionsIT.java
- [X] T008 [P] [US1] Test-Ergänzung `MandatePositionGroupsIT`: Raum unter 4 bzw. Gruppe unter 2a mit den letzten Positionen löschen → Summe `0.00` (US1 Szenario 2, SC-004) in backend/src/test/java/de/vera/next/mandate/MandatePositionGroupsIT.java
- [X] T009 [P] [US1] Test-Ergänzung `MandateBuildingsIT`: zweites Gebäude mit den letzten Positionen unter 4 löschen → `householdContents` = `0.00`; mit verbleibenden Positionen im ersten Gebäude deren Summe (US1 Szenario 2) in backend/src/test/java/de/vera/next/mandate/MandateBuildingsIT.java
- [X] T010 [P] [US1] Test-Ergänzung `CreateMandateIT`: `POST` mit `householdContents: "1.00"` → 422, Feldfehler `insuredSums.householdContents` / `COMPUTED_FROM_POSITIONS`, nichts angelegt, keine Beträge in der Antwort; mehrere abweichende Summen → ein Feldfehler je Summe; alle sechs `0.00` mit Einzelwerten 5 bis 7 → 201; abweichende Summe und Aufräumungskosten über dem Höchstbetrag → nur `COMPUTED_FROM_POSITIONS` (Reihenfolge research R4; data-model.md: InsuredSums.householdContents Eingabe) in backend/src/test/java/de/vera/next/mandate/CreateMandateIT.java
- [X] T011 [P] [US1] Test-Ergänzung `UpdateMandateIT`: Summe mit Positionen ≠ Summe der Positionen → 422 `COMPUTED_FROM_POSITIONS`; Summe ohne Positionen ≠ `0.00` → 422 (bisher erlaubt, US1 Szenario 4, SC-002); veraltete Version → `STALE_VERSION` vor der Summenprüfung (T-S2); Einzelwerte weiter änderbar (FR-004); Umrechnung auf optierend (`positionsVatRate`, 008/010 FR-030): Summen mit Positionen müssen den umgerechneten Positionen entsprechen, Summen ohne Positionen `0.00` (sonst `COMPUTED_FROM_POSITIONS`), Einzelwerte frei; Tests, die freies Erfassen einer Summe ohne Positionen erwartet haben (010 US1 Szenario 2), entfernen oder umkehren in backend/src/test/java/de/vera/next/mandate/UpdateMandateIT.java
- [X] T012 [US1] `requireSumsOfPositions` prüft alle `POSITION_SUMS` gegen `PositionSums.totals`, fehlende Summe = `0.00`; `create` ruft es mit leerer Positionsliste vor `ClearanceCap.require` auf (research R3, R4; Eingaberegel von data-model.md: InsuredSums.harvestValue, InsuredSums.deadStock, InsuredSums.deadStockCommercial, InsuredSums.deadStockSingleItems, InsuredSums.livestock, InsuredSums.householdContents) in backend/src/main/java/de/vera/next/mandate/internal/MandateService.java
- [X] T013 [P] [US1] Test `StoredContentTest` (neu): gespeicherter Inhalt mit `deadStock` ≠ 0 ohne Positionen → nach `withSumsFromPositions()` `0.00`, `totalSumNew` berechnet, `totalSumPrevious` = gespeichertes `totalSumNew` (data-model.md: TotalSums.totalSumNew, TotalSums.totalSumPrevious; research R2); bereits berechneter Inhalt bleibt gleich (`equals`, gleiche Gesamtsummen); `values()` von altem und neu berechnetem Inhalt eines berechneten Mandats ohne Unterschied (keine Scheineinträge); Einzelwerte unverändert in backend/src/test/java/de/vera/next/mandate/internal/StoredContentTest.java
- [X] T014 [US1] `StoredContent.withSumsFromPositions()` (Inhalt über `withPositions(positions())`, Gesamtsummen über `totals.afterChange`; data-model.md: TotalSums.totalSumNew, TotalSums.totalSumPrevious; mit Javadoc: Zweck, Rückgabe, keine Seiteneffekte) in backend/src/main/java/de/vera/next/mandate/internal/StoredContent.java; `ContentProtection.decrypt` gibt das Ergebnis zurück, `decryptRaw` bleibt unverändert (research R2) in backend/src/main/java/de/vera/next/mandate/internal/ContentProtection.java
- [X] T015 [P] [US1] Test-Ergänzung `ContributionIT` und `MandateExportIT`: nach Löschen der letzten Position einer Summe nennen Beitragsliste bzw. Export die neue Gesamtsumme bzw. `0.00` für die Summe (FR-007, T-S5) in backend/src/test/java/de/vera/next/contribution/ContributionIT.java und backend/src/test/java/de/vera/next/mandate/MandateExportIT.java
- [X] T016 [P] [US1] Reduziertes Mandat mit Positionen behält seine Summen 1 bis 4 (Betrag und Anzahl aufbewahrungspflichtig, data-model.md: Zustände; T-S4); umgesetzt als Unit-Test `reducedMandateKeepsSums` (`MandateRetentionService.withoutNotMandatory` + `withSumsFromPositions`) in backend/src/test/java/de/vera/next/mandate/internal/StoredContentTest.java, weil die Testinhalte von `ReduceIT` keine Positionen haben; `ReduceIT` prüft jetzt einen Einzelwert

**Checkpoint**: US1 über die API vollständig; jede Summe 1 bis 4 ist nach jeder Speicherung und
beim Lesen die Summe ihrer Positionen.

## Phase 4: User Story 2 - Mandatsformular ohne Eingabe der Summen 1 bis 4 (Priority: P1)

**Goal**: Das Formular zeigt die Summen 1 bis 4 nur an (beim Anlegen 0,00 €), nur die
Einzelwerte 5 bis 7 sind Eingabefelder; Hinweise, Vorschlag und Höchstbetrag aus 013 rechnen
mit den berechneten Summen.

**Independent Test**: „Neues Mandat“ → 1 bis 4 als Anzeige mit 0,00 €, 5 bis 7 als
Eingabefelder; nach dem Speichern und Anlegen von Positionen zeigt „Bearbeiten“ die berechneten
Summen und lässt nur 5 bis 7 ändern.

- [X] T017 [P] [US2] Test-Ergänzung `mandateFormValues.test.ts`: `POSITION_SUM_FIELDS` (1 bis 4) und `SINGLE_VALUE_FIELDS` (5 bis 7) teilen `SUM_FIELDS` ohne Überschneidung; leere Formularwerte haben `0.00` für die Positionssummen und `''` für die Einzelwerte; aus einem Mandat übernommene Werte für 1 bis 4 gehen unverändert in die Eingabe (data-model.md: InsuredSums.harvestValue, InsuredSums.deadStock, InsuredSums.deadStockCommercial, InsuredSums.deadStockSingleItems, InsuredSums.livestock, InsuredSums.householdContents) in frontend/src/features/mandates/mandateFormValues.test.ts
- [X] T018 [US2] `POSITION_SUM_FIELDS` und `isPositionSum` neben dem schon vorhandenen `SINGLE_VALUE_FIELDS` in frontend/src/features/mandates/sumGroups.ts (Test in sumGroups.test.ts); leere Werte `0,00` für die Positionssummen in frontend/src/features/mandates/mandateFormValues.ts (research R7)
- [X] T019 [P] [US2] Test-Ergänzung `MandateForm.test.tsx`: beim Anlegen kein Eingabefeld für 1 bis 4 (`queryByRole('textbox', { name })` leer), Anzeige „0,00 €“ mit Hinweis „aus Positionen berechnet“ (US2 Szenario 1); beim Bearbeiten Anzeige der Werte des Mandats (US2 Szenario 2); gesendeter Body enthält für 1 bis 4 die Werte des Mandats bzw. `0.00`; Hinweise laut contracts/ui.md (immer sichtbar, Optierend-Hinweis nur zu 5 bis 7); Kürzung der Aufräumungskosten und Vorsorge-Vorschlag eines neuen Mandats rechnen mit 0,00 € für 1 bis 4 (US2 Szenario 3); Anzeige als `output` mit zugeordnetem Label (Abfrage über die Rolle `status` und den Namen der Summe); Bearbeiten eines Mandats, dessen Positionen gelöscht wurden: Summen 1 bis 4 zeigen 0,00 €, eine gespeicherte Aufräumungskosten-Angabe über dem neuen Höchstbetrag aus 5 und 6 wird beim Öffnen auf den Höchstbetrag gekürzt, mit Hinweis aus 013; der gekürzte Wert geht erst mit „Speichern“ an den Server, ohne Speichern bleibt das Mandat unverändert (spec.md Edge Case „Aufräumungs- und Rettungskosten“, FR-007); Feldfehler `COMPUTED_FROM_POSITIONS` an der Anzeige der Summe in frontend/src/features/mandates/MandateForm.test.tsx
- [X] T020 [US2] Formular laut contracts/ui.md: Positionssummen als Anzeige ohne Eingabefeld (`output` mit `<label for>`, Betrag im deutschen Format, nicht fokussierbar), Einzelwerte als Eingabefelder (data-model.md: InsuredSums.precautionaryCover, InsuredSums.fireBrigadeCosts, InsuredSums.clearanceAndSalvageCosts; Regeln aus 012/013 unverändert), Hinweise; Eigenschaft `computedSums` entfernen in frontend/src/features/mandates/MandateForm.tsx
- [X] T021 [US2] `computedSums` aus frontend/src/features/mandates/positionsApi.ts entfernen und Aufrufe in frontend/src/features/mandates/MandateEditPage.tsx und MandateCreatePage.tsx anpassen; Text für `COMPUTED_FROM_POSITIONS` („Diese Summe ergibt sich aus den Positionen. Bitte die Seite neu laden.“) in frontend/src/features/mandates/fieldMessages.ts
- [X] T022 [P] [US2] Mandatsseite: „(aus Positionen)“ immer bei 1 bis 4, auch bei 0,00 € (contracts/ui.md), Test zuerst in frontend/src/features/mandates/MandateDetailPage.test.tsx, dann frontend/src/features/mandates/MandateDetailPage.tsx
- [X] T023 [P] [US2] Umrechnung auf optierend: Test, dass Positionssummen ohne Positionen `0.00` bleiben und nur 5 bis 7 mit dem Satz umgerechnet werden, in frontend/src/features/mandates/vatConversion.test.ts; Doku-Kommentar in frontend/src/features/mandates/vatConversion.ts und Anzeige in VatConversionPreview.tsx prüfen (research R7)
- [X] T024 [US2] E2E-Tests, die Summen 1 bis 4 eintippen oder als Eingabefeld erwarten, auf Anzeige bzw. Positionen umstellen: frontend/e2e/us2-anlegen.spec.ts, us4-bearbeiten.spec.ts, us29-optierend-anlegen.spec.ts, us30-optierend-umstellen.spec.ts, us32-pruefgrenzen.spec.ts, us33-erntewert.spec.ts

**Checkpoint**: US2 vollständig; das Formular kann keine abweichende Summe mehr senden.

## Phase 5: Polish & Cross-Cutting Concerns

- [X] T025 E2E `us36-summen-aus-positionen.spec.ts` (neu, Konto `e2e.90`, research R9): neues Mandat mit 1 bis 4 als Anzeige „0,00 €“; Positionen unter 2a und unter 4 in einem Raum und in einem zweiten Gebäude; Verschieben 2a → 2b; Löschen einzeln, Raum, Gebäude → je 0,00 € und passende Gesamtsumme neu/alt; „Bearbeiten“ zeigt die berechneten Summen in frontend/e2e/us36-summen-aus-positionen.spec.ts; Seeds `e2e.%02g` bis 90 in .github/workflows/ci.yml
- [X] T026 [P] ADR 0018 „Versicherungssummen nur aus Positionen“ (Entscheidungen R1–R3, Restrisiko T-S4, ersetzt die Regel „ohne Positionen frei erfassbar“ aus ADR 0015) in docs/adr/0018-summen-nur-aus-positionen.md
- [X] T027 [P] Hinweise „geändert durch 017“ an 010 FR-005 und 010 US1 Szenario 2 in specs/010-versicherungspositionen/spec.md und an 001 FR-016 in specs/001-mandatsverwaltung/spec.md; Regel der Summen im Modul-README backend/src/main/java/de/vera/next/mandate/README.md
- [X] T028 [P] Release-Hinweise „Feature 017“ in docs/release-notes.md: vor dem Einspielen bestätigen, dass kein Produktivmandat Summen 1 bis 4 ohne Positionen hat (T-S4); OpenAPI 1.20.0 (`COMPUTED_FROM_POSITIONS` auch beim Anlegen); keine Migration; sichtbare Änderungen (Formular, 0,00 € nach Löschen der letzten Position)
- [X] T029 Sicherheitsprüfung gegen das Threat Model T-S1–T-S6 und Konstitution I/II in specs/017-summen-aus-positionen/security-review.md
- [X] T030 Volle Prüfung: `cd backend && ../gradlew check`, `cd frontend && npm run check`, ganze E2E-Suite auf frisch angelegtem Stack (Konten bis `e2e.90`), Abläufe 4–9 aus specs/017-summen-aus-positionen/quickstart.md

## Nachtrag: Befund der Code-Review (2026-12-21)

- [X] T031 [US1] Reduzierung der Aufbewahrung (004) darf die beim Lesen berechneten Summen nicht speichern: `ContentProtection.decryptStored` (gespeicherter Stand ohne Neuberechnung), `MandateRetentionService.reduce` liest und prüft damit; Regressionstest in backend/src/test/java/de/vera/next/retention/internal/run/ReduceIT.java mit Altinhalt (Summen 1 bis 4 ohne Positionen, `RetentionTestMandates.complete` wieder mit 100 je Summe, Prüfung des gespeicherten Klartexts über `RetentionTestMandates.storedJson`); research R2, ADR 0018, security-review T-S4 ergänzt

## Dependencies & Execution Order

- Phase 1 → Phase 2 → US1 → US2 → Polish.
- T002 vor T003 (Test-First). T004 und T005 vor T012, weil `create` danach Summen ≠ 0 ablehnt;
  T006 vor T024 und T025.
- T007–T011 und T013 (Tests) vor T012 bzw. T014.
- US2 braucht die Ablehnung aus T012 (Fehlertext T021) und die berechneten Summen in den
  Antworten (T003, T014); fachlich ist US2 sonst unabhängig testbar.
- T017 vor T018, T019 vor T020; T018 vor T020/T021.
- T025 braucht US1 und US2.
- [P]-Aufgaben einer Phase berühren verschiedene Dateien.

## Parallel Examples

```text
Phase 2: T002 PositionSumsTest | T006 E2E-Helfer
US1:     T007 MandatePositionsIT | T008 MandatePositionGroupsIT | T009 MandateBuildingsIT | T010 CreateMandateIT | T011 UpdateMandateIT | T013 StoredContentTest
US1:     T015 ContributionIT/MandateExportIT | T016 ReduceIT (nach T014)
US2:     T017 mandateFormValues.test.ts | T019 MandateForm.test.tsx | T022 MandateDetailPage | T023 vatConversion
Polish:  T026 ADR | T027 Spec-Hinweise/README | T028 Release-Hinweise
```

## Implementation Strategy

MVP = Phase 1–3: Der Server berechnet und erzwingt die Summen; das alte Formular würde dann bei
abweichenden Eingaben mit `COMPUTED_FROM_POSITIONS` antworten. Deshalb kommt US2 im selben PR,
bevor das Feature auf `main` geht. Ein PR für das ganze Feature. Zuerst die Test-Helfer
(T004–T006) einzeln grün bekommen, damit Fehler im eigentlichen Verhalten nicht im Rauschen der
Testdaten untergehen; die Neuberechnung beim Lesen (T013, T014) einzeln prüfen, weil sie jedes
Mandat betrifft.

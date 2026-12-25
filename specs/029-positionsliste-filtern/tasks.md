# Tasks: Positionsliste im Mandat filtern

**Input**: Design documents from `/specs/029-positionsliste-filtern/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/ui.md, quickstart.md

**Issue**: [#125](https://github.com/t08094a/vera-next/issues/125)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung
geschrieben und muss zuerst fehlschlagen.

**Kurzform der Pfade**: `BT` = `backend/src/test/java/de/vera/next/mandate/internal/search`,
`FS` = `frontend/src/features/search`, `FM` = `frontend/src/features/mandates`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Positionen eines großen Mandats eingrenzen (P1)
  - US2: Mit aktivem Filter weiterarbeiten (P1)
  - US4: Keine Spuren (P1)
  - US3: Positionen einer früheren Version eingrenzen (P2)

## Phase 1: Setup

- [X] T001 Gemeinsame Prüffälle backend/src/test/resources/mandate/search-cases.json im Format aus data-model.md (Prüffälle): jede Angabe aus 026 FR-002 mit eindeutigem Wert, Schreibweisen (Umlaute zerlegt und einzeln, Akzente, vollbreite Zeichen, geschützte Leerzeichen), Kennungen ohne Trennzeichen, Wörter in verschiedenen Angaben, nur eingrenzende Namen, Sonderzeichen, höchstens drei Fundstellen, Ausschnitt langer Texte samt Emoji an der Schnittstelle, interne Bemerkung ohne Text.
- [X] T002 `SearchCasesTest` in BT/SearchCasesTest.java wendet alle Prüffälle auf `PositionMatcher` an (research R2). Er beschreibt vorhandenes Verhalten und muss ohne Änderung am Backend grün sein; weicht ein Fall ab, ist der Fall falsch.

## Phase 2: Foundational (blockiert alle Stories)

- [X] T003 [P] Test FS/searchText.test.ts: dieselben Fälle wie `SearchTextTest` (Schreibweisen, zerlegter Umlaut, Kennungen, Wörter, Sonderzeichen) (spec FR-002, FR-003).
- [X] T004 `normalize`, `compact` und `words` in FS/searchText.ts nach der Tabelle in research R2, bis T003 grün ist.
- [X] T005 Test FS/positionMatch.test.ts: alle Fälle aus search-cases.json (spec SC-003); dazu data-model.md `Vergleich.surroundings`: nur Namen, die ein in der Position fehlendes Wort beitrugen.
- [X] T006 Vergleich in FS/positionMatch.ts mit data-model.md `Vergleich.places` und data-model.md `Vergleich.surroundings`, bis T005 grün ist; Normalisierung je Position nur einmal, nicht je Eingabe.
- [X] T007 Test FS/usePositionFilter.test.tsx mit gestellter Uhr: wirkt 300 ms nach der letzten Eingabe, leer, 1, 2, 100 und 101 Zeichen, nur Satzzeichen, Steuerzeichen, nur Zahlzeichen wie „Ⅷ“ oder „〇〇“ nach dem Vergleich der Suche, Zurücksetzen sofort, leer nach Wiederherstellung aus dem Zwischenspeicher des Browsers (`pageshow`), neue Positionen bei gleichem Begriff.
- [X] T008 Hook FS/usePositionFilter.ts mit data-model.md `Positionsfilter.text`, data-model.md `Positionsfilter.term`, data-model.md `Positionsfilter.problem` und data-model.md `Positionsfilter.matches`, bis T007 grün ist.
- [X] T009 Test FS/PositionFilterField.test.tsx zuerst (spec FR-003, FR-006, FR-017): Beschriftung, Grund am Feld per `aria-describedby`, Statuszeile als Live-Region immer vorhanden und erst nach der Wartezeit geändert, Zurücksetzen mit Tastatur und Fokus. Danach Filterfeld FS/PositionFilterField.tsx nach contracts/ui.md (Filterfeld) und Klassen `filtered-out` (nur `@media screen`) und `filter-only` (nicht im Druck) in FS/search.css (research R3).

**Checkpoint**: Vergleich und Feld stehen; noch keine Ansicht nutzt sie.

## Phase 3: User Story 1 - Positionen eingrenzen (Priority: P1)

**Goal**: Auf der Mandatsseite bleiben beim Tippen nur passende Positionen unter ihrer Summe und Gruppe stehen.

**Independent Test**: Mandat mit Positionen unter mehreren Summen, Gebäuden und Gruppen filtern; sichtbare
Positionen, Überschriften, Anzahl und Summen prüfen.

- [X] T010 [US1] Test FM/PositionsFilter.test.tsx (spec US1; FR-001, FR-005 bis FR-007, FR-009): Summen, Gebäude, Räume, Gruppen, Positionen ohne Gruppe und „2a bis 2c“ nach data-model.md (Sichtbarkeit); Anzahl; kein Treffer; Summen unverändert; Zurücksetzen mit Fokus; kein Feld ohne Positionen; archiviertes Mandat; Filterfeld und Suchfeld eindeutig beschriftet.
- [X] T011 [US1] Filter in FM/PositionsSection.tsx einbinden: Feld über der Liste, Klasse `filtered-out` an Positionen und Überschriften, Hinweis zu den Summen, bis T010 grün ist.

**Checkpoint**: US1 ist nutzbar.

## Phase 4: User Story 2 - Mit aktivem Filter weiterarbeiten (Priority: P1)

**Goal**: Der Filter übersteht Änderungen, und nichts verschwindet unbemerkt.

**Independent Test**: Bei aktivem Filter ändern, anlegen, löschen, einen Treffer der Suche öffnen.

- [X] T012 [US2] Test FM/PositionsFilter.test.tsx erweitern (spec US2; FR-011 bis FR-014): Filter bleibt nach Ändern und Löschen; Hinweis nach Anlegen und Ändern einer nicht passenden Position, nach neuem Raum und neuem Gebäude, und sein Ende (research R6); offener Dialog behält Eingaben; „Nach oben“/„Nach unten“ gesperrt mit Grund, Ziehsymbol fehlt; Rückfragen beim Löschen eines Raums und eines Gebäudes zählen ausgeblendete Positionen.
- [X] T013 [US2] Hinweis zu Gespeichertem und gesperrtes Verschieben in FM/PositionsSection.tsx (research R6, R7), bis T012 grün ist.
- [X] T014 [US2] Test in FS/PositionSearch.test.tsx: Der Sprung zu einer ausgeblendeten Position leert den Filter, scrollt und setzt den Fokus; erneuter Klick auf denselben Treffer wirkt wieder; späteres Tippen setzt nicht zurück (spec FR-013).
- [X] T015 [US2] `key` in FS/useTargetPosition.ts, Weitergabe in FM/MandateDetailPage.tsx und Zurücksetzen in FS/usePositionFilter.ts (research R5), bis T014 grün ist.

**Checkpoint**: US1 und US2 sind nutzbar.

## Phase 5: User Story 3 - Frühere Version (Priority: P2)

**Goal**: Derselbe Filter in der Tabelle einer früheren Version, mit Fundstellen.

**Independent Test**: Version öffnen und nach Titel, Kennzeichen, interner Bemerkung und Raum mit Wort filtern.

- [X] T016 [US3] Test FM/MandateVersionPage.test.tsx (spec US3; FR-001, FR-006, FR-008, FR-013): sichtbare Zeilen, Anzahl, Fundstellen nach contracts/ui.md, Text der internen Bemerkung nie, Wechsel der Version beginnt ohne Filter, Sprung zu ausgeblendeter Zeile.
- [X] T017 [US3] Tabelle nach FM/VersionPositions.tsx auslagern, Filter und Fundstellen (Texte aus FS/hitState.ts) ergänzen und in FM/MandateVersionPage.tsx einbinden, bis T016 grün ist.

## Phase 6: User Story 4 - Keine Spuren (Priority: P1)

**Goal**: Der Begriff bleibt im Zustand der Ansicht.

**Independent Test**: Mit Markerwert filtern; Adresse, Verlauf, Speicher und Anfragen durchsuchen.

- [X] T018 [US4] Test in FM/PositionsFilter.test.tsx (spec FR-015, FR-016): Filtern löst keinen Aufruf an den Server aus, ändert weder Adresse noch Speicher, Feld mit `autocomplete="off"`; nach Verlassen und erneutem Öffnen leer.
- [X] T019 [US4] E2E frontend/e2e/us47-positionsliste-filtern.spec.ts nach quickstart.md mit den Konten `e2e.102` bis `e2e.104`: Filtern und Ändern, Druckansicht (`emulateMedia`) von Mandatsseite und Versionsansicht vollständig und ohne Filterfeld, Hinweise und Fundstellen (spec FR-010), Sprung aus der Suche, frühere Version, 200 Positionen in höchstens 1 s (spec SC-002), Markerwert in keiner Anfrage, Adresse und keinem Speicher, Tastatur. Konto in .github/workflows/ci.yml (`seq` bis 104) ergänzen.

## Phase 7: Polish & Cross-Cutting

- [X] T020 [P] Nachtrag 029 in docs/adr/0026-suche-nach-dem-entschluesseln.md (Filter im Browser, gleiche Regeln, gemeinsame Prüffälle) und Hinweis in backend/src/main/java/de/vera/next/mandate/README.md: Neue durchsuchte Angaben gehören in beide Vergleiche und in search-cases.json.
- [X] T021 [P] Abschnitt „Feature 029“ in docs/release-notes.md.
- [X] T022 Gesamtprüfung: `npm run check` in frontend/, `./gradlew -p backend check`, E2E `us47`, `us45`, `us34` und `us35` auf frischem Stack; Ergebnis in specs/029-positionsliste-filtern/quickstart.md festhalten.

## Dependencies

- T001 → T002, T005. T004 → T006 → T008 → T009 → alle Stories.
- US1 (T010, T011) → US2 (T012 bis T015). US3 (T016, T017) braucht T015 für den Sprung, sonst nur Phase 2.
- US4: T018 nach T011, T019 nach T017. Phase 7 zuletzt.

## Parallel Example

```text
Nach T001: T002 (Backend) neben T003 (Frontend)
Nach T019: T020 neben T021
```

## Implementation Strategy

MVP ist US1 (T001 bis T011). Ausgeliefert wird erst mit US2, weil ohne sie Gespeichertes unbemerkt verschwinden
kann. US3 ist unabhängig prüfbar.

## Phase 8: Convergence

- [X] T023 Test zuerst in FM/PositionsFilter.test.tsx, dann FM/PositionsSection.tsx: Der Hinweis auf ausgeblendetes Gespeichertes endet endgültig mit der nächsten Eingabe im Filter oder dem Zurücksetzen; heute erscheint er wieder, sobald derselbe Begriff erneut im Feld steht per FR-012 und research R6 (contradicts)
- [X] T024 Fehlende Prüfungen ergänzen: Nach Abmelden und nach Sitzungsende ist der Filter leer (FS/PositionSearch.test.tsx oder E2E) per US4/AC2 und FR-015 (partial)
- [X] T025 Fehlende Prüfungen in FM/PositionsFilter.test.tsx ergänzen: Nach dem Löschen einer von mehreren Positionen bleibt der Filter, Liste und Anzahl folgen; ein offener Dialog behält seine Eingaben, während der Filter seine Position ausblendet (heute behauptet das nur ein Kommentar) per US2/AC1, FR-011 und T012 (partial)
- [X] T026 Test zuerst, dann FM/PositionsSection.tsx: „Räume und Gebäude lassen sich nur ohne Filter verschieben.“ nur zeigen, wenn es Schaltflächen zum Verschieben gibt; heute erscheint der Satz auch bei einem einzigen Gebäude mit nur Standardgruppen per FR-014 und contracts/ui.md (contradicts)
- [X] T027 `usePositionFilter` (rund 100 Zeilen) in FS/usePositionFilter.ts aufteilen, z. B. Eingabe mit Wartezeit, Treffer und Sprung, ohne Verhalten zu ändern per Constitution IV und plan: Lesbarkeit (partial)
- [X] T028 Fall „Ⅷ“ in FS/usePositionFilter.test.tsx (gültig, weil der Vergleich daraus „viii“ macht) und Sonderzeichen in FS/searchText.test.ts ergänzen per T003, T007 und plan: T-F3 (partial)
- [X] T029 Sprung bei noch wartender Eingabe in FS/usePositionFilter.ts: Der Filter wird heute auch geleert, wenn die Eingabe die Position gar nicht ausblenden würde; nur bei tatsächlich ausgeblendeter Position leeren oder das Verhalten in research R5 begründen per FR-013 (unrequested)

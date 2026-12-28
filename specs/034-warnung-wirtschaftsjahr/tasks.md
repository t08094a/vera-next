# Tasks: Warnung vor weiterer Einzugsdatei nach Umstellung des Wirtschaftsjahres

**Input**: Design documents from `/specs/034-warnung-wirtschaftsjahr/`

**Prerequisites**: plan.md, spec.md, research.md, contracts/ui.md, quickstart.md

**Issue**: [#132](https://github.com/t08094a/vera-next/issues/132)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung
geschrieben und muss zuerst fehlschlagen.

**Kurzform der Pfade**: `BC` = `backend/src/main/java/de/vera/next/contribution`, `BT` =
`backend/src/test/java/de/vera/next/contribution`, `FC` = `frontend/src/features/contribution`.

## Phase 1: Setup

Entfällt: keine neuen Pakete, Daten oder Einstellungen.

## Phase 2: Foundational

Entfällt.

## Phase 3: User Story 1 - Warnung auch nach der Umstellung (Priority: P1)

**Goal**: Vorschau und Erzeugung beachten jede Datei mit überschneidendem Wirtschaftsjahr.

**Independent Test**: Datei für 2026, Umstellung auf 01.07., Vorschau und Erzeugung für 2025/26 und 2026/27.

- [X] T001 [US1] Test in BT/ContributionReferenceDateIT.java (spec US1; FR-001, FR-002, FR-005): Umstellung von 01.01. auf 01.07. mit vorhandener Datei, Warnung für beide Jahre, 409 ohne Bestätigung, Datei und Sicherheitsereignis mit Bestätigung, Tabelle „Erzeugte Dateien“ ohne die Datei des alten Jahres.
- [X] T002 [US1] Test in BT/ContributionReferenceDateIT.java (FR-001, FR-003): Grenzen der Überschneidung, erster und letzter gemeinsamer Tag, angrenzende Jahre, mehrere Dateien.
- [X] T003 [US1] Abfrage `overlapping` in BC/internal/ContributionRuns.java (research R1) und Verwendung in Vorschau und Erzeugung in BC/internal/ContributionService.java (R2), bis T001 und T002 grün sind.
- [X] T004 [P] [US1] Test in FC/ContributionPage.test.tsx (FR-004): Text der Warnung und Meldung bei `REPEAT_NOT_CONFIRMED` nach contracts/ui.md.
- [X] T005 [US1] Texte in FC/ContributionPage.tsx, bis T004 grün ist.

**Checkpoint**: US1 ist nutzbar.

## Phase 4: Abschluss

- [X] T006 [P] Doku: BC/README.md, specs/009-sepa-einzug/spec.md (FR-018), specs/027-beitragsregel-stichtag/spec.md (FR-019), docs/release-notes.md.
- [X] T007 `./gradlew -p backend check`, `npm run check` in frontend und Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py. Die vorhandenen Tests zu Beträgen, Datei und Rückfrage an den Administrator (`ContributionIT`, `CutoffSettingsIT`) bleiben unverändert grün (FR-005 bis FR-007).

## Dependencies

- T001 und T002 vor T003, T004 vor T005. Backend (T001 bis T003) und Oberfläche (T004, T005) sind unabhängig
  voneinander. T007 zuletzt.

## Implementation Strategy

Es gibt nur eine Story; sie ist zugleich das MVP.

## Phase 5: Convergence

- [X] T008 Meldung bei `REPEAT_NOT_CONFIRMED` in FC/ContributionPage.tsx nennt den nächsten Schritt „Vorschau erneut anzeigen“, weil das Kästchen zur Bestätigung erst dort erscheint; Test zuerst in FC/ContributionPage.test.tsx, Text in contracts/ui.md per FR-004, Edge Cases (partial)

## Phase 6: Angaben je früherer Datei

Nachtrag aus der Bewertung von checklists/security.md (CHK009).

- [X] T009 [US1] Test in FC/ContributionPage.test.tsx (FR-001, US1/AC1): Die Warnung nennt je früherer Datei Formatversion und Fälligkeitstag nach contracts/ui.md, auch bei Dateien aus der Zeit vor 027.
- [X] T010 [US1] Angaben in der Liste der früheren Dateien in FC/ContributionPage.tsx, bis T009 grün ist; Release-Hinweis in docs/release-notes.md.
- [X] T011 `npm run check` in frontend und Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py.

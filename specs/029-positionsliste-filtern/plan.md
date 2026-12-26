# Implementation Plan: Positionsliste im Mandat filtern

**Branch**: `029-positionsliste-filtern` | **Date**: 2026-12-25 | **Spec**: [spec.md](spec.md) |
**Issue**: [#125](https://github.com/t08094a/vera-next/issues/125)

**Input**: Feature specification from `/specs/029-positionsliste-filtern/spec.md`

## Summary

Über der Positionsliste der Mandatsseite und der Versionsansicht steht ein Filterfeld. Beide Ansichten
haben alle Positionen, Gruppen und Gebäude schon geladen; gefiltert wird deshalb nur im Browser, ohne neuen
Endpunkt (research R1). Der Vergleich der Suche (026) wird dafür in TypeScript nachgebildet; eine gemeinsame
Datei mit Prüffällen, die Backend- und Frontend-Tests lesen, hält beide gleich (R2). Nicht passende
Positionen bleiben im Dokument und werden nur am Bildschirm ausgeblendet, damit der Ausdruck vollständig ist
und offene Eingaben erhalten bleiben (R3).

## Technical Context

**Language/Version**: unverändert: TypeScript 5.9 mit React 19; im Backend (Java 25) nur Tests

**Primary Dependencies**: keine neuen

**Storage**: keine; der Begriff steht nur im Zustand der geöffneten Ansicht ([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt ist V14: kein Begriff in Adresse, Verlauf und
Browser-Speicher. V2, V8 und V16 sind nicht berührt: Es gibt keine neue Eingabe am Server, keinen neuen
Zugriff und keine neue Ausgabe von Mandatsdaten.

**Testing**:

- **JUnit:** `SearchCasesTest` wendet die gemeinsamen Prüffälle auf `PositionMatcher` an.
- **Vitest:** `searchText.test.ts`, `positionMatch.test.ts` (dieselben Prüffälle, jede Angabe aus 026
  FR-002), `usePositionFilter.test.tsx` (Wartezeit, Grenzen, Zurücksetzen), `PositionsFilter.test.tsx`
  (Mandatsseite: Gliederung, Summen, Bearbeiten, Verschieben, Hinweise, Sprung), `MandateVersionPage.test.tsx`
  (Tabelle, Fundstellen).
- **Playwright:** `us47-positionsliste-filtern.spec.ts`: Filtern und Ändern, Druckansicht, Sprung aus der
  Suche, frühere Version, keine Spuren und keine Übertragung.

**Target Platform**: wie 001

**Project Type**: Webanwendung, nur Oberfläche: `features/search` (Vergleich, Filterfeld) und
`features/mandates` (`PositionsSection`, `MandateVersionPage`, `MandateDetailPage`)

**Performance Goals**: SC-002: bei 200 Positionen höchstens 1 s nach der letzten Eingabe, davon 0,3 s
Wartezeit

**Constraints**: kein Netzaufruf durch das Filtern (FR-015, FR-016); Druck immer vollständig (FR-010); keine
Inline-Styles (CSP `style-src 'self'`)

**Scale/Scope**: höchstens 200 Positionen, 50 Gruppen und 20 Gebäude je Mandat; 0 Endpunkte, 0
Abhängigkeiten, 1 Filterfeld in 2 Ansichten, Nachtrag in ADR 0026

Keine offenen NEEDS CLARIFICATION.

## Threat Model

Geschützte Werte sind der Begriff (oft ein Kennzeichen) und die Mandatsdaten der geöffneten Ansicht. Die
Vertrauensgrenze zum Server wird durch das Filtern nicht überschritten.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-F1 | Begriff bleibt in Adresse, Verlauf, Browser-Speicher oder Eingabevorschlägen | nur Zustand der Ansicht; `autoComplete="off"`; endet mit der Ansicht | Vitest, `us47` |
| T-F2 | Begriff gelangt an den Server oder in Protokolle | kein Netzaufruf beim Filtern | Vitest (kein Aufruf), `us47` (übertragene Anfragen) |
| T-F3 | Einschleusen über Begriff oder Positionstexte | Vergleich nur mit `includes`, keine regulären Ausdrücke aus Eingaben; Ausgabe nur als Text (React) | `searchText.test.ts` |
| T-F4 | Falsche Entscheidung, weil Positionen unbemerkt ausgeblendet sind | „x von y Positionen“, Hinweis zu Summen und zu eben Gespeichertem, Rückfragen zählen alle, Druck vollständig, Filter endet mit dem Mandat | Vitest, `us47` |
| T-F5 | Filter und Suche widersprechen sich | gemeinsame Prüffälle in beiden Testläufen | `SearchCasesTest`, `positionMatch.test.ts` |

**Restrisiken**: keine neuen.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-F1 bis T-F5; keine neue Datenausgabe | ✅ | ✅ |
| II Eingabeprüfung | Der Begriff überschreitet keine Vertrauensgrenze; Länge und Zeichen werden für die Bedienung geprüft | ✅ | ✅ |
| III Modulith | Backend unverändert | ✅ | ✅ |
| IV Lesbarkeit | Text, Vergleich, Zustand und Anzeige getrennt; `PositionsSection` wächst nur um die Einbindung | ✅ | ✅ |
| V Dokumentation | Nachtrag in ADR 0026, README `mandate` (gemeinsame Prüffälle), Release-Hinweise | ✅ | ✅ |
| VI Test-First | Prüffälle zuerst, dann Vergleich, dann Oberfläche | ✅ | ✅ |
| VII Testschichten | Unit, Komponenten, E2E; keine Integrationstests, weil sich am Server nichts ändert | ✅ | ✅ |
| VIII Einfachheit | kein Endpunkt, keine Abhängigkeit; doppelter Vergleich begründet in R1 und R2 | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/029-positionsliste-filtern/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md
├── contracts/ui.md
└── checklists/requirements.md

backend/src/test/resources/mandate/search-cases.json          # gemeinsame Prüffälle
backend/src/test/java/de/vera/next/mandate/internal/search/SearchCasesTest.java
frontend/src/features/search/
├── searchText.ts                 # Normalisierung und Wörter wie SearchText.java
├── positionMatch.ts              # Vergleich und Fundstellen wie PositionMatcher.java
├── usePositionFilter.ts          # Zustand des Filters einer Ansicht
├── PositionFilterField.tsx       # Feld, Anzahl, Hinweise, Zurücksetzen
├── hitState.ts                   # Texte der Fundstellen (vorhanden)
├── useTargetPosition.ts          # nennt zusätzlich den Sprung (key)
└── search.css
frontend/src/features/mandates/
├── PositionsSection.tsx, MandateDetailPage.tsx
├── MandateVersionPage.tsx
└── VersionPositions.tsx          # Tabelle der Versionsansicht mit Filter
frontend/e2e/us47-positionsliste-filtern.spec.ts
docs/adr/0026-suche-nach-dem-entschluesseln.md, docs/release-notes.md
backend/src/main/java/de/vera/next/mandate/README.md
```

**Structure Decision**: Der Filter liegt bei der Suche in `features/search`, weil beide dieselben Regeln haben.
`PositionsSection` bekommt nur Klassen und Hinweise; das hält Überschneidungen mit 027 und 028 klein.

## Umsetzungsreihenfolge und Risiken

1. **Vergleich:** Prüffälle und `SearchCasesTest`, dann `searchText` und `positionMatch`.
2. **Mandatsseite:** Zustand, Feld, Ausblenden, Anzahl (US1).
3. **Weiterarbeiten:** Hinweis zu Gespeichertem, Verschieben gesperrt, Sprung, Druck (US2).
4. **Versionsansicht:** Tabelle mit Filter und Fundstellen (US3).
5. **Abschluss:** Spuren (US4), E2E, Doku.

Risiken:

- **Vergleich läuft auseinander**, wenn später nur eine Seite geändert wird. Gegenmaßnahme: gemeinsame
  Prüffälle; ADR und README nennen die Pflicht, neue Angaben dort zu ergänzen.
- **028 ändert `policyholder.name`** in denselben Dateien. Gegenmaßnahme: Der Filter liest den Namen nicht;
  vor dem Merge auf `main` aktualisieren.

## Complexity Tracking

| Abweichung | Warum nötig | Einfachere Lösung verworfen, weil |
|---|---|---|
| Vergleich in Java und TypeScript | Filtern beim Tippen ohne Übertragung des Begriffs (FR-004, FR-015) | Der Endpunkt der Suche überträgt den Begriff, protokolliert jeden Aufruf und erlaubt 60 je 10 Minuten |

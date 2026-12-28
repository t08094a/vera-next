# Implementation Plan: Warnung vor weiterer Einzugsdatei nach Umstellung des Wirtschaftsjahres

**Branch**: `b-/project-thread-kuuctg` | **Date**: 2026-12-27 | **Spec**: [spec.md](spec.md) |
**Issue**: [#132](https://github.com/t08094a/vera-next/issues/132)

**Input**: Feature specification from `/specs/034-warnung-wirtschaftsjahr/spec.md`

## Summary

Vorschau und Erzeugung suchen frühere Dateien künftig nach Überschneidung der Wirtschaftsjahre statt nach
gleichem ersten Tag (research R1). Die Tabelle „Erzeugte Dateien“ und die Rückfrage an den Administrator
bleiben beim genauen Jahr (R2). Der Text der Warnung deckt beide Fälle ab, die Schnittstelle ändert sich
nicht (R3). Die Liste der früheren Dateien nennt zusätzlich Formatversion und Fälligkeitstag; der Server liefert
beides schon (`ContributionRun`).

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen

**Storage**: unverändert. Gelesen wird `contribution_runs.fiscalYearStart` (ISO-Datum als Text) mit dem
vorhandenen Index `fiscalYearStart, createdAt`. Eine data-model.md entfällt, weil kein Feld dazukommt oder sich
ändert.

**Security Standard**: OWASP ASVS 5.0 Stufe 2, V2 (Regeln der Fachlogik am Server). Rechte, Eingaben und
Ausgaben bleiben gleich.

**Testing**:

- **JUnit:** `ContributionReferenceDateIT` mit Umstellung von 01.01. auf 01.07., Grenzen der Überschneidung,
  Abweisung ohne Bestätigung und Sicherheitsereignis
- **Vitest:** `ContributionPage.test.tsx` mit dem Text der Warnung, den Angaben je früherer Datei und der
  Meldung bei 409

**Target Platform**: wie 001

**Project Type**: Webanwendung: Modul `contribution`, `features/contribution`

**Constraints**: `openapi.yaml` und `schema.d.ts` bleiben unverändert (R3)

**Scale/Scope**: höchstens wenige Dateien je Jahr, Aufbewahrung drei Jahre

Keine offenen NEEDS CLARIFICATION.

## Threat Model

Geschützter Wert ist das Geld auf den Konten der Versicherungsnehmer. Die Vertrauensgrenze zwischen Browser und
Server ändert sich nicht.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-W1 | Doppelter Einzug für dieselben Monate, weil der Beginn des Wirtschaftsjahres geändert wurde | Der Server prüft jede Überschneidung und verlangt die Bestätigung; sie steht im Sicherheitsereignis | `ContributionReferenceDateIT` |
| T-W2 | Unnötige Warnungen werden aus Gewohnheit bestätigt | Angrenzende Jahre lösen keine Warnung aus | `ContributionReferenceDateIT` (Grenzen) |

**Restrisiko**: Wer die Rolle „Lastschrift“ hat, kann die Warnung bewusst bestätigen, wie schon in 009.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-W1, T-W2; Prüfung am Server | ✅ | ✅ |
| II Eingabeprüfung | keine neue Eingabe | ✅ | ✅ |
| III Modulith | nur Modul `contribution`, eigene Daten | ✅ | ✅ |
| IV Lesbarkeit | zwei benannte Abfragen statt eines Schalters | ✅ | ✅ |
| V Dokumentation | README des Moduls, 009 FR-018, 027 FR-019, Release-Hinweis | ✅ | ✅ |
| VI Test-First | Regressionstest zuerst rot | ✅ | ✅ |
| VII Testschichten | Integration und Komponente | ✅ | ✅ |
| VIII Einfachheit | keine neuen Daten, Endpunkte oder Abhängigkeiten | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/034-warnung-wirtschaftsjahr/
├── spec.md, plan.md, research.md, quickstart.md, tasks.md
├── contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/contribution/
├── README.md
└── internal/ContributionRuns.java, ContributionService.java
backend/src/test/java/de/vera/next/contribution/ContributionReferenceDateIT.java
frontend/src/features/contribution/ContributionPage.tsx, ContributionPage.test.tsx
specs/009-sepa-einzug/spec.md, specs/027-beitragsregel-stichtag/spec.md
docs/release-notes.md
```

**Structure Decision**: Die Abfrage liegt bei den Einträgen der Dateien (`ContributionRuns`), der Dienst
entscheidet nur, welche der beiden er braucht.

## Complexity Tracking

Keine Abweichungen.

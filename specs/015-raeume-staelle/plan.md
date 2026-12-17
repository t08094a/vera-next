# Implementation Plan: Räume und Ställe als Untergruppen

**Branch**: `claude/feature-015-umsetzung-1797542282` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/015-raeume-staelle/spec.md`

## Summary

Ein Mandat bekommt eine Liste von **Positionsgruppen** unter jeder Summe mit Positionen (Jochen:
freie Gruppen; vorgeschlagene Arten Räume unter 4, Ställe unter 2a, sonst „Gruppe“), gespeichert wie die Positionen im verschlüsselten `MandateContent`. Jede Position kann
über `groupId` einer Gruppe derselben Summe angehören. Drei neue Endpunkte legen Gruppen an,
ändern und löschen sie; das Löschen einer Gruppe mit Positionen braucht eine Bestätigung und
lässt die Positionen ohne Gruppe zurück. Die Oberfläche zeigt die Positionen einer Summe mit Gruppen je
Gruppe mit Zwischensumme (nur Anzeige); die Summen selbst rechnen weiter aus allen Positionen.
Keine neue Sammlung, keine Änderung an der Datenbankrolle. Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript
5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert

**Storage**: `MandateContent` (verschlüsselt) um `groups` erweitert, `Position` um `groupId`;
fehlt bei altem Inhalt → leer bzw. ohne Gruppe (keine Migration)

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V1/V2 (Eingabeprüfung), V8
(Autorisierung, wie Positionen), V14 (Datenschutz: Gruppenbezeichnungen sind Mandatsinhalt) –
[asvs-level2.md](asvs-level2.md)

**Testing**: JUnit `PositionGroupTest`, `PositionGroupValidatorTest`, `MandatePositionGroupsIT`,
`MandateExportIT` (Ergänzung), `AuthorizationMatrixIT`, `ModuleTests`; Vitest
`positionGroups.test.ts`, `PositionsSection.test.tsx`, `MandateDetailPage.test.tsx`; Playwright
`us34-raeume-staelle.spec.ts`

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `export`

**Performance Goals**: unverändert (Gruppierung im Browser, ≤ 200 Positionen, ≤ 50 Gruppen)

**Constraints**: keine Gruppen unter den Einzelwerten 5–7; Raumarten nur unter
`householdContents`, Stallarten nur unter `deadStock`; Summen unverändert; CSP unverändert

**Scale/Scope**: 1 neues Teilobjekt, 3 neue Endpunkte, 2 geänderte Schemas, OpenAPI 1.18.0,
Export-Format ergänzt

## Threat Model

**Schützenswert**: Vertraulichkeit der Mandatsdaten (Raumbezeichnungen können Namen von Kindern
enthalten, z. B. „Kinderzimmer Anna“); Vollständigkeit der Positionen und Summen.

**Vertrauensgrenzen**: Browser ↔ Server (wie bisher).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-G1 | Zugriff auf Gruppen fremder Mandate | gleiche Prüfung wie Positionen (`changeContent`: Eigentümer, Status, Version) | `MandatePositionGroupsIT`, `AuthorizationMatrixIT` |
| T-G2 | Ungewolltes Löschen von Positionen mit einer Gruppe | Gruppe mit Positionen nur nach Bestätigung mit Hinweis auf das Mitlöschen; eine Änderung mit Version, Summe neu, Fotos danach gelöscht | `MandatePositionGroupsIT` |
| T-G3 | Zuordnung zu Gruppe anderer Summe oder fremder ID | Server prüft: Gruppe existiert und gehört zur Summe der Position, sonst 422 `GROUP_NOT_IN_SUM` | `MandatePositionGroupsIT` |
| T-G4 | Missbrauch durch viele/lange Gruppen | höchstens 50 Gruppen, Bezeichnung 1–100 Zeichen, Textregeln wie Titel | `PositionGroupValidatorTest` |
| T-G5 | XSS über Bezeichnung | Textprüfung wie Titel, React-Escaping | `PositionGroupValidatorTest` |
| T-G6 | Klartext außerhalb der Verschlüsselung | Gruppen nur im verschlüsselten Inhalt; Änderungsprotokoll wie Positionstitel | `MandatePositionGroupsIT` |

Restrisiko: keines über 010 hinaus.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; Gruppen im verschlüsselten Inhalt; gleiche Berechtigung wie Positionen | ✅ | ✅ |
| II Eingabeprüfung | Positivliste Gruppenart je Summe, Textregeln, Grenzen, Zugehörigkeit am Server | ✅ | ✅ |
| III Modulith | nur Modul `mandate` (und `export` über bestehende Schnittstelle) | ✅ | ✅ |
| IV Lesbarkeit | Gruppenart als Aufzählung mit Summe je Wert; Regeln in einem Validator | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc, `contracts/`, Export-Format, `release-notes.md` | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine Gruppen in Gruppen, keine Vorlagen, keine neue Sammlung, Zwischensumme nur im Browser | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/015-raeume-staelle/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/api.md        # Delta zu openapi.yaml 1.18.0
├── contracts/ui.md         # Gruppen in Liste, Formular, Dialoge
├── asvs-level2.md
├── security-review.md      # bei der Umsetzung
├── tasks.md                # /speckit-tasks
└── checklists/requirements.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/mandate/internal/
├── PositionGroup.java, GroupKind.java          # neu
├── MandateContent.java                         # + groups, withGroups, values()
├── Position.java, PositionDraft.java           # + groupId
├── MandatePositionGroups.java                  # neu: anlegen, ändern, löschen (R3, R5)
├── MandatePositions.java                       # Zugehörigkeit prüfen (R4)
├── validation/PositionGroupValidator.java      # neu
├── MandateExportService.java, RetentionFields.java
└── web/PositionGroupController.java, PositionGroupInput.java, PositionGroupResponse.java,
    MandateResponse.java, PositionInput.java, PositionResponse.java
frontend/src/features/mandates/
├── positionGroups.ts (+ .test.ts)              # neu: Gruppieren, Zwischensummen, Arten
├── positionGroupsApi.ts                        # neu
├── PositionGroupForm.tsx                       # neu: Dialog anlegen/ändern
├── PositionsSection.tsx, PositionForm.tsx (+ tests)
└── MandateDetailPage.tsx (+ test)
specs/001-mandatsverwaltung/contracts/openapi.yaml              # 1.18.0
specs/005-export-finanzbehoerde/contracts/export-format.md      # gruppen
frontend/e2e/us34-raeume-staelle.spec.ts                        # neu (Konto e2e.88)
.github/workflows/ci.yml                                        # E2E-Konten bis 88
docs/release-notes.md
```

**Structure Decision**: bestehende Webanwendung; Gruppen im Modul `mandate` nach dem Muster der
Positionen (010), eigener Dienst `MandatePositionGroups` über `MandateService.changeContent`.

## Umsetzungsreihenfolge und Risiken

1. Datenmodell `PositionGroup`, `GroupKind`, `MandateContent.groups`, `Position.groupId` mit
   Lesen alter Inhalte.
2. Validator und Dienst, Endpunkte, OpenAPI (US1, US2).
3. Zuordnung beim Anlegen/Ändern von Positionen (FR-003, FR-004).
4. Oberfläche: Gruppen anlegen, Positionen zuordnen, gruppierte Anzeige mit Zwischensumme.
5. Ordnen, Umbenennen, Löschen mit Bestätigung (US3).
6. Export, Aufbewahrung, Änderungsprotokoll.
7. E2E, Doku, Sicherheitsprüfung, Abgleich mit dem Altsystem auf „buero“ (SC-001).

Risiken: Die Raum- und Stallarten stammen aus der Analyse vom 2026-12-16; der Abgleich mit den
445 Vorlagen auf „buero“ kann die Liste noch ändern (Aufgabe in tasks.md).

## Complexity Tracking

Keine Abweichungen.

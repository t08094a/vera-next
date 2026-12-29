# Implementation Plan: Gekündigtes Mandat vorzeitig auf 0,00 € setzen

**Branch**: `b-/project-thread-p7bj84` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md) |
**Issue**: [#94](https://github.com/t08094a/vera-next/issues/94)

**Input**: Feature specification from `/specs/045-mandat-auf-null-setzen/spec.md`

## Summary

Das Setzen auf 0,00 € ist ein einziger Schritt der Versionierung: Es schließt eine Version ohne Positionen ab und vermerkt ihre Nummer an
der Kündigung. Endet die Kündigung, bekommt das Mandat einen Eintrag „Version aufgehoben“, und der Inhalt der letzten Version davor wird
wiederhergestellt. Die Versionen selbst ändern sich nie. Der Einzug lässt ein Mandat aus, dessen 0-€-Version spätestens am Stichtag gilt.
Details: [research.md](research.md), ADR 0040.

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: MongoDB, vorhandene Sammlungen; zwei neue Felder an `mandates`, keine Migration, keine neuen Rechte
([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung, Geschäftsregeln), V8 (Autorisierung), V14 (Datenschutz),
V15 (Nebenläufigkeit), V16 (Protokoll)

**Testing**: JUnit (Unit, Modul, Integration mit Testcontainers), Vitest, Playwright

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `export`, `audit`; Frontend `features/mandates`

**Performance Goals**: Setzen mit 100 Positionen in unter einer Minute (SC-001); Listen, Suche und Einzug lesen nicht mehr als bisher

**Constraints**: Die Anwendung hat kein Änderungsrecht an abgeschlossenen Versionen (ADR 0020); der Einzug darf nie falsch entfallen

**Scale/Scope**: 2 neue Endpunkte, 1 neuer Dialog, OpenAPI 1.46.0

Keine offenen NEEDS CLARIFICATION. Jochen hat FR-012 am 2026-12-29 entschieden.

## Threat Model

**Schützenswert**: Versicherungsschutz und Beitrag des Mitglieds, Positionen und Fotos bis zur Rücknahme, Nachweis der Vorgänge.

**Vertrauensgrenzen**: Browser ↔ Server; Vertrauensperson ↔ fremde Mandate; Modul `mandate` ↔ `contribution` und `export`.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-N1 | Setzen fremder Mandate, Erraten von Kennungen | Suche nur in eigenen Mandaten, sonst 404 mit Sicherheitsereignis | `ForeignMandateAccessIT`, `AuthorizationMatrixIT` |
| T-N2 | Schnittstelle umgeht die Regeln (nicht gekündigt, offene Version, Tag in der Vergangenheit oder nach Vertragsende) | Prüfung am Server, ganz abweisen | `ZeroVersionIT` |
| T-N3 | Beitrag entfällt zu Unrecht (nach dem Stichtag, Vorjahr, aufgehobene Version) | nur wenn die 0-€-Version am Bezugstag gilt und die Summe am Stichtag 0 ist | `ContributionZeroVersionIT` |
| T-N4 | Aufgehobene Version zählt an einer Stelle weiter | eine Stelle liefert die geltenden Versionen; Test je Leser | `ZeroVersionIT`, `ContributionZeroVersionIT` |
| T-N5 | Positionen oder Fotos gehen verloren | Wiederherstellung aus der unveränderlichen Version; Aufräumlauf schont ihre Fotos | `ZeroVersionRevocationIT` |
| T-N6 | Mitglied verliert Schutz ohne sein Wissen | Dialog, Satz auf dem Schein, Unterschrift auf Papier, Protokoll mit Benutzer | `ZeroVersionDialog.test.tsx`, `InsuranceDocumentTest` |
| T-N7 | Halb gespeicherter Schritt, zwei Fenster | eine Transaktion über `versionStep` und `changeTerminations`, Version des Mandats | `ZeroVersionIT` |
| T-N8 | Mandatsdaten in Logs, Adressen, Browser-Speicher | `toString` ohne Werte, Tag und Nummer nur im Rumpf | `MarkerValueLeakIT` |

Kein neues Restrisiko: Eine Vertrauensperson kann schon heute jede Position löschen; die reservierte Nummer R-35 bleibt frei.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; nur eigene Mandate; kein neues Restrisiko | ✅ | ✅ |
| II Eingabeprüfung | Tag, Bestätigung und Zustand am Server geprüft | ✅ | ✅ |
| III Modulith | `ContributionMandates` bleibt die einzige Schnittstelle zum Beitrag; das Modul `contribution` ändert sich nicht | ✅ | ✅ |
| IV Lesbarkeit | eigene Klasse `ZeroVersions`; `MandateService` bekommt keine Fachregel | ✅ | ✅ |
| V Dokumentation | Doku-Kommentare, OpenAPI, READMEs, ADR 0040, Aufbewahrung, Release-Notiz | ✅ | ✅ |
| VI Test-First | je Schritt zuerst der fehlschlagende Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Sammlung, keine neue Versionsart, kein allgemeines Aufheben | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/045-mandat-auf-null-setzen/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/
├── audit/ChangeAction.java                         # MANDATE_ZEROED
├── mandate/internal/LiftedVersion.java             # neu: Eintrag am Mandat
├── mandate/internal/ZeroVersions.java              # neu: setzen, wiederherstellen, wieder gelten lassen
├── mandate/internal/{Termination,TerminationHistory,MandateDocument,MandateRepository,MandateService}.java
├── mandate/internal/{MandateVersionStore,MandateVersions,MandateTerminations,PolicyholderChangeService}.java
├── mandate/internal/{ContributionMandatesService,ContributionFloors,SearchMandates,ReviewCandidates}.java
├── mandate/internal/{OrphanPhotoCleanup,MandateRetentionService,MandateExportService,RetentionFields}.java
├── mandate/internal/web/ZeroVersionController.java # neu; dazu VersionController, MandateResponse, RevocationUndoResponse
├── mandate/internal/document/                      # Satz „kein Versicherungsschutz ab …“
└── export/internal/{ExportFormat,ExportWriter}.java
frontend/src/features/mandates/                     # ZeroVersionDialog, zeroVersionApi, TerminationSection, VersionBar, VersionHistory, …
frontend/e2e/us65-mandat-auf-null-setzen.spec.ts
```

**Structure Decision**: bestehende Webanwendung, keine neuen Module.

## Umsetzungsreihenfolge und Risiken

1. Felder am Mandat, Lesen nur geltender Versionen (Verhalten sonst unverändert).
2. Setzen mit Dokument, Sperren.
3. Beitrag, dann Rücknahme und Berichtigungen, Fotos.
4. Export, OpenAPI, Oberfläche, E2E, Doku.

Parallel arbeiten #60 und #78 an OpenAPI und Release-Hinweisen; Mergereihenfolge #60, #94, #78.

## Complexity Tracking

Keine Abweichungen.

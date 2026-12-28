# Implementation Plan: Datum der Aushändigung berichtigen

**Branch**: `b-/project-thread-1ao3uw` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md) |
**Issue**: [#176](https://github.com/t08094a/vera-next/issues/176)

**Input**: Feature specification from `/specs/039-aushaendigung-berichtigen/spec.md`

## Summary

Ein falsches Datum „Unterlagen ausgehändigt am“ lässt sich über eine eigene Funktion berichtigen, mit Begründung und
Nachfrage. Der Server prüft es mit derselben Regel wie beim Abschluss, bezogen auf den Tag, an dem Version 1 abgeschlossen
wurde, und speichert Datum und Eintrag `HANDOVER_CORRECTED` in einer Transaktion. Das geht auch bei gekündigten und
archivierten Mandaten, nie ohne gespeichertes Datum. Der Widerspruch liest wie bisher das Datum am Mandat und rechnet damit
von selbst richtig. Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: MongoDB, vorhandene Felder und Sammlungen; keine Migration, keine neuen Rechte ([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung, Geschäftsregeln), V8 (Autorisierung), V14
(Datum und Begründung nicht in Adresse, Logs und Browser-Speicher), V15 (Nebenläufigkeit: Version), V16 (Protokoll)

**Testing**: JUnit (Unit, Modul, Integration mit Testcontainers), Vitest, Playwright

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `audit`, `export` und `organisation` (nur Text der Häufigen Fragen),
Frontend `features/mandates`

**Performance Goals**: unverändert; je Aufruf ein zusätzlicher Lesezugriff auf Version 1

**Constraints**: Fristen und Regeln des Widerspruchs, Export für die Finanzbehörde und Beitrag unverändert

**Scale/Scope**: 2 neue Endpunkte, 1 neuer Dialog, OpenAPI 1.40.0

Keine offenen NEEDS CLARIFICATION.

## Threat Model

**Schützenswert**: Datum der Aushändigung (Beginn der Widerspruchsfrist), Nachweis der Berichtigung, Begründung als Freitext,
Unveränderbarkeit archivierter Mandate.

**Vertrauensgrenzen**: Browser ↔ Server; Vertrauensperson ↔ fremde Mandate; Vertrauensperson ↔ Mitglied (Frist).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-B1 | Datum außerhalb der Regel über die Schnittstelle | Prüfung am Server mit derselben Klasse wie beim Abschluss, bezogen auf Version 1 | `HandoverCorrectionIT` (Grenztage) |
| T-B2 | Vertrauensperson verschiebt die Frist absichtlich | enger Zeitraum, Begründung, Nachfrage, unveränderlicher Eintrag mit altem und neuem Datum, 20 Änderungen je Tag | `HandoverCorrectionIT`; Restrisiko R-30 |
| T-B3 | Berichtigung an fremden Mandaten, Erraten von Kennungen | Suche nur in eigenen Mandaten, sonst 404 mit Sicherheitsereignis | `ForeignMandateAccessIT`, `AuthorizationMatrixIT` |
| T-B4 | Mandat ohne Datum bekommt eines, vorhandenes wird entfernt | 409 `HANDOVER_NOT_CORRECTABLE`; Datum Pflicht; Bedingung auch in der Datenbankabfrage | `HandoverCorrectionIT` |
| T-B5 | Ausnahme für archivierte Mandate öffnet weitere Änderungen | die Abfrage setzt nur Datum, Version und Zeitpunkt | `HandoverCorrectionIT` |
| T-B6 | Datum ohne Eintrag oder Eintrag ohne Datum (Teilfehler, zwei Fenster, Löschlauf) | eine Transaktion, Version, Marken des Löschlaufs in der Bedingung | `HandoverCorrectionIT` |
| T-B7 | Datum oder Begründung in Logs, Adressen, Sicherheitsereignissen, Browser-Speicher | nur im Body; Fehler nennen Feld und Code; keine Zwischenspeicherung als Entwurf | `MarkerValueLeakIT`, `HandoverCorrectionDialog.test.tsx` |
| T-B8 | Begründung als Einfallstor (Skript, Steuerzeichen, Übergröße) | Positivliste, 500 Zeichen, Ausgabe nur als Text | `HandoverCorrectionIT` |
| T-B9 | Begründung überlebt die Löschung des Datums oder gelangt an die Finanzbehörde | Klasse „nicht aufbewahrungspflichtig“; Feld nur im Vollexport | `RetentionFieldsTest`, `ReduceIT`, `MandateExportIT`, `ExportFormatContractTest` |

Restrisiko: T-B2 innerhalb des Zeitraums, neu als R-30 in `docs/risk-acceptance.md`, am 2026-12-28 von Jochen akzeptiert.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; nur eigene Mandate; Restrisiko benannt | ✅ | ✅ |
| II Eingabeprüfung | Datum, Begründung, Bestätigung und Version am Server geprüft, abgewiesen statt korrigiert | ✅ | ✅ |
| III Modulith | `mandate` nutzt nur vorhandene veröffentlichte Schnittstellen (`HandoverRules`, `ChangeLog`) | ✅ | ✅ |
| IV Lesbarkeit | eigene Klassen für Regel und Vorgang; `MandateService` bekommt nur den Speicherschritt | ✅ | ✅ |
| V Dokumentation | Doku-Kommentare, OpenAPI 1.40.0, README `mandate`, `audit`, `export`, Hinweise in 001 und 033, Exportformat, Aufbewahrung, Risiken, Release-Notiz; keine ADR nötig (research) | ✅ | ✅ |
| VI Test-First | je Schritt zuerst der fehlschlagende Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Sammlung, keine Freigabe, keine Anzeige des Protokolls | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/039-aushaendigung-berichtigen/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/
├── audit/ChangeAction.java                    # HANDOVER_CORRECTED
├── export/internal/ExportFormat.java          # Vorgang, Feld nur im Vollexport
└── mandate/internal/
    ├── HandoverDates.java                     # neu: eine Regel für Abschluss und Berichtigung
    ├── HandoverCorrections.java               # neu: Zeitraum und Berichtigung
    ├── MandateVersions.java                   # nutzt HandoverDates
    ├── MandateService.java, MandateRepository.java, MandateDocument.java   # Speicherschritt
    ├── MandateDeadlines.java                  # Dauer der Frist an einer Stelle
    ├── RetentionFields.java                   # Klasse der Begründung
    ├── validation/MandateInputValidator.java  # Prüfung eines Freitexts wiederverwendbar
    └── web/HandoverController.java            # neu
backend/src/main/resources/organisation/faq.json
frontend/src/features/mandates/                # HandoverCorrectionDialog, handoverApi, HandoverField, Mandatsseite
frontend/e2e/us59-aushaendigung-berichtigen.spec.ts
specs/001-mandatsverwaltung/contracts/openapi.yaml, frontend/src/shared/api/schema.d.ts (erzeugt)
```

**Structure Decision**: bestehende Webanwendung, keine neuen Module.

## Umsetzungsreihenfolge und Risiken

1. Grundlagen: Vorgangsart, Klasse des Felds, Export.
2. Regel auslagern, Berichtigung im Backend mit Endpunkten.
3. OpenAPI, erzeugte Typen, Dialog und Mandatsseite.
4. Ausnahmen (gekündigt, archiviert, ohne Datum), E2E, Doku, Sicherheitsprüfung.

Risiko: Die mitgelieferten Häufigen Fragen ändern sich nur dort, wo Administratoren sie noch nicht bearbeitet haben. Die
Release-Notiz weist darauf hin.

## Complexity Tracking

Keine Abweichungen.

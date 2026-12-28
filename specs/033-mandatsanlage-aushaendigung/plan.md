# Implementation Plan: Mandatsanlage mit Entwurf und Aushändigung

**Branch**: `b-/project-thread-h57ul9` | **Date**: 2026-12-27 | **Spec**: [spec.md](spec.md) |
**Issue**: [#163](https://github.com/t08094a/vera-next/issues/163)

**Input**: Feature specification from `/specs/033-mandatsanlage-aushaendigung/spec.md`

## Summary

„Neues Mandat“ verliert Versicherungssummen und Aushändigung. Ohne `insuredSums` legt der Server neun Summen
mit 0,00 € an. Das Datum der Aushändigung gehört nicht mehr zur Eingabe des Mandats; `closeVersion` verlangt es
für Version 1, prüft es gegen den Tag des Abschlusses und speichert es in der Transaktion des Abschlusses.
Mandate aus dem Altsystem sind ausgenommen (FR-013, Kennzeichen `openVersion.takenOver`). Die
Höchstzahl der Tage liegt mit Gültigkeitsdatum in den Einstellungen der Organisation (Voreinstellung 20). Die
Überschrift der Mandatsseite nennt Nummer und Name. Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9 (`strict`),
Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: MongoDB; Dokument `handover_rules` in der vorhandenen Sammlung `organisation`, keine Migration,
keine neuen Rechte ([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung), V8 (Autorisierung der neuen
Endpunkte), V14 (Name nicht in Adresse und Fenstertitel), V15 (Nebenläufigkeit: Version), V16 (Protokoll)

**Testing**: JUnit (Unit, Modul, Integration mit Testcontainers), Vitest, Playwright

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate` und `organisation`, Frontend `features/mandates` und
`features/admin`

**Performance Goals**: unverändert; ein zusätzlicher Lesezugriff per ID beim Abschluss und je `sum-limits`

**Constraints**: Widerspruch (001 FR-068), Export, Aufbewahrung und Beitrag unverändert; Modul `contribution`,
Sicherheitskonfiguration, Abhängigkeiten und `deploy/` bleiben unberührt (parallel #132, #65)

**Scale/Scope**: 2 neue Endpunkte, 1 neue Verwaltungsseite, OpenAPI 1.36.0

Keine offenen NEEDS CLARIFICATION.

## Threat Model

**Schützenswert**: Datum der Aushändigung (Beginn der Widerspruchsfrist, nachträglich nicht änderbar),
Versicherungssummen, Name des Versicherungsnehmers, Einstellung der Höchstzahl der Tage.

**Vertrauensgrenzen**: Browser ↔ Server; Vertrauensperson ↔ Administrator (Einstellungen).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-H1 | Datum an der Prüfung vorbei gesetzt oder nachträglich geändert (verschobene Widerspruchsfrist) | Feld nicht mehr in `MandateInput` (400); nur der Abschluss von Version 1 setzt es; ab Version 2 `NOT_ALLOWED` | `MandateHandoverIT` |
| T-H2 | Künftiges oder zu altes Datum über die Schnittstelle | Prüfung am Server gegen den Tag des Abschlusses in Europe/Berlin und die an diesem Tag gültige Höchstzahl | `MandateHandoverIT` (Grenztage) |
| T-H3 | Abschluss ohne Datum oder Datum ohne Abschluss (Teilfehler, zwei Fenster) | eine Transaktion, Version des Mandats | `MandateHandoverIT`, `VersionDocumentFailureIT` |
| T-H4 | Unbefugte ändern die Höchstzahl | `/api/admin/**` nur für Administratoren, erneute Anmeldung, Verlauf, Sicherheitsereignis | `AuthorizationMatrixIT`, `HandoverRulesIT` |
| T-H5 | Unsinnige Einstellung verhindert jeden Abschluss oder hebt die Grenze auf | 1 bis 365 Tage, erster Eintrag ab 1900, keine doppelten Tage | `HandoverRulesValidationTest` |
| T-H6 | Fehlende Summen beim Ändern löschen Beträge | beim Ändern bleibt `insuredSums` Pflicht | `MandateHandoverIT` |
| T-H7 | Name in Adresse, Fenstertitel, Browserverlauf oder Logs | Name nur in der Überschrift; Fehler nennen Feld und Code | `MandateDetailPage.test.tsx`, `MarkerValueLeakIT` |
| T-H8 | Pflicht umgangen, indem ein Mandat als übernommen ausgegeben wird | Kennzeichen setzt nur die Übernahme (024) und für den Bestand der Start anhand des Eintrags `IMPORTED`, kein Feld einer Anfrage (400); mit Datum `NOT_ALLOWED` | `LegacyImportIT`, `MandateHandoverIT`, `TakenOverBootstrapIT` |

Restrisiko: keines über den Stand vor 033 hinaus.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; neue Endpunkte nur für Administratoren mit erneuter Anmeldung | ✅ | ✅ |
| II Eingabeprüfung | Datum, Tage und Einträge am Server geprüft, abgewiesen statt korrigiert | ✅ | ✅ |
| III Modulith | `mandate` nutzt die neue veröffentlichte Schnittstelle `HandoverRules` von `organisation`; die Abhängigkeit besteht schon | ✅ | ✅ |
| IV Lesbarkeit | Prüfung des Datums in einer Methode, `ValidatedMandate` entfällt | ✅ | ✅ |
| V Dokumentation | Doku-Kommentare, OpenAPI 1.36.0, README `mandate` und `organisation`, Hinweise in 001, 017, 020, 024, Release-Notiz; keine ADR nötig (research) | ✅ | ✅ |
| VI Test-First | je Schritt zuerst der fehlschlagende Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Sammlung; Einträge ohne Enddatum; dritte Kopie ausgelagert (R5) | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/033-mandatsanlage-aushaendigung/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/organisation/
├── HandoverRules.java                     # veröffentlicht: Höchstzahl der Tage an einem Tag
└── internal/HandoverRulesPeriod.java, HandoverRulesInput.java, HandoverRulesValidation.java,
    HandoverRulesService.java, CalendarDays.java, OrganisationStore.java, OrganisationService.java,
    web/AdminOrganisationController.java, web/OrganisationController.java, web/OrganisationViews.java
backend/src/main/java/de/vera/next/mandate/internal/
├── OpenVersion.java, MandateImports.java      # Kennzeichen „übernommen“ (FR-013)
├── TakenOverBootstrap.java                    # Kennzeichen für den Bestand (FR-013)
├── MandateVersions.java, MandateService.java, MandateDeadlines.java, MandateView.java
├── validation/MandateInputValidator.java  # ValidatedMandate entfällt
└── web/MandateInput.java, web/MandateResponse.java, web/VersionController.java
frontend/src/features/mandates/            # Formular, Dialog, Mandatsseite, versionsApi
frontend/src/features/admin/HandoverRulesPage.tsx, organisationApi.ts, OrganisationPage.tsx
frontend/src/features/drafts/draftFields.ts
frontend/e2e/                              # us55 neu, Helfer und betroffene Abläufe
specs/001-mandatsverwaltung/contracts/openapi.yaml, frontend/src/shared/api/schema.d.ts (erzeugt)
```

**Structure Decision**: bestehende Webanwendung, keine neuen Module.

## Umsetzungsreihenfolge und Risiken

1. Einstellung im Modul `organisation` (Prüfung, Speicherung, Endpunkte).
2. Abschluss mit Datum, danach Eingabe ohne Datum; Anlage ohne Summen.
3. OpenAPI, erzeugte Typen, Oberfläche.
4. E2E, Doku, Sicherheitsprüfung.

Risiken: Viele Tests schließen Version 1 oder bauen `MandateInput`; die Helfer werden zuerst umgestellt.
PR #170 ändert `MandateDetailPage.test.tsx` und `e2e/support/mandates.ts`; vor dem PR `main` einarbeiten.

## Complexity Tracking

Keine Abweichungen.

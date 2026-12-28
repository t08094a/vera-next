# Implementation Plan: Wechsel des Versicherungsnehmers

**Branch**: `b-/project-thread-0twi5a` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md) |
**Issue**: [#83](https://github.com/t08094a/vera-next/issues/83)

**Input**: Feature specification from `/specs/042-versicherungsnehmer-wechsel/spec.md`

## Summary

Ein Wechsel ist ein Eintrag im verschlüsselten Mandatsinhalt: Grund, Übergang, Kenntnis, Aushändigung und die Angaben des
bisherigen Versicherungsnehmers. Er gehört zu einer Version ab Version 2. Aus diesen Einträgen leitet eine Stelle ab, wessen
Angaben zu einer Version gehören und wer ein Wirtschaftsjahr zahlt. Nach einer Hofübergabe gibt es zwei neue Kündigungsarten mit
einer einstellbaren Frist; die Art „wegen Todesfalls“ entfällt. Details: [research.md](research.md), ADR 0037.

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: MongoDB, vorhandene Sammlungen; keine Migration, keine neuen Rechte ([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung, Geschäftsregeln), V8 (Autorisierung), V14
(Datenschutz), V15 (Nebenläufigkeit), V16 (Protokoll)

**Testing**: JUnit (Unit, Modul, Integration mit Testcontainers), Vitest, Playwright

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `contribution`, `export`, `organisation`, `audit`, `web`; Frontend
`features/mandates` und `features/admin`

**Performance Goals**: unverändert; der Einzug liest je Mandat dieselben Dokumente wie bisher

**Constraints**: Ein Einzug darf nie Name und Konto verschiedener Personen mischen; Prämiensatz und Beitragsregel unverändert

**Scale/Scope**: 4 neue Endpunkte, 2 neue Seiten, OpenAPI 1.43.0

Keine offenen NEEDS CLARIFICATION. FR-017 wartet auf Jochens Bestätigung und steckt in einer Methode.

## Threat Model

**Schützenswert**: Angaben beider Versicherungsnehmer, Bankverbindung (wer zahlt), Grund „Erbfall“, Fristen, Nachweis des Wechsels.

**Vertrauensgrenzen**: Browser ↔ Server; Vertrauensperson ↔ fremde Mandate; Modul `mandate` ↔ `contribution` und `export`.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-W1 | Einzug vom falschen Konto (offener Wechsel, früheres Jahr, Kündigung des Erwerbers) | Name, Anschrift, Konto, Referenz und Unterschriftsdatum kommen immer aus einem Objekt `Payer` | `PolicyholderChangesTest`, `ContributionPayerIT` |
| T-W2 | Wechsel an fremden Mandaten, Erraten von Kennungen | Suche nur in eigenen Mandaten, sonst 404 mit Sicherheitsereignis | `ForeignMandateAccessIT`, `AuthorizationMatrixIT` |
| T-W3 | Umgehung der Regeln über die Schnittstelle (Datum, Grund, Version 1, zweiter Wechsel) | Prüfung am Server, ganz abweisen | `PolicyholderChangeIT` |
| T-W4 | Kündigung außerhalb der Frist oder ohne Hofübergabe | Regel am Server mit gespeichertem Wechsel und Einstellung | `AcquirerTerminationIT`, `TerminationRulesTest` |
| T-W5 | Verwerfen oder Zurücknehmen mischt Angaben beider Personen | Rückkehr über dieselbe Ableitung, Test je Feld | `PolicyholderChangeIT` |
| T-W6 | Personenbezogene Daten oder „Erbfall“ in Logs, Ereignissen, Klartextfeldern, Browser-Speicher | Grund und Daten nur im verschlüsselten Inhalt; `toString` ohne Werte; kein Entwurf | `MarkerValueLeakIT`, `PolicyholderChangePage.test.tsx` |
| T-W7 | Kontaktdaten oder Aushändigung überleben die Kürzung | `RetentionFields` und Kürzung des Eintrags in Inhalt und Versionen | `RetentionFieldsTest`, `ReduceIT` |
| T-W8 | Halb gespeicherter Wechsel, zwei Fenster | eine Transaktion über `versionStep`, Version | `PolicyholderChangeIT` |
| T-W9 | Frist unter dem gesetzlichen Mindestmaß | Untergrenze 1 Monat fest am Server | `AcquirerTerminationRulesValidationTest` |
| T-W10 | Absichtlich falscher Tag des Übergangs verschiebt Frist oder Zahler | Nachfrage, Protokoll mit altem und neuem Wert, Begrenzung auf die Vergangenheit | Restrisiko R-33 |

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; nur eigene Mandate; Restrisiko benannt | ✅ | ✅ |
| II Eingabeprüfung | vorhandener Validator für Person, Anschrift, Bank; Daten und Grund am Server | ✅ | ✅ |
| III Modulith | `ContributionMandates` bleibt die einzige Schnittstelle zum Beitrag; `organisation` veröffentlicht nur die Regel | ✅ | ✅ |
| IV Lesbarkeit | eigene Klassen für Eintrag, Ableitung und Vorgang; `MandateService` bekommt keine Fachregel | ✅ | ✅ |
| V Dokumentation | Doku-Kommentare, OpenAPI, READMEs, ADR 0037, Aufbewahrung, Risiken, Release-Notiz | ✅ | ✅ |
| VI Test-First | je Schritt zuerst der fehlschlagende Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Sammlung, keine Entwürfe, keine zweite Versionsart | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/042-versicherungsnehmer-wechsel/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/
├── audit/ChangeAction.java                       # POLICYHOLDER_CHANGED, POLICYHOLDER_CHANGE_WITHDRAWN
├── organisation/AcquirerTerminationRules.java    # neu, dazu internal/AcquirerTerminationRules*
├── mandate/RunningMandate.java, ContributionMandates.java   # Referenz, Unterschrift, Wirtschaftsjahr
├── mandate/internal/PolicyholderChange.java      # neu: Eintrag
├── mandate/internal/PolicyholderChanges.java     # neu: Ableitung (Stand je Version, Zahler)
├── mandate/internal/PolicyholderChangeService.java  # neu: erfassen, zurücknehmen
├── mandate/internal/{MandateContent,MandateVersions,VersionChanges,HandoverCorrections,MandateTerminations,…}.java
├── mandate/internal/web/PolicyholderChangeController.java   # neu
├── contribution/internal/CollectionCalculator.java
└── export/internal/ExportFormat.java
frontend/src/features/mandates/                   # PolicyholderChangePage, PolicyholderChangeSection, Kündigung, Abschluss
frontend/src/features/admin/AcquirerTerminationRulesPage.tsx
frontend/e2e/us62-versicherungsnehmer-wechsel.spec.ts
```

**Structure Decision**: bestehende Webanwendung, keine neuen Module.

## Umsetzungsreihenfolge und Risiken

1. Einstellung, Vorgangsarten, Eintrag im Inhalt mit Aufbewahrung und Export.
2. Wechsel erfassen, zurücknehmen, abschließen, verwerfen, berichtigen.
3. Kündigungsarten, dann Zahler im Einzug.
4. OpenAPI und Oberfläche, E2E, Doku.

Risiko: #72 druckt parallel das SEPA-Formular mit Mandatsreferenz. Wer später gemergt wird, nutzt dieselbe Referenz (FR-017).

## Complexity Tracking

Keine Abweichungen.

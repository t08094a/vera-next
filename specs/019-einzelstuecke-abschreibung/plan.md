# Implementation Plan: Einzelstücke über 50.000 € mit jährlicher Abschreibung

**Branch**: `019-einzelstuecke-abschreibung` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md) |
**Issue**: [#92](https://github.com/t08094a/vera-next/issues/92)

**Input**: Feature specification from `/specs/019-einzelstuecke-abschreibung/spec.md`

## Summary

Positionen des Toten Inventars (2a, 2b, 2c) mit Betrag je Stück über der Wertgrenze erhalten
Einzelstück-Angaben: zwei Bedingungen, das Datum „Erste Abschreibung zum“ und optionale
Zusatzangaben (`Position.singleItem`, research R1). Das Mandat erhält „Versicherungsbetrieb ist
gewerblich“ (`MandateContent.commercialOperation`, R2).

Den Abschreibungsplan berechnet der Server bei jedem Lesen aus gespeicherten Angaben und den
Abschreibungsregeln, nie gespeichert (R4, ADR 0019). Eine Rechenstelle `DepreciationPlan`
liefert je Einzelstück die Zeilen je 1. Januar; `MandateResponse` trägt Pläne und die Werte von
2c und Vorsorge zum heutigen Tag (R5). Gespeicherte Summen, Gesamtsumme, Änderungsprotokoll und
Beitrag bleiben unberührt.

Die Regeln (Wertgrenze, Anteil außerhalb, Satz, Untergrenze) pflegt der Administrator im Modul
`organisation` mit Zeiträumen wie die Umsatzsteuersätze (R3); `mandate` liest sie über die neue
veröffentlichte Schnittstelle `SingleItemRules`. Für einen Plan gilt die Fassung zum Datum der
ersten Abschreibung (FR-011). Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript
5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: `MandateContent` (verschlüsselt) um `commercialOperation` und
`positions[].singleItem` erweitert; fehlende Felder gelten als „Nein“ bzw. „kein Einzelstück“,
keine Migration (noch keine Bestandsdaten). Neues Dokument `_id: "single_item_rules"` in der
Sammlung `organisation`, Verlaufsfeld `SINGLE_ITEM_RULES`. Der Plan wird nicht gespeichert.

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung neuer Felder und
Regeln), V8 (Autorisierung: Regeln nur Administrator, Mandat nur zuständige Vertrauensperson),
V16 (Sicherheitsereignis und Verlauf bei Regeländerung)

**Testing**: JUnit `DepreciationPlanTest` (Beispiele 1 und 2, Kappung, Rundung, Fassung),
`SingleItemDetailsTest`, `PositionValidationTest` (Einzelstück-Regeln), `SingleItemRulesValidationTest`,
`SingleItemRulesIT` (Admin-Endpunkte, erneute Anmeldung, Version, Verlauf, Ereignis),
`MandateSingleItemIT` (Anlegen, Ändern, Plan in der Antwort, Werte heute, Gesamtsumme gleich,
kein Protokolleintrag durch Stichtag), `RetentionFieldsTest`, `ExportFormatContractTest`,
`MandateExportIT`, `AuthorizationMatrixIT`, `MandateModuleTest`, `OrganisationModuleTest`.
Vitest `PositionForm.test.tsx`, `MandateForm.test.tsx`, `DepreciationPlan.test.tsx` (neu),
`MandateDetailPage.test.tsx`, `PositionsSection.test.tsx`, `SingleItemRulesPage.test.tsx` (neu).
Playwright `us38-einzelstueck-abschreibung.spec.ts` (neu, Konto `e2e.92`, Administrator
`e2eadmin.19`).

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `organisation`, `export` (Backend),
`features/mandates`, `features/admin` (Frontend)

**Performance Goals**: unverändert. Ein Plan hat höchstens (100 ÷ Satz) Zeilen, bei 0,1 %
also 1.000; je Mandat höchstens 200 Positionen. Die Berechnung beim Lesen ist linear.

**Constraints**: kein Grenzwert fest im Code außer als Voreinstellung der Regeln (Memory-Regel
„limits in settings“, SC-004); Versicherungsschein, Gesamtsumme, Änderungsprotokoll, Beitrag
(009) und Export-Summen unverändert (FR-012, FR-016); Hinweise aus 013 nur mit erfassten Werten
(FR-009); Beträge mit `BigDecimal`, kaufmännisch auf Cent (FR-008)

**Scale/Scope**: 3 neue Endpunkte (Regeln lesen für Vertrauenspersonen, lesen und ändern für
Administratoren), erweiterte Mandats- und Positionsschemata, OpenAPI 1.21.0; Exportschema
erweitert (Version 1 bleibt, nur neue optionale Felder); 1 neue Admin-Seite, 1 neuer Abschnitt
auf der Mandatsseite, Formulare erweitert

Keine offenen NEEDS CLARIFICATION: Die Spec ist am 2026-12-21 geklärt (sechs Antworten von
Jochen), die technischen Entscheidungen stehen in research.md (R1–R10).

## Threat Model

**Schützenswert**: Richtigkeit der Versicherungssumme je Stichtag (Über- oder Unterversicherung
eines Einzelstücks, Vorsorge), Unveränderlichkeit des Versicherungsscheins, Integrität der
Abschreibungsregeln.

**Vertrauensgrenzen**: Browser ↔ Server (Vertrauensperson: eigene Mandate; Administrator:
Regeln, kein Zugriff auf Mandatsinhalte); Modul `mandate` ↔ `organisation` über
`SingleItemRules`.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-A1 | Einzelstück-Angaben per API gesetzt, wo sie nicht gelten (unter der Wertgrenze, außerhalb des Toten Inventars, Anzahl > 1 in 2c, Datum kein 1. Januar) | Server prüft jede Regel (Positivliste, Feldfehler, nie still korrigiert) | `PositionValidatorTest`, `MandateSingleItemIT` |
| T-A2 | Regeln von Nicht-Administratoren geändert | `/api/admin/…` nur Rolle ADMINISTRATOR, erneute Anmeldung ≤ 5 min, Version | `SingleItemRulesIT`, `AuthorizationMatrixIT` |
| T-A3 | Regeländerung verschiebt laufende Pläne rückwirkend | Fassung zum Datum der ersten Abschreibung, fest (FR-011); Test mit späterer Fassung | `DepreciationPlanTest`, `MandateSingleItemIT` |
| T-A4 | Rundungs- oder Gleitkommafehler in Plan oder Werten heute | `BigDecimal`, Satz als Dezimalzahl, Rundung HALF_UP auf Cent je Abschreibung; Beispiele exakt | `DepreciationPlanTest` |
| T-A5 | Anzeige, Plan und Summen widersprechen sich (Frontend rechnet anders) | eine Rechenstelle im Server; Frontend zeigt nur an | `MandateSingleItemIT`, `MandateDetailPage.test.tsx` |
| T-A6 | Abschreibung verändert Versicherungsschein, Beitrag oder Protokoll | Plan nur in der Antwort, nie gespeichert; Gesamtsumme aus gespeicherten Summen | `MandateSingleItemIT`, `ContributionIT` |
| T-A7 | Ungültige oder sich überschneidende Regelzeiträume (Untergrenze über Wertgrenze, Satz 0) | Validierung je Feld, keine Überschneidung, keine Lücke ab dem ersten Zeitraum | `SingleItemRulesValidationTest` |
| T-A8 | Werte in Logs oder Ereignissen | Ereignis nur mit Feldgruppe und Verlaufs-ID; `toString()` der Inhalte geschwärzt | `SingleItemRulesIT`, `SecurityEventLogIT` |

Restrisiko: Die Bedingungen gibt die Vertrauensperson an; VERA prüft sie nicht gegen äußere
Quellen (fachlich nicht möglich).

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model T-A1–T-A8; Regeln nur Administrator mit erneuter Anmeldung; keine Werte in Logs | ✅ | ✅ |
| II Eingabeprüfung | Positivlisten für `singleItem`, `commercialOperation` und Regeln am Server; Negativtests je Regel (R7) | ✅ | ✅ |
| III Modulith | `mandate` nutzt `organisation` nur über `SingleItemRules` (veröffentlicht, wie `TodayVatRates`); `export` über bestehende Exportsicht; keine neue Abhängigkeitsrichtung | ✅ | ✅ |
| IV Lesbarkeit | eine Rechenstelle `DepreciationPlan`; Begriffe wie in der Spec (Einzelstück, Erste Abschreibung zum, Plan) | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc, `contracts/`, OpenAPI 1.21.0, Export-Feldbeschreibung, Modul-READMEs `mandate` und `organisation`, ADR 0019, Hinweise in 011/013/004, `release-notes.md` | ✅ | ✅ |
| VI Test-First | zuerst `DepreciationPlanTest` mit Beispiel 1 und 2, dann Validierung, dann Endpunkte und UI | ✅ | ✅ |
| VII Testschichten | Unit (Plan, Validierung), Integration (Endpunkte, Aufbewahrung, Export), Komponenten (Formulare, Plan, Admin-Seite), E2E je Story (us38) | ✅ | ✅ |
| VIII Einfachheit | Plan berechnet statt gespeichert, kein Stichtagslauf, keine Migration; Regeln nach dem bestehenden Muster der Umsatzsteuersätze | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/019-einzelstuecke-abschreibung/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/api.md        # Delta zu openapi.yaml 1.21.0 und zum Export
├── contracts/ui.md         # Formulare, Mandatsseite, Admin-Seite
├── tasks.md                # /speckit-tasks
└── checklists/requirements.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/organisation/
├── SingleItemRules.java                 # neu, veröffentlicht: Fassung an einem Tag
└── internal/
    ├── SingleItemRulesPeriod.java       # neu: Werte und Zeitraum
    ├── SingleItemRulesInput.java, SingleItemRulesValidation.java  # neu
    ├── SingleItemRulesService.java      # neu: Lesen, Ändern, Verlauf, Ereignis
    └── web/AdminOrganisationController.java, OrganisationController.java  # Endpunkte
backend/src/main/java/de/vera/next/mandate/internal/
├── SingleItemDetails.java               # neu (R1)
├── DepreciationPlan.java                # neu: Berechnung (R4)
├── Position.java, PositionDraft.java    # Feld singleItem, values()
├── MandateContent.java                  # Feld commercialOperation
├── validation/PositionValidator.java, MandateInputValidator.java  # Regeln (R7)
├── RetentionFields.java                 # neue Felder pflichtig
├── MandateRetentionService.java         # behält die neuen Felder
└── web/PositionInput.java, PositionResponse.java, MandateInput.java, MandateResponse.java
backend/src/main/java/de/vera/next/export/internal/
├── ExportFormat.java                    # gewerblich
└── ExportPositions.java                 # Einzelstück-Angaben
frontend/src/features/mandates/
├── SingleItemFields.tsx (+ .test.tsx)   # neu: Angaben im Positionsformular
├── DepreciationPlan.tsx (+ .test.tsx)   # neu: Plan auf der Mandatsseite
├── PositionForm.tsx, MandateForm.tsx, MandateDetailPage.tsx, PositionsSection.tsx (+ Tests)
├── positionsApi.ts, mandateFormValues.ts (Typen aus OpenAPI), singleItemRulesApi.ts (neu)
frontend/src/features/admin/
├── SingleItemRulesPage.tsx (+ .test.tsx)  # neu, wie VatRatesPage
├── AdminNav.tsx, adminApi.ts
frontend/e2e/us38-einzelstueck-abschreibung.spec.ts  # neu (e2e.92, e2eadmin.19)
.github/workflows/ci.yml                 # E2E-Konten bis 92, Admins bis 19
specs/001-mandatsverwaltung/contracts/openapi.yaml   # 1.21.0
specs/011-…/spec.md, specs/013-…/spec.md, specs/004-…/data-model.md  # Verweise auf 019
docs/adr/0019-abschreibung-berechnet.md  # neu
docs/data-retention.md, docs/release-notes.md
```

**Structure Decision**: bestehende Webanwendung; Änderungen in den Modulen `mandate`,
`organisation`, `export` und in den Frontend-Features `mandates` und `admin`.

## Umsetzungsreihenfolge und Risiken

0. OpenAPI 1.21.0 und erzeugte Frontend-Typen (die Typen kommen aus der OpenAPI).
1. `DepreciationPlan` mit Beispiel 1 und 2, Kappung, Rundung (US2, FR-008, FR-010), Tests
   zuerst.
2. Regeln in `organisation`: Zeiträume, Validierung, Admin-Endpunkte, `SingleItemRules` (US3,
   FR-014, FR-015).
3. Datenmodell: `SingleItemDetails`, `commercialOperation`, Validierung, API (US1, FR-001 bis
   FR-007, FR-018).
4. Plan und Werte heute in `MandateResponse` (US2, FR-010 bis FR-013, FR-019).
5. Aufbewahrung, Änderungsprotokoll, Export (FR-016).
6. Frontend: Positionsformular, Mandatsformular, Mandatsseite mit Plan und Hinweis 2a/2b,
   Admin-Seite.
7. E2E us38, CI-Konten, OpenAPI-Abgleich, ADR 0019, Doku, Release-Hinweise, Sicherheitsprüfung.

Risiken:

- **Konstruktoren**: `Position` (13 Aufrufe) und `MandateContent` (9 Aufrufe) bekommen ein
  Feld mehr; Tests und Seeder müssen mit. Neue Felder deshalb zuletzt in der Parameterliste,
  nullable.
- **Regelzeiträume**: Fehlt für das Datum einer ersten Abschreibung eine Fassung (Lücke), gibt
  es keinen Plan. Die Validierung verlangt deshalb lückenlose Zeiträume ab dem ersten.
- **Datum „heute“**: Werte heute hängen vom Datum in Europe/Berlin ab; Tests nutzen eine feste
  `Clock`.

## Complexity Tracking

Keine Abweichungen.

# Implementation Plan: Prüfgrenzen der Einzelwerte

**Branch**: `claude/feature-013-umsetzung-1797506744` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/013-pruefgrenzen-einzelwerte/spec.md`

## Summary

Das Mandatsformular und die Detailseite zeigen Hinweise zu den Einzelwerten 5 bis 7: Vorsorge
über 20 %, Feuerwehrkosten unter 5.000 €, Aufräumungs- und Rettungskosten unter 7,5 % der
Gesamten Versicherungssumme neu. Die Aufräumungs- und Rettungskosten sind gedeckelt: Das
Formular setzt bei zu hoher Eingabe den Höchstbetrag (übrige Summen × p ÷ (100 − p)) und sagt
es; der Server weist ein Mandat über dem Höchstbetrag mit einem Feldfehler ab. Ein Knopf schlägt
die Vorsorge so vor, dass sie 15 % einer auf volle 1.000 € aufgerundeten Gesamtsumme ergibt.
Den Höchstanteil p (Vorgabe 15 %, 1 bis 50 %, eine Nachkommastelle) pflegen Administratoren auf
der neuen Verwaltungsseite „Prüfgrenzen“; gespeichert wird er wie die Umsatzsteuersätze (008)
im Modul `organisation` mit Version, Verlauf und Sicherheitsereignis.
Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript
5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert; keine neue Abhängigkeit

**Storage**: neues Dokument `_id: "sum_limits"` in der bestehenden Sammlung `organisation`,
Verlauf in `organisation_history` (Feld `CLEARANCE_LIMIT`); keine neue Sammlung, keine neuen
Rechte der Rolle `veraApp`, keine Änderung an Mandatsdaten, Export oder Löschfristen

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung), V8 (Autorisierung
der Verwaltungsseite), V16 (Protokollierung) – [asvs-level2.md](asvs-level2.md)

**Testing**: JUnit `ClearanceLimitValidationTest`, `ClearanceCapTest` (Rechnung),
`SumLimitsIT`, `MandateClearanceLimitIT`, `AuthorizationMatrixIT`; Vitest `sumLimits.test.ts`,
`MandateForm.test.tsx`, `MandateDetailPage.test.tsx`, `SumLimitsPage.test.tsx`; Playwright
`us32-pruefgrenzen.spec.ts`

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Frontend, Module `organisation` und `mandate` im Backend

**Performance Goals**: Hinweise ohne merkliche Verzögerung (< 50 ms, rein lokal); eine
zusätzliche Leseanfrage beim Öffnen von Formular und Detailseite

**Constraints**: keine Gleitkommarechnung (Cent als `BigInt` bzw. `BigDecimal`, Prozent in
Zehnteln); CSP unverändert; Hinweise als Text, nicht nur farbig (Barrierefreiheit wie 001)

**Scale/Scope**: 1 neues Rechenmodul (Frontend), 1 neue Verwaltungsseite
`/verwaltung/pruefgrenzen`, 3 neue Endpunkte, 1 neue Prüfung beim Speichern von Mandaten,
OpenAPI 1.16.0

## Threat Model

**Schützenswert**: Richtigkeit der Versicherungssummen (zu hohe Aufräumungskosten =
Überversicherung, zu niedrige Vorsorge = Unterversicherung); Richtigkeit und Nachvollziehbarkeit
des Höchstanteils.

**Vertrauensgrenzen**: Browser der Vertrauensperson bzw. des Administrators ↔ Server
(unverändert).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-P1 | Umgehung des Deckels im Browser (manipulierte Anfrage) | Server rechnet den Höchstbetrag selbst mit dem gespeicherten Anteil und weist ab (FR-012, 422 `ABOVE_LIMIT`), korrigiert nicht stillschweigend | `MandateClearanceLimitIT` |
| T-P2 | Falsche Beträge durch Rundung | Ganzzahlrechnung in Cent und Zehntelprozent, Höchstbetrag abgerundet; Frontend und Backend mit denselben Testfällen | `sumLimits.test.ts`, `ClearanceCapTest` (SC-002) |
| T-P3 | Unbefugte oder heimliche Änderung des Höchstanteils (z. B. übernommenes Admin-Konto setzt 50 %) | nur Rolle Administrator, erneute Anmeldung ≤ 5 min, Version, Verlauf mit altem und neuem Wert auf der Seite „Organisation“, Sicherheitsereignis `ORGANISATION_CHANGED` | `SumLimitsIT`, `AuthorizationMatrixIT` |
| T-P4 | Ungültiger Anteil (0, 100, Text, Markup, Exponent) | Positivliste `^[0-9]{1,2}(\.[0-9])?$`, Bereich 1,0–50,0 am Server; Schema `additionalProperties: false` | `ClearanceLimitValidationTest`, `SumLimitsIT` |
| T-P5 | Anteil nicht ladbar | Formular nennt es und deckelt nicht; Server prüft trotzdem | `MandateForm.test.tsx` |
| T-P6 | Gesenkter Anteil sperrt bestehende Mandate | Formular setzt beim Öffnen den Höchstbetrag mit Hinweis; Detailseite zeigt „über dem Höchstbetrag“; Positionsänderungen prüft der Server nicht (research R5) | `MandateForm.test.tsx`, `MandateDetailPage.test.tsx` |
| T-P7 | Ausspähen des Anteils | unkritisch (keine Personendaten), trotzdem nur angemeldete Vertrauenspersonen und Administratoren | `AuthorizationMatrixIT` |

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; Verwaltungsendpunkt nur Administrator mit erneuter Anmeldung; Server erzwingt den Deckel | ✅ | ✅ |
| II Eingabeprüfung | Anteil nach Positivliste und Bereich am Server; Summen wie bisher geprüft, Deckel zusätzlich | ✅ | ✅ |
| III Modulith | Anteil im Modul `organisation`, veröffentlicht über die Schnittstelle `ClearanceCostLimit` (wie `TodayVatRates`); `mandate` hängt nur davon ab | ✅ | ✅ |
| IV Lesbarkeit | Grenzen als benannte Konstanten; eine Rechenfunktion je Regel | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc; `contracts/`; Modul-README `organisation`; `release-notes.md`; kein ADR (Muster aus 008) | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test | ✅ | ✅ |
| VII Testschichten | Unit (Rechnung, Prüfung), Integration (Endpunkte, Speichern), Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | feste Grenzen als Konstanten, nur der Höchstanteil einstellbar; bestehende Sammlung | ✅ | ✅ |

**Ergebnis**: bestanden. Sicherheitsprüfung als kurze Ergänzung (security-review.md bei der
Umsetzung).

## Project Structure

### Documentation (this feature)

```text
specs/013-pruefgrenzen-einzelwerte/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/api.md        # Delta zu openapi.yaml 1.16.0
├── contracts/ui.md         # Hinweistexte, Deckel, Vorschlag, Verwaltungsseite
├── asvs-level2.md
├── security-review.md      # bei der Umsetzung
├── tasks.md                # /speckit-tasks
└── checklists/requirements.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/organisation/
├── ClearanceCostLimit.java                    # neu: veröffentlichte Schnittstelle (Anteil)
└── internal/
    ├── ClearanceLimitValidation.java          # neu: Positivliste, Bereich (R10)
    ├── ClearanceCostLimitService.java         # neu: liest den Anteil für `mandate`
    ├── StoredSumLimits.java                   # neu: Anteil, Version, letzte Änderung
    ├── OrganisationService/Store/Collections  # Speichern, Version, Verlauf, Ereignis
    └── web/OrganisationController, AdminOrganisationController, OrganisationViews
backend/src/main/java/de/vera/next/mandate/internal/
├── ClearanceCap.java                          # neu: Höchstbetrag (FR-005)
└── MandateService.java                        # Prüfung bei Anlegen und Ändern (FR-012)
backend/src/main/java/de/vera/next/web/internal/FrontendRoutes.java  # /verwaltung/pruefgrenzen
frontend/src/features/mandates/
├── sumLimits.ts (+ .test.ts)                  # neu: Hinweise, Deckel, Vorschlag in Cent
├── sumLimitsApi.ts                            # neu: Anteil laden
├── SumLimitHints.tsx                          # neu: Hinweise am Feld
├── MandateForm.tsx (+ .test.tsx)              # Hinweise, Deckel, Vorschlag-Knopf
├── MandateDetailPage.tsx (+ .test.tsx)        # Hinweise bei den Einzelwerten
└── fieldMessages.ts                           # ABOVE_LIMIT
frontend/src/features/admin/
├── SumLimitsPage.tsx (+ .test.tsx)            # neu: Verwaltungsseite „Prüfgrenzen“
├── organisationApi.ts, AdminNav.tsx           # Endpunkte, Link
└── OrganisationPage.tsx                       # Verlauf zeigt CLEARANCE_LIMIT
frontend/src/app/Router.tsx                    # Route
specs/001-mandatsverwaltung/contracts/openapi.yaml  # 1.16.0
frontend/e2e/us32-pruefgrenzen.spec.ts         # neu
docs/release-notes.md
```

**Structure Decision**: bestehende Webanwendung; Einstellung im Modul `organisation` nach dem
Muster der Umsatzsteuersätze (008), Prüfung im Modul `mandate`.

## Umsetzungsreihenfolge und Risiken

1. Rechnung (`sumLimits.ts`, `ClearanceCap`) mit gemeinsamen Testfällen.
2. Einstellung im Backend (Speichern, Lesen, Verlauf) und Verwaltungsseite (US3).
3. Server-Prüfung beim Speichern (FR-012).
4. Hinweise und Deckel in Formular und Detailseite (US1).
5. Vorsorge-Vorschlag (US2).
6. E2E, Doku, Sicherheitsprüfung.

Risiko: Bestehende Mandate über dem Höchstbetrag lassen sich erst nach Absenken speichern;
das Formular senkt beim Öffnen selbst ab und sagt es (Edge Case der Spezifikation).

## Complexity Tracking

Keine Abweichungen.

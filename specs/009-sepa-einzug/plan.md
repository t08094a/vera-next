# Implementation Plan: SEPA-Einzugsdatei für den Jahresbeitrag

**Branch**: `009-sepa-einzug` (Arbeitszweig `claude/project-thread-ozqn22`) | **Date**: 2026-12-11 |
**Spec**: [spec.md](spec.md)

## Summary

Neues Modul `contribution` im Backend: Administratoren pflegen Gläubigerdaten, Wirtschaftsjahr,
Prämiensätze mit Zeiträumen, Verwendungszweck und die Gültigkeit der Formatversionen. Konten
mit der neuen Rolle `DIRECT_DEBIT` („Lastschrift“) sehen auf der Seite „Beitragseinzug“ die
Vorschau mit der Liste der Mandate ohne Lastschrift und laden nach erneuter Anmeldung die Datei
pain.008.001.08 oder .02 herunter. Die Mandate liest das Modul über eine neue, schmale
Schnittstelle `mandate.ContributionMandates`. Details: [research.md](research.md).

## Technical Context

**Language/Version**: Java 25, TypeScript 5.9 (unverändert)

**Primary Dependencies**: keine neue; XML mit StAX aus dem JDK

**Storage**: neue Sammlungen `contribution_settings`, `contribution_history`,
`contribution_reviews`, `contribution_runs` (R6); Rolle `veraApp` und
`docs/operations/atlas-rolle-veraapp.md` ergänzen

**Security Standard**: OWASP ASVS 5.0 Stufe 2 – [asvs-level2.md](asvs-level2.md)

**Testing**: JUnit (Rechnung, Zeichensatz, Fälligkeit, Gläubiger-ID, XML gegen XSD beider
Versionen), Integrationstests mit MongoDB (Einstellungen, Vorschau, Datei, Rollen, Hinweis),
`AuthorizationMatrixIT`, `DatabaseRoleIT`; Vitest (Seiten); Playwright (US1 bis US3).

**Project Type**: Webanwendung, Modulith

**Performance Goals**: 5.000 Mandate in unter 10 s (Vorschau und Datei)

**Scale/Scope**: 1 neues Modul (~20 Klassen), 1 Schnittstelle in `mandate`, 1 Rolle in
`identity`, 2 neue Seiten (`/beitragseinzug`, `/verwaltung/beitragseinzug`), OpenAPI 1.11.0

## Threat Model

**Schützenswert**: IBANs, Namen und Anschriften aller Mitglieder (Datei, Liste); Richtigkeit
von Beträgen und Gläubigerkonto (Geld fließt dorthin); Vertraulichkeit der Datei.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-C1 | Unbefugter erzeugt Datei oder sieht Liste | nur Rolle `DIRECT_DEBIT`, serverseitig je Endpunkt; Admin allein nicht | `AuthorizationMatrixIT`, `ContributionAccessIT` |
| T-C2 | Übernommenes Admin-Konto ändert Vereinskonto, Beiträge fließen ab | erneute Anmeldung, Verlauf, Ereignis, Hinweis an alle anderen, Sperre der Erzeugung bis Bestätigung durch eine andere Person (R7) | `CreditorNoticeIT` |
| T-C3 | Datei bleibt auf dem Server liegen oder in Sicherungen | Ausgabe als Datenstrom, keine Speicherung (FR-020); `Cache-Control: no-store` | `ContributionFileIT` |
| T-C4 | Session-Übernahme erzeugt Datei | erneute Anmeldung ≤ 5 min mit beiden Faktoren | `ContributionFileIT` |
| T-C5 | XML-Injektion über Namen | StAX maskiert; Zeichensatz-Filter nach R3 | `SepaTextTest`, XSD-Prüfung |
| T-C6 | Falsche Beträge | Ganzzahlrechnung, Grenzfälle | `ContributionAmountTest` |
| T-C7 | Doppelter Einzug | Warnung mit früheren Läufen, eigene Bestätigung (FR-018) | `ContributionRunsIT` |
| T-C8 | Daten im Log | `toString` ohne Inhalte, Ereignisse nur mit Zahlen | `ContributionEventsIT` |
| T-C9 | CSRF auf Erzeugung | bestehender CSRF-Schutz für POST | `HttpSurfaceIT` |
| T-C10 | Manipulierte Einstellungen (Markup, Bidi, überlange Werte) | Positivliste, NFC, Längen | `ContributionSettingsValidationTest` |

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Threat Model, Rolle, erneute Anmeldung, Vier-Augen bei Gläubigerdaten | ✅ | ✅ |
| II Eingabeprüfung | Positivliste am Server für alle Einstellungen und Anfragen | ✅ | ✅ |
| III Modulith | eigenes Modul, Zugriff auf Mandate nur über veröffentlichte Schnittstelle | ✅ | ✅ |
| IV Lesbarkeit | kleine Klassen je Aufgabe (Rechnung, Text, Fälligkeit, Schreiber) | ✅ | ✅ |
| V Dokumentation | README des Moduls, ADR 0014, Release Notes, Atlas-Anleitung | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponente, E2E | ✅ | ✅ |
| VIII Einfachheit | keine Bibliothek; Datei nicht gespeichert | ✅ | ✅ |

## Project Structure

```text
backend/src/main/java/de/vera/next/
├── shared/Authorities.java                 # DIRECT_DEBIT
├── identity/AccountRole.java, …            # Rolle; Vergabe wie EXPORT
├── mandate/ContributionMandates.java       # neu, veröffentlicht
├── mandate/RunningMandate.java             # neu
├── mandate/internal/ContributionMandatesService.java
└── contribution/                           # neues Modul
    ├── package-info.java, README.md
    └── internal/
        ├── ContributionSettings(…Input, …Validation, …Store, …History)
        ├── CreditorId, FiscalYear, PremiumRate(Period), FormatVersion
        ├── ContributionAmount, SepaText, CollectionDates
        ├── Pain008Writer                    # .02 und .08
        ├── ContributionService, ContributionRuns, CreditorReviews, ContributionIndexes
        └── web/ContributionController, AdminContributionController, Views
frontend/src/features/contribution/        # Seite Beitragseinzug, Liste, Druck
frontend/src/features/admin/ContributionSettingsPage.tsx
frontend/e2e/us31-beitragseinzug.spec.ts
deploy/mongodb/app-role.js, docs/operations/atlas-rolle-veraapp.md
docs/adr/0014-beitragseinzug.md, docs/release-notes.md
specs/001-mandatsverwaltung/contracts/openapi.yaml  # 1.11.0
```

## Complexity Tracking

Keine Abweichungen.

# Implementation Plan: Versionierung des Versicherungsscheins

**Branch**: `020-versionierung-versicherungsschein` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md) |
**Issue**: [#54](https://github.com/t08094a/vera-next/issues/54) mit #55, #56

**Input**: Feature specification from `/specs/020-versionierung-versicherungsschein/spec.md`

## Summary

Der verschlüsselte Mandatsinhalt bleibt der Arbeitsstand; bei offener Version ist er der Entwurf
(research R1). Abgeschlossene Versionen werden als Schnappschüsse des ganzen Inhalts mit
Zusammenfassung in der neuen Sammlung `mandate_versions` gespeichert, die die Anwendung nur
einfügen und lesen darf (R2). Die offene Version steht als `openVersion` am Mandatsdokument.

Alle Inhaltswege (Positionen, Gruppen, Räume, Gebäude, Reihenfolge, Fotos) und die Felder des
Versicherungsscheins im Mandatsformular verlangen eine offene Version (R3); Stammdaten bleiben
jederzeit änderbar. Eine Rechenstelle `VersionChanges` vergleicht netto gegen den letzten
Schnappschuss (R4); daraus entstehen Vorschau, gespeicherte Zusammenfassung und Historie (R5).
Abschluss, Verwerfen und Zurücksetzen arbeiten gegen denselben Schnappschuss (R7).

Beitragseinzug, Export und Abschreibungswerte lesen nur den wirksamen Stand: Versicherungsschein
der letzten abgeschlossenen Version, aktuelle Stammdaten (R6). Die Grenze für „gültig ab“ in der
Zukunft ist eine Einstellung (R10). Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript
5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: neue Sammlung `mandate_versions` im Modul `mandate` (Schnappschuss und
Zusammenfassung verschlüsselt mit dem Datenschlüssel des Mandats; Nummer, Status, Zeitpunkte,
„gültig ab“, Art und Gesamtsummen offen für Abfragen); Feld `openVersion` am Mandatsdokument;
Datenbankrollen: Anwendung `insert`/`find`/`remove` (kein `update`) auf `mandate_versions`,
Löschprozess `update`/`remove`; Wert `versionValidFromMonths` im Dokument `sum_limits` (organisation)

**Security Standard**: OWASP ASVS 5.0 Stufe 2; berührt V2 (Eingabeprüfung „gültig ab“, Sperre),
V8 (Autorisierung: nur zuständige Vertrauensperson), V15 (Nebenläufigkeit, Version), V16
(Änderungsprotokoll), Datenschutz (Schnappschüsse mit Stammdaten unter 004)

**Testing**: JUnit `VersionChangesTest` (Beispiel aus #54, Netto, Gruppen/Räume/Gebäude),
`VersionHistoryTest`, `MandateVersionsIT` (Öffnen, Sperre, Abschluss, Verwerfen, Zurücksetzen,
Unveränderlichkeit, Stammdaten zum Abschluss, „gültig ab“), `VersionBootstrapIT`,
`DatabaseRoleIT`, `ContributionIT`, `MandateExportIT`, `ReduceIT`, `EraseIT`,
`AuthorizationMatrixIT`, `SumLimitsIT`; Vitest für Versionsleiste, Abschluss-Dialog,
Versionsliste/Historie, Zurücksetzen, Mandatsformular (gesperrte Felder); Playwright
`us39-versionierung.spec.ts` (Konto `e2e.93`)

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `organisation`, `export`, `contribution`,
`retention` (Backend), `features/mandates`, `features/admin` (Frontend)

**Performance Goals**: Abschluss und Vorschau vergleichen zwei Inhalte mit höchstens 200
Positionen (linear); die Historie liest die Zusammenfassungen eines Mandats (wenige Versionen).

**Constraints**: Änderungsprotokoll unverändert (jede Änderung, ADR 0001) plus neue Aktionen;
abgeschlossene Versionen auch in der Datenbank unveränderlich; kein Grenzwert fest im Code; der
Entwurf wirkt nirgends nach außen (FR-018)

**Scale/Scope**: 7 neue Endpunkte, erweiterte Mandatsantwort, OpenAPI 1.22.0, Exportschema um
Versionen erweitert (Version 1 bleibt), neue Sammlung mit Rollen, 1 Startschritt für Bestand

Keine offenen NEEDS CLARIFICATION: Die Spec ist am 2026-12-21 geklärt (acht Antworten von
Jochen, dazu die Bewertung von checklists/security.md), die technischen Entscheidungen stehen in
research.md (R1–R13).

## Threat Model

**Schützenswert**: Unveränderlichkeit abgeschlossener Versionen (Grundlage für Unterschrift,
Beitrag, Finanzbehörde), Richtigkeit des wirksamen Stands, Stammdaten in den Schnappschüssen
(Bankverbindung, Kontakt).

**Vertrauensgrenzen**: Browser ↔ Server (wie bisher, nur zuständige Vertrauensperson); Anwendung
↔ Datenbank (Rollen); Löschprozess ↔ Datenbank.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-V1 | Abgeschlossene Version nachträglich geändert (per API, per Fehler in der Anwendung) | keine Änderungswege für Versionen; Rolle der Anwendung ohne `update` auf `mandate_versions` (löschen nur mit dem Mandat bei Fehlanlage/Widerspruch); Verschlüsselung gebunden an Mandat und Nummer | `MandateVersionsIT`, `DatabaseRoleIT` |
| T-V2 | Versicherungsschein ohne offene Version geändert | Sperre in `changeContent` und im Mandatsformular (`VERSION_NOT_OPEN`) | `MandateVersionsIT`, bestehende Positions-ITs |
| T-V3 | Entwurf wirkt auf Beitrag oder Export | `effective()` für alle Abnehmer; Mandate ohne V1 ausgeschlossen | `ContributionIT`, `MandateExportIT` |
| T-V4 | Rückwirkendes oder fernes „gültig ab“ | Prüfung frühestens heute, höchstens Einstellung, nicht vor Vorversion; Feldfehler | `MandateVersionsIT`, `VersionValidFromTest` |
| T-V5 | Zwei Fenster schließen oder verwerfen gleichzeitig | Versionsprüfung des Mandats (`STALE_VERSION`), eine Transaktion | `MandateVersionsIT` |
| T-V6 | Stammdaten in Schnappschüssen länger als erlaubt | Kürzung und Löschung schließen `mandate_versions` ein | `ReduceIT`, `EraseIT` |
| T-V7 | Fremde Versionen lesen | alle Endpunkte über `MandateService` mit Besitzprüfung, 404 | `MandateVersionsIT`, `AuthorizationMatrixIT` |
| T-V8 | Werte in Logs | Schnappschuss und Zusammenfassung verschlüsselt, `toString()` geschwärzt, Ereignisse ohne Werte | `MandateVersionsIT`, `MarkerValueLeakIT` |
| T-V9 | Lesen alter Versionen unbemerkt; massenhaftes Öffnen/Verwerfen | Lesezugriffsprotokoll (ADR 0007); Änderungsgrenze je Mandat (R13) | `MandateVersionsIT` (Lesezugriff, Grenze) |

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model T-V1–T-V8; Unveränderlichkeit auch per Datenbankrolle; Verschlüsselung wie Mandate | ✅ | ✅ |
| II Eingabeprüfung | „gültig ab“, Sperre, Zurücksetzen nur für vorhandene Elemente; Feldfehler, nie still korrigiert | ✅ | ✅ |
| III Modulith | alles im Modul `mandate`; `contribution`/`export` über bestehende Schnittstellen; `organisation` veröffentlicht `VersionRules` | ✅ | ✅ |
| IV Lesbarkeit | eine Rechenstelle `VersionChanges`; Begriffe der Spec (Version, Entwurf, Zusammenfassung, Historie) | ✅ | ✅ |
| V Dokumentation | ADR 0020, OpenAPI 1.22.0, contracts/, Modul-README, Hinweise in 001/004/005/009, Release-Hinweise | ✅ | ✅ |
| VI Test-First | zuerst `VersionChangesTest` mit Beispiel aus #54, dann Sperre, dann Endpunkte, dann UI | ✅ | ✅ |
| VII Testschichten | Unit, Integration (inkl. Datenbankrollen), Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | bestehende Inhaltswege bleiben; Schnappschüsse statt Ereignisstrom; Historie abgeleitet | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/020-versionierung-versicherungsschein/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
├── tasks.md                # /speckit-tasks
└── checklists/requirements.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/mandate/internal/
├── MandateVersion.java, VersionStatus.java, VersionKind.java        # neu
├── MandateVersionRepository.java                                   # neu: insert/find
├── VersionChanges.java, VersionSummary.java, VersionHistory.java   # neu (R4, R5)
├── MandateVersions.java                                            # neu: öffnen, abschließen, verwerfen, zurücksetzen
├── VersionBootstrap.java                                           # neu (R8)
├── MandateDocument.java, MandateService.java                       # openVersion, Sperre, effective()
├── ContributionMandatesService.java, MandateExportService.java, MandateDepreciation.java
├── MandateRetentionService.java                                    # Kürzung/Löschung der Versionen
└── web/VersionController.java, VersionResponse.java, MandateResponse.java
backend/src/main/java/de/vera/next/organisation/  # VersionRules, sum_limits erweitert
deploy/mongodb/app-role.js, retention-role.js     # Rechte auf mandate_versions
frontend/src/features/mandates/
├── VersionBar.tsx, CloseVersionDialog.tsx, VersionHistory.tsx, versionsApi.ts (+ Tests)  # neu
├── MandateDetailPage.tsx, PositionsSection.tsx, MandateForm.tsx, PositionForm.tsx
frontend/src/features/admin/SumLimitsPage.tsx
frontend/e2e/us39-versionierung.spec.ts           # neu (e2e.93)
specs/001-mandatsverwaltung/contracts/openapi.yaml  # 1.22.0
docs/adr/0020-versionierung-des-versicherungsscheins.md
```

**Structure Decision**: bestehende Webanwendung; Kern im Modul `mandate`, Anpassungen in
`contribution`, `export`, `retention`, `organisation` und in den Frontend-Features.

## Umsetzungsreihenfolge und Risiken

1. `VersionChanges` mit dem Beispiel aus #54 (Netto, Gruppen, Räume, Gebäude), Tests zuerst.
2. Datenmodell, Sammlung, Rollen, `openVersion`, Anlage mit V1, Abschluss, Sperre, Stammdaten
   (US1, US2), `effective()` für Beitrag, Export, Abschreibung; Bestand (R8).
3. Verwerfen (FR-017), Historie und Versionsliste (US3), Vorschau und Zusammenfassung (US5).
4. Zurücksetzen (US4).
5. Aufbewahrung, Löschung, Export der Versionen; Einstellung „gültig ab“.
6. Frontend, E2E, OpenAPI 1.22.0, ADR 0020, Doku.

Risiken:

- **Breite Testanpassung**: Beitrag- und Export-Tests (Backend und E2E) legen Mandate an und
  erwarten sie in Beitragsliste bzw. Export. Ohne abgeschlossene V1 fehlen sie künftig. Helfer
  `closeVersion` in `MandateIntegrationSupport` und den E2E-Helfern zuerst, dann anpassen.
- **Mandatsformular**: Es mischt Stammdaten und Felder des Versicherungsscheins; die Teilung
  (R3) braucht sorgfältige Tests, damit Stammdaten nie an einer geschlossenen Version scheitern.
- **Seeder**: Die Seeder für Aufbewahrung und Export müssen V1 abschließen.

## Complexity Tracking

Keine Abweichungen.

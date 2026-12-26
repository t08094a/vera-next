# Implementation Plan: Beitragsregel mit Stichtag für Reduzierungen

**Branch**: `027-beitragsregel-stichtag` | **Date**: 2026-12-25 | **Spec**: [spec.md](spec.md) |
**Issue**: [#93](https://github.com/t08094a/vera-next/issues/93)

**Input**: Feature specification from `/specs/027-beitragsregel-stichtag/spec.md`

## Summary

Der Beitrag richtet sich nach dem höheren Wert aus der Gesamtsumme am Bezugstag und der am Stichtag
(Voreinstellung Ende Februar). Den Bezugstag wählt der Geschäftsführer: heute oder ein Tag zurück bis
zum Beginn des vorigen Wirtschaftsjahres; daraus ergibt sich das Jahr (research R1). Archivierte
Mandate, die am Bezugstag noch liefen, zählen mit (R2). Beide Stände kommen aus den Versionen von 020
(R3). Den Stichtag pflegen Administratoren mit Zeiträumen (R4). Die Vorschau listet abweichende Mandate
(R6), und der Abschlussdialog weist auf späte Reduzierungen hin (R5).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9

**Primary Dependencies**: keine neuen

**Storage**: keine neue Sammlung; zusätzliche Felder in `contribution_settings` und `contribution_runs`
([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind:

- V2: Bezugstag und Stichtage mit Positivliste, Grenzen und Feldfehlern.
- V8: Listen nur für die Rolle „Lastschrift“, Untergrenzen nur für die zuständige Vertrauensperson.
- V14: keine Versicherungssummen in der Datei, keine Mandatsdaten in Adressen und Browser-Speicher.
- V16: Bezugstag, Stichtag und Zahlen im Ereignis, keine Personendaten.

**Testing**:

- **JUnit:**
  - `ReductionCutoffTest`: jede Zeile der Tabelle `dateIn`, Auswahl nach erstem Tag des Jahres.
  - `ContributionBasisTest`: Beispiele A bis D, 0,00 €, ohne Stand am Stichtag.
  - `ApplyingVersionTest`: Stichtag selbst, Tag danach, gleiches „gültig ab“, keine Version.
  - `ContributionSettingsValidationTest` (erweitert): jeder Code aus [contracts/api.md](contracts/api.md).
- **Integration:**
  - `ContributionMandatesIT`: Auswahl der Mandate und beide Stände je Mandat, geschützte Quelle der Summe.
  - `ContributionReferenceDateIT` mit `TestClock`: rückwirkend im Januar, gekündigt und archiviert,
    Ausschluss nach dem Bezugstag, widerrufene Einzugsermächtigung (Barzahler),
    Beginn danach, eingeschränkt und reduziert, offene Version, Grenzen des Bezugstags, Schaltjahr, Wirtschaftsjahr ab 01.07., gleiche Mandate und Beträge wie am 31.12.
    (SC-007).
  - `ContributionIT` (erweitert): Listen, Datei ohne Versicherungssumme, Einstellungen mit Verlauf,
    alte Dokumente ohne neue Felder, `NO_REDUCTION_CUTOFF`, Änderung zwischen Vorschau und Datei (FR-021),
    nicht lesbares Mandat (FR-022), Bestätigung bei schon erzeugter Datei (FR-023).
  - `ContributionFloorsIT`: Werte, fremdes Mandat 404, keine offene Version, Lesezugriff protokolliert.
  - Erweitert: `AuthorizationMatrixIT`, `HttpSurfaceIT`, `MarkerValueLeakIT`, `SecurityEventLogIT`,
    Modul- und Architekturtests.
- **Leistung:** `ContributionPreviewPerformanceTest` im Source-Set `performanceTest` (SC-005).
- **Vitest:** Wahl des Tages mit Wirtschaftsjahr, beide Listen und Druck, frühere Dateien ohne Bezugstag,
  Einstellungen mit Fehlern, Hinweis im Dialog bei Datumswechsel und Ladefehler.
- **Playwright:** `us31-beitragseinzug.spec.ts` erweitert: Stichtag sichtbar, Hinweis beim Abschluss,
  Liste, Datei, Bezugstag im vorigen Jahr (R9).

**Target Platform**: wie 001

**Project Type**: Webanwendung. Betroffen sind `contribution`, `mandate`, `audit` (Schlüssel des
Ereignisses), im Frontend `features/contribution`, `features/admin`, `features/mandates`.

**Performance Goals**: SC-005: Vorschau für 1.000 laufende Mandate mit je 5 Versionen unter 10 s.

**Constraints**:

- Rechnen nur mit ganzen Zahlen bzw. `BigDecimal`, keine Gleitkommazahlen (009 FR-015).
- Keine Speicherung von Listen, Summen oder Dateien (FR-016, 009 FR-020).
- Frühere Einstellungen und Einträge ohne neue Felder bleiben lesbar.

**Scale/Scope**: 1 neuer Endpunkt, OpenAPI 1.30.0, 1 neue Schnittstelle zwischen Modulen, 0 Sammlungen, 0
Abhängigkeiten, 0 Umgebungsvariablen, 3 geänderte Seiten bzw. Dialoge, ADR 0027.

Keine offenen NEEDS CLARIFICATION.

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-B1 | Falscher Beitrag durch falschen Stand (Grenztag, Schaltjahr, künftige Version) | reine Funktionen mit Tabellentests; Summe aus dem geschützten Schnappschuss | `ReductionCutoffTest`, `ContributionBasisTest`, `ContributionReferenceDateIT` |
| T-B2 | Früher Bezugstag oder geänderter Stichtag senkt oder erhöht Beiträge unbemerkt | Bezugstag und Stichtag in Vorschau, Eintrag und Ereignis; Stichtag nur durch Administrator mit erneuter Anmeldung und Verlauf | `ContributionIT` |
| T-B3 | Doppelter Einzug für ein Jahr über verschiedene Bezugstage | Warnung und Bestätigung hängen am Wirtschaftsjahr, nicht am Bezugstag | `ContributionReferenceDateIT` |
| T-B4 | Archivierte, eingeschränkte oder gelöschte Mandate werden zweckfremd gelesen | Datenbankfilter: nur Verträge, die am Bezugstag liefen, höchstens bis zum vorigen Jahr; nie eingeschränkte oder reduzierte; Zahl im Ereignis | `ContributionReferenceDateIT` |
| T-B5 | Unberechtigte sehen Namen und Summen der neuen Liste | Rolle „Lastschrift“ in Filterkette und Dienst | `AuthorizationMatrixIT` |
| T-B6 | Untergrenze verrät Summen fremder Mandate | bestehende Besitzprüfung, fremd = 404 | `ContributionFloorsIT` |
| T-B7 | Versicherungssummen gelangen über die Datei an die Bank | Aufbau der Datei unverändert; Test sucht beide Summen in der Datei | `ContributionIT`, `us31` |
| T-B8 | Personendaten in Protokollen und Fehlern | `toString` nur mit Mandatsnummer; Ereignis nur mit Datum und Zahlen | `MarkerValueLeakIT`, `SecurityEventLogIT` |

**Restrisiko**: Wer die Rolle „Lastschrift“ hat, kann mit einem früheren Bezugstag einen anderen Betrag
erzeugen. Die Wahl des Tages ist gewünscht (Jochen, 2026-12-25); der Betrag bleibt durch Vorschau,
Eintrag und Ereignis nachvollziehbar. Jochen hat das Restrisiko am 2026-12-25 angenommen; mit der
Umsetzung kommt es als R-24 in `docs/risk-acceptance.md`.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-B1 bis T-B8; geschützter Schnappschuss als Quelle | ✅ | ✅ |
| II Eingabeprüfung | Bezugstag und Stichtage serverseitig am Rand des Moduls, Fehler je Feld | ✅ | ✅ |
| III Modulith | Abhängigkeit bleibt `contribution` → `mandate`; Stichtage über eine Schnittstelle in `mandate` | ✅ | ✅ |
| IV Lesbarkeit | kleine Bausteine für Stichtag, geltende Version und beitragsrelevante Summe | ✅ | ✅ |
| V Dokumentation | ADR 0027, OpenAPI 1.30.0, README `contribution` und `mandate`, Specs 009 und 020, Aufbewahrung, Release-Hinweise (FR-017) | ✅ | ✅ |
| VI Test-First | Regeln zuerst als Unit-Tests, dann Dienst, dann Oberfläche | ✅ | ✅ |
| VII Testschichten | Unit, Modul, Integration, Komponenten, E2E, Leistung | ✅ | ✅ |
| VIII Einfachheit | keine neue Sammlung, kein gespeicherter Zwischenstand, Muster der Prämiensätze | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/027-beitragsregel-stichtag/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md, tasks.md

backend/src/main/java/de/vera/next/contribution/internal/
├── ReductionCutoff.java              # neu: Stichtag, dateIn(Wirtschaftsjahr)
├── ContributionBasis.java            # neu: beitragsrelevante Summe
├── CutoffDirectory.java              # neu: implementiert mandate.ContributionCutoffs
├── ContributionSettings.java, ContributionSettingsInput.java
├── ContributionSettingsValidation.java, ContributionSettingsService.java, ContributionStore.java
├── ContributionService.java, CollectionResult.java, ContributionRuns.java, ContributionHistory.java
└── web/{ContributionRequests,ContributionViews,ContributionController,AdminContributionController}.java
backend/src/main/java/de/vera/next/mandate/
├── ContributionCutoffs.java          # neu: Schnittstelle
├── ContributionMandates.java, RunningMandate.java
└── internal/
    ├── ApplyingVersion.java          # neu: geltende Version an einem Tag
    ├── ContributionFloors.java       # neu: Untergrenzen für den Dialog
    ├── ContributionMandatesService.java, MandateVersions.java
    └── web/VersionController.java
backend/src/main/java/de/vera/next/audit/SecurityEvent.java            # vier Schlüssel
backend/src/performanceTest/java/de/vera/next/contribution/            # neu
frontend/src/features/contribution/{ContributionPage.tsx,contributionApi.ts}
frontend/src/features/contribution/{ReferenceDateChoice,RaisedList}.tsx   # neu
frontend/src/features/admin/ContributionSettingsPage.tsx
frontend/src/features/admin/ReductionCutoffFields.tsx                  # neu
frontend/src/features/mandates/{CloseVersionDialog.tsx,versionsApi.ts}
frontend/e2e/us31-beitragseinzug.spec.ts
docs/adr/0027-beitragsregel-mit-stichtag.md
docs/{data-retention,release-notes}.md
```

**Structure Decision**: Die Beitragsregel und der Stichtag liegen in `contribution`, die Auswahl der
Mandate und die Stände in `mandate`, wo Schlüssel und Versionen liegen. Die Seiten sind schon lang; neue
Teile werden eigene Komponenten.

## Umsetzungsreihenfolge und Risiken

1. **Regeln:** `ReductionCutoff`, `ContributionBasis`, `ApplyingVersion` mit Unit-Tests.
2. **Einstellungen:** Speichern, Prüfen, Verlauf, Voreinstellung (US4 im Backend, Grundlage für US1).
3. **Einzug:** Auswahl der Mandate, Bezugstag, Berechnung, Listen, Eintrag, OpenAPI (US1 bis US3).
4. **Oberfläche:** Seite „Beitragseinzug“, danach Einstellungen (US2 bis US4).
5. **Hinweis:** Schnittstelle, Endpunkt, Dialog (US5).
6. **Abschluss:** Leistungstest, E2E, ADR, 009, 020, übrige Doku.

Risiken:

- **Beiträge ändern sich mit dem Einspielen:** Mandate mit später Reduzierung zahlen mehr als bisher.
  Gegenmaßnahme: Liste in der Vorschau, Release-Hinweise (FR-017).
- **„Heute“ im Januar trifft das neue Jahr:** Gegenmaßnahme: Wirtschaftsjahr hervorgehoben vor und in der
  Vorschau, letzter Tag des Vorjahres als Vorschlag.
- **Alte Dokumente ohne neue Felder:** Gegenmaßnahme: Integrationstest liest Einstellungen und Einträge
  in der bisherigen Form.

## Complexity Tracking

Keine Abweichungen von der Constitution.

# Implementation Plan: Summen nur aus Positionen

**Branch**: `017-summen-aus-positionen` | **Date**: 2026-12-19 | **Spec**: [spec.md](spec.md) |
**Issue**: [#98](https://github.com/t08094a/vera-next/issues/98)

**Input**: Feature specification from `/specs/017-summen-aus-positionen/spec.md`

## Summary

Die Versicherungssummen 1, 2a, 2b, 2c, 3 und 4 sind immer Betrag × Anzahl ihrer Positionen,
ohne Positionen 0,00 €. Von Hand erfasst werden nur noch die Einzelwerte 5 bis 7.

`PositionSums.apply` setzt dafür alle sechs Positionssummen, Summen ohne Positionen auf `0.00`.
Weil jede Änderung an Positionen, Gruppen, Räumen und Gebäuden schon über
`MandateContent.withPositions`/`withBuildings` läuft, gilt die Regel auf allen Wegen.
Gespeicherte Mandate rechnet `ContentProtection.decrypt` beim Lesen neu; die Gesamtsummen folgen
nach 001 FR-019. Bewusst nicht im Konstruktor, damit eine abweichende Eingabe abgelehnt und nicht
still korrigiert wird.

Die API behält ihr Schema: Die sechs Felder bleiben Pflicht, müssen aber gleich der Summe der
Positionen sein, beim Anlegen also `0.00`. Sonst antwortet der Server mit
`COMPUTED_FROM_POSITIONS`, jetzt auch beim Anlegen. Das Formular zeigt 1 bis 4 nur an, beim
Anlegen mit 0,00 €.

Test-Helfer in Backend und E2E legen Summen künftig über Positionen an. Details:
[research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript
5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: `MandateContent` (verschlüsselt) unverändert im Format; Summen 1 bis 4 beim Lesen
und bei jeder Änderung aus den Positionen berechnet (research R2), keine Migration

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung: Ablehnen statt
Korrigieren), V8 (Autorisierung unverändert über `changeContent`/`update`), V15
(Nebenläufigkeit: Version)

**Testing**: JUnit `PositionSumsTest` (umgeschrieben),
`StoredContentTest` (neu: gespeicherter Inhalt mit Summen ohne Positionen, `StoredContent.withSumsFromPositions` für `ContentProtection.decrypt`),
`CreateMandateIT`, `UpdateMandateIT` (umgeschrieben), `MandatePositionsIT`,
`MandatePositionGroupsIT`, `MandateBuildingsIT` (Löschen der letzten Position → 0,00),
`MandateClearanceLimitIT`, `ContributionIT`, `MandateExportIT`, `ReduceIT`, `MandateModuleTest`.
Test-Helfer `MandateTestData`, `RetentionTestMandates` legen Summen über Positionen an. Vitest
`MandateForm.test.tsx`, `mandateFormValues.test.ts`, `vatConversion.test.ts`,
`MandateDetailPage.test.tsx`. Playwright `us36-summen-aus-positionen.spec.ts` (neu, Konto
`e2e.90`), Helfer `e2e/support/session.ts`, `mandates.ts`; angepasst `us2-anlegen`,
`us4-bearbeiten`, `us29-optierend-anlegen`, `us30-optierend-umstellen`, `us32-pruefgrenzen`,
`us33-erntewert` (Summen nicht mehr eintippen bzw. 1 bis 4 nur noch als Anzeige).

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Modul `mandate` (Backend), `features/mandates` (Frontend)

**Performance Goals**: unverändert. Die Neuberechnung beim Lesen ist eine Summe über höchstens
200 Positionen.

**Constraints**: Einzelwerte 5 bis 7 und Regeln aus 012/013 unverändert; keine Scheineinträge
im Änderungsprotokoll; Beitrag (009) nur über die geänderte Gesamtsumme; kein Grenzwert neu
eingebaut (Höchstanteil der Aufräumungskosten bleibt Einstellung aus 013)

**Scale/Scope**: 0 neue Endpunkte, 0 neue Felder, OpenAPI 1.20.0 (Beschreibungen, ein neuer
Fehlerfall beim Anlegen), 1 Formular und 1 Detailseite geändert, Test-Helfer umgestellt

Keine offenen NEEDS CLARIFICATION: Die Fragen der Spec sind seit 2026-12-18 geklärt, die
technischen Entscheidungen stehen in research.md (R1–R10).

## Threat Model

**Schützenswert**: Richtigkeit der Versicherungssummen und der Gesamtsumme. Sie sind Grundlage
von Beitrag (009) und Entschädigung, und sie gehen in den Export an die Finanzbehörde (005).
Ebenso die Unveränderlichkeit archivierter Mandate (004).

**Vertrauensgrenzen**: Browser ↔ Server (wie bisher). Gespeicherter Inhalt vor 017 ist
vertrauenswürdig, kann aber Summen ohne Positionen enthalten.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-S1 | Summe 1 bis 4 per API von Hand gesetzt (überhöhte oder zu niedrige Versicherung) | Server prüft jede Positionssumme gegen die Positionen, auch beim Anlegen; Ablehnung mit `COMPUTED_FROM_POSITIONS`, nie still korrigiert | `CreateMandateIT`, `UpdateMandateIT` |
| T-S2 | Veraltetes Formular überschreibt Summen, nachdem in einem anderen Tab Positionen geändert wurden | Versionsprüfung (`STALE_VERSION`) vor der Summenprüfung; die Summe ist ohnehin nicht aus dem Formular übernehmbar | `UpdateMandateIT` |
| T-S3 | Summe bleibt nach Löschen über Raum, Gruppe oder Gebäude stehen | eine Berechnungsstelle (`PositionSums.apply`) in `withPositions`/`withBuildings` | `MandatePositionGroupsIT`, `MandateBuildingsIT`, `PositionSumsTest` |
| T-S4 | Ungewollter Verlust von Summen in Bestands- und archivierten Mandaten durch die Neuberechnung beim Lesen | Annahme der Spec (keine Produktivmandate mit Summen ohne Positionen), Bestätigung vor dem Einspielen (Release-Hinweis); Positionen von reduzierten Mandaten behalten Betrag und Anzahl | `ReduceIT`, Release-Hinweis |
| T-S5 | Beitrag oder Export mit anderer Gesamtsumme als die Anzeige | alle lesen über `ContentProtection.decrypt` mit derselben Neuberechnung | `ContributionIT`, `MandateExportIT` |
| T-S6 | Summenwerte in Logs oder Fehlermeldungen | Feldfehler nennt nur Feld und Code, keine Beträge; `toString()` bleibt geschwärzt | `UpdateMandateIT` |

Restrisiko: T-S4 beruht auf der bestätigten Annahme; dokumentiert in ADR 0018.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; Berechtigung und Version unverändert; keine Beträge in Fehlern oder Logs | ✅ | ✅ |
| II Eingabeprüfung | abweichende Summen 1 bis 4 werden am Server abgelehnt, nicht korrigiert (deshalb Neuberechnung nicht im Konstruktor, R2); Negativtests beim Anlegen und Bearbeiten | ✅ | ✅ |
| III Modulith | nur Modul `mandate`; `contribution` und `export` über bestehende Schnittstellen, keine neue Abhängigkeit | ✅ | ✅ |
| IV Lesbarkeit | `InsuredSums.POSITION_SUMS` als Gegenstück zu `SINGLE_VALUES`; eine Berechnungsstelle; `PositionSums.computed` entfällt | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc angepasst, `contracts/`, OpenAPI 1.20.0, Modul-README `mandate`, ADR 0018, Hinweise in 001/010, `release-notes.md` | ✅ | ✅ |
| VI Test-First | zuerst fehlschlagende Tests: `PositionSumsTest` (0,00 ohne Positionen), `CreateMandateIT` (Ablehnung), Lesetest mit gespeichertem Inhalt | ✅ | ✅ |
| VII Testschichten | Unit (`PositionSums`), Integration (Anlegen, Ändern, Löschwege, Beitrag, Export, Aufbewahrung), Komponenten (Formular), E2E je Story (us36) | ✅ | ✅ |
| VIII Einfachheit | kein neues Schema, keine Migration, kein Prüflauf beim Start; bestehende Berechnung erweitert statt neuer Mechanik | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/017-summen-aus-positionen/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/api.md        # Delta zu openapi.yaml 1.20.0
├── contracts/ui.md         # Formular, Mandatsseite, Umrechnung
├── tasks.md                # /speckit-tasks
└── checklists/requirements.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/mandate/internal/
├── MandateContent.java                  # InsuredSums.POSITION_SUMS; Javadoc insuredSums (017 FR-001)
├── PositionSums.java                    # apply: alle Positionssummen, ohne Positionen 0.00; computed entfällt
├── StoredContent.java                   # withSumsFromPositions: Summen und Gesamtsummen neu berechnet (R2)
├── ContentProtection.java               # decrypt gibt withSumsFromPositions() zurück
├── MandateService.java                  # requireSumsOfPositions für alle sechs Felder, auch in create (R4)
└── README.md (Modul mandate)            # Regel der Summen
backend/src/test/java/de/vera/next/
├── mandate/PositionSumsTest.java, CreateMandateIT.java, UpdateMandateIT.java, …
├── mandate/MandateTestData.java         # Summen über Positionen (R8)
└── mandate/internal/RetentionTestMandates.java
frontend/src/features/mandates/
├── mandateFormValues.ts (+ .test.ts)    # POSITION_SUM_FIELDS, SINGLE_VALUE_FIELDS
├── MandateForm.tsx (+ .test.tsx)        # 1 bis 4 als Anzeige, Hinweise, Fehlertext
├── MandateEditPage.tsx, MandateCreatePage.tsx  # ohne computedSums
├── MandateDetailPage.tsx (+ .test.tsx)  # „(aus Positionen)“ immer bei 1 bis 4
├── positionsApi.ts                      # computedSums entfällt
└── vatConversion.ts (+ .test.ts)        # nur Doku-Kommentar und Tests
frontend/e2e/
├── us36-summen-aus-positionen.spec.ts   # neu (Konto e2e.90)
├── support/session.ts, support/mandates.ts  # Summen über Positionen (R8)
└── us2-anlegen.spec.ts, us4-bearbeiten.spec.ts, …  # Summen nicht mehr eintippen
.github/workflows/ci.yml                 # E2E-Konten bis 90
specs/001-mandatsverwaltung/contracts/openapi.yaml   # 1.20.0
specs/001-mandatsverwaltung/spec.md, specs/010-versicherungspositionen/spec.md  # „geändert durch 017“
docs/adr/0018-summen-nur-aus-positionen.md           # neu
docs/release-notes.md
```

**Structure Decision**: bestehende Webanwendung; Änderung nur im Modul `mandate` und im
Frontend-Feature `mandates`, ohne neue Klassen außer Tests.

## Umsetzungsreihenfolge und Risiken

1. `PositionSums.apply` mit 0,00 für Summen ohne Positionen, `POSITION_SUMS`; Tests zuerst
   (US1, FR-001, FR-003).
2. `requireSumsOfPositions` für alle sechs Felder, auch beim Anlegen (FR-002); Test-Helfer im
   Backend auf Positionen umstellen (R8). Dabei fallen die Tests auf, die freies Erfassen
   voraussetzen.
3. Neuberechnung beim Lesen in `ContentProtection.decrypt` mit Gesamtsummen nach FR-019 (FR-006),
   Test mit gespeichertem Inhalt.
4. Frontend: Formular mit Anzeige für 1 bis 4, Detailseite, Fehlertext, `computedSums` entfernen
   (US2, FR-005, FR-007).
5. E2E-Helfer umstellen, us36 neu, CI-Konten bis 90.
6. OpenAPI 1.20.0, ADR 0018, Hinweise in 001/010, Modul-README, Release-Hinweise, Sicherheits-
   prüfung.

Risiken:

- **Breite Testanpassung**: Rund 25 Backend-Tests und 11 E2E-Dateien legen Mandate mit Summen
  ≠ 0 an. Die Umstellung der Helfer (R8) muss zuerst stehen, sonst gehen Fehler im eigentlichen
  Verhalten im Rauschen unter.
- **Neuberechnung beim Lesen** greift bei jedem Mandat. Ein Fehler beträfe alle. Deshalb ein
  Test, dass ein bereits berechneter Inhalt unverändert bleibt (gleiche Summen, gleiche
  Gesamtsummen, kein Eintrag im Änderungsprotokoll).
- **Annahme T-S4**: Entstehen vor dem Einspielen doch Produktivmandate mit Summen ohne
  Positionen, fielen deren Summen auf 0,00. Der Release-Hinweis verlangt die Bestätigung vorher.

## Complexity Tracking

Keine Abweichungen.

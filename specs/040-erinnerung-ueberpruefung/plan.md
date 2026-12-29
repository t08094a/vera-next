# Implementation Plan: Erinnerung an die Überprüfung der Versicherungssummen

**Branch**: `b-/project-thread-dxnrew` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md) |
**Issue**: [#82](https://github.com/t08094a/vera-next/issues/82)

**Input**: Feature specification from `/specs/040-erinnerung-ueberpruefung/spec.md`

## Summary

VERA berechnet bei jedem Abruf, welche eigenen Mandate zur Überprüfung fällig sind: aus dem Tag des letzten Abschlusses, dem
Tag des letzten Zurückstellens und den übernommenen Getreidepreisen. Die Fälligkeit steht nirgends in der Datenbank. Gespeichert
wird nur der Tag des Zurückstellens am Mandat, zusammen mit einem Eintrag `SUMS_REVIEWED` samt Vermerk. Frist und Schwellwert
pflegt der Administrator als Einträge mit Gültigkeitsdatum. `reference` veröffentlicht dafür erstmals eine Schnittstelle
([ADR 0035](../../docs/adr/0035-referenzpreise-veroeffentlichen.md)). Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9 (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: MongoDB, vorhandene Sammlungen; ein neues Feld an `mandates`, ein neues Dokument in `organisation`; keine
Migration, keine neuen Rechte ([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung, Geschäftsregeln), V8 (Autorisierung), V14 (Vermerk
und Namen nicht in Adresse, Logs und Browser-Speicher), V15 (Nebenläufigkeit: Version), V16 (Protokoll)

**Testing**: JUnit (Unit, Modul, Integration mit Testcontainers), Vitest, Playwright

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `organisation`, `reference`, `audit`, `export`, `web`, Frontend
`features/mandates` und `features/admin`

**Performance Goals**: Liste bei 1.000 eigenen Mandaten in höchstens 2 Sekunden (SC-005); die Zahl auf „Meine Mandate“
entschlüsselt nur, wenn sich Preise deutlich verändert haben

**Constraints**: Versionen, Kündigung, Dokumente und Beitragseinzug bleiben unverändert (parallele Arbeiten #72 und #83)

**Scale/Scope**: 6 neue Endpunkte, 2 neue Seiten, 1 Hinweis und 1 Dialog, OpenAPI 1.41.0

Keine offenen NEEDS CLARIFICATION. Jochen hat am 2026-12-28 entschieden: 5 Jahre und 20 % als Startwerte, 1 Jahr Ruhe nach dem
Zurückstellen (research R2, R7).

## Threat Model

**Schützenswert**: Inhalt der Mandate, Vermerk als Freitext, Nachweis der Überprüfung, Unveränderbarkeit gekündigter und
archivierter Mandate, Einstellung der Administratoren.

**Vertrauensgrenzen**: Browser ↔ Server; Vertrauensperson ↔ fremde Mandate; Administrator ↔ Vertrauensperson; LfL
(fremde Quelle) ↔ Berechnung.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-U1 | Liste oder Hinweis zeigt fremde Mandate, Erraten von Kennungen | jede Abfrage nach verantwortlicher Person gefiltert, sonst 404 mit Sicherheitsereignis | `ForeignMandateAccessIT`, `AuthorizationMatrixIT`, `SumReviewIT` |
| T-U2 | Zurückstellen ohne Fälligkeit, mit offener Version, gekündigt oder archiviert | Server berechnet die Fälligkeit im selben Aufruf neu; 409 | `SumReviewIT` |
| T-U3 | Tag ohne Eintrag oder Eintrag ohne Tag (Teilfehler, zwei Fenster) | eine Transaktion, Version in der Bedingung | `SumReviewIT` |
| T-U4 | Eine spätere Änderung am Mandat verliert den Tag, und der Hinweis kommt zurück | Feld in jedem Konstruktor Pflicht, damit der Compiler jede Stelle erzwingt | `SumReviewIT`, `MandateDocumentTest` |
| T-U5 | Vermerk als Einfallstor (Skript, Steuerzeichen, Übergröße) | Positivliste, 500 Zeichen, Ausgabe nur als Text | `SumReviewIT` |
| T-U6 | Vermerk, Namen oder Beträge in Logs, Adressen, Ereignissen, Browser-Speicher | nur im Body; Adresse nennt höchstens die Kennung und die Seitenzahl; kein Zwischenspeichern | `MarkerValueLeakIT`, `SumReviewHint.test.tsx` |
| T-U7 | Vermerk überlebt die Löschfrist oder gelangt an die Finanzbehörde | Klasse „nicht aufbewahrungspflichtig“; Felder nur im Vollexport | `RetentionFieldsTest`, `ReduceIT`, `MandateExportIT`, `ExportFormatContractTest` |
| T-U8 | Massenabruf aller Mandate über die Liste, Überlast durch Entschlüsseln | Liste und Zahl zählen zu 300 je 10 Minuten; Seiten zu 50; Lesezugriff mit Kennungen protokolliert | `SumReviewIT` |
| T-U9 | Verfälschte Preise aus fremder Quelle lösen falsche Hinweise aus | Prüfung bei der Übernahme (014); VERA ändert keinen Betrag; Quelle und „nur Orientierung“ am Hinweis | `HarvestDeviationTest`, `SumReviewHint.test.tsx` |
| T-U10 | Fehler beim Lesen sieht aus wie „nichts fällig“ | Fehlermeldung statt leerer Liste; Zahl der nicht lesbaren Mandate; Hinweis ohne Antwort meldet das | `SumReviewIT`, `SumReviewListPage.test.tsx` |
| T-U11 | Einstellung ohne Berechtigung oder mit unsinnigen Werten geändert | nur Administratoren mit erneuter Anmeldung; beide Fristen 1 bis 10 Jahre, 5 bis 100 %; Verlauf | `SumReviewRulesIT`, `SumReviewRulesValidationTest`, `AuthorizationMatrixIT` |

Restrisiko: Eine Vertrauensperson kann „besprochen“ bestätigen, ohne gesprochen zu haben. VERA kann das nicht prüfen; der Eintrag
nennt Benutzer, Zeitpunkt und Vermerk (spec.md, Out of Scope). Kein neuer Eintrag in `docs/risk-acceptance.md`: Ohne die
Funktion gäbe es weder Erinnerung noch Nachweis, der Schutz sinkt also nicht.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; nur eigene Mandate; Restrisiko benannt | ✅ | ✅ |
| II Eingabeprüfung | Vermerk, Bestätigung, Version, Seite und Einstellung am Server geprüft, abgewiesen statt korrigiert | ✅ | ✅ |
| III Modulith | `mandate` nutzt nur veröffentlichte Schnittstellen (`SumReviewRules`, `GrainPrices`); neue Abhängigkeit `mandate` → `reference` in ADR 0035 | ✅ | ✅ |
| IV Lesbarkeit | Rechnung in kleinen Klassen ohne Datenbank; eine Klasse mit Zugriff auf Daten und Schlüssel | ✅ | ✅ |
| V Dokumentation | Doku-Kommentare, OpenAPI 1.41.0, README der Module, ADR 0035, Exportformat, Aufbewahrung, Sicherheitsinventar, Release-Notiz | ✅ | ✅ |
| VI Test-First | je Schritt zuerst der fehlschlagende Test | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine gespeicherte Fälligkeit, kein Zeitplan, keine neue Sammlung | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/040-erinnerung-ueberpruefung/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/
├── audit/ChangeAction.java                       # SUMS_REVIEWED
├── export/internal/ExportFormat.java             # Vorgang, Felder nur im Vollexport
├── organisation/
│   ├── SumReviewRules.java, SumReviewRule.java   # neu: veröffentlicht
│   └── internal/SumReviewRules{Period,Input,Validation,Service}.java   # neu, wie HandoverRules*
├── reference/
│   ├── GrainPrices.java, GrainPriceIssue.java, Grain.java              # neu: veröffentlicht
│   └── internal/GrainPriceHistory.java           # neu
├── mandate/internal/
│   ├── ReviewCandidates.java, ReviewCandidate.java   # neu: einziger Zugriff auf Daten und Schlüssel
│   ├── MandateDocument.java, MandateService.java, MandateVersionStore.java, …   # Tag, Speicherschritt
│   └── review/                                   # neu: DueCheck, HarvestDeviation, SumReviews, web/SumReviewController
└── web/internal/FrontendRoutes.java
frontend/src/features/mandates/                   # SumReviewListPage, SumReviewNotice, SumReviewHint, SumReviewDialog, sumReviewApi
frontend/src/features/admin/SumReviewRulesPage.tsx
frontend/e2e/us60-erinnerung-ueberpruefung.spec.ts
specs/001-mandatsverwaltung/contracts/openapi.yaml, frontend/src/shared/api/schema.d.ts (erzeugt)
docs/adr/0035-referenzpreise-veroeffentlichen.md
```

**Structure Decision**: bestehende Webanwendung, keine neuen Module.

## Umsetzungsreihenfolge und Risiken

1. Grundlagen: OpenAPI, Einstellung (Lesen), Preise, Tag am Mandat, Vorgangsart, Export.
2. Fälligkeit mit Liste, Zahl und Hinweis, zuerst nur „Frist“ (US1).
3. Zurückstellen (US2), Grund „Erntewert“ (US3), Seite des Administrators (US4).
4. E2E, Doku, Sicherheitsprüfung, Abgleich.

Risiken: Nach dem Einspielen können viele Mandate zugleich fällig sein; die Release-Notiz nennt das. #72 und #83 ändern
dieselben gemeinsamen Dateien (OpenAPI, erzeugte Typen, Release-Notiz); wer später gemergt wird, gleicht an.

## Complexity Tracking

Keine Abweichungen.

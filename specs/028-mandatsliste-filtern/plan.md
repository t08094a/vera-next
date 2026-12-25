# Implementation Plan: Mandatsliste filtern und sortieren

**Branch**: `028-mandatsliste-filtern` | **Date**: 2026-12-25 | **Spec**: [spec.md](spec.md) |
**Issue**: [#77](https://github.com/t08094a/vera-next/issues/77)

**Input**: Feature specification from `/specs/028-mandatsliste-filtern/spec.md`

## Summary

Vertrauenspersonen filtern ihre Mandatsliste beim Tippen nach Mandatsnummer, Name, Firma, PLZ und Ort,
wählen den Status und sortieren nach jeder Spalte. Der Server liest je Abruf die eigenen Mandate des
Status, entschlüsselt sie, filtert und sortiert im Speicher und gibt eine Seite aus; ein Suchindex ist
nicht nötig (research R1, R4). `POST /api/mandates/list` ersetzt `GET /api/mandates`, damit der Begriff
nicht in der Adresse steht (R5). Die Auswahl bleibt im Speicher des Browserfensters bis zum Abmelden (R7).
Der Versicherungsnehmer hat künftig getrennte Felder für Firma, Vorname und Nachname (R8), auch in der
Übernahme aus dem Altsystem (R9) und im Export.

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9

**Primary Dependencies**: keine neuen; Sortierung mit `java.text.Collator`

**Storage**: keine neue Sammlung, kein neuer Index; `Policyholder` im verschlüsselten Inhalt geändert
([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind:

- V2: Positivliste, Länge und Zeichen der Eingabe; feste Grenze gegen Massenabfragen.
- V8: nur eigene Mandate, Rolle Vertrauensperson.
- V14: kein Begriff und keine Mandatsdaten in Adresse, Protokoll und Browser-Speicher; `no-store`.
- V16: Ereignis je Abruf ohne Begriff; ohne Protokolleintrag keine Ausgabe.

**Testing**:

- **JUnit:**
  - `PolicyholderTest`: Anzeige für jede Zeile der Tabelle, kein Versicherungsnehmer ohne Firma und
    Nachname.
  - `MandateInputValidatorTest` (erweitert): Pflicht, Vorname ohne Nachname, Grenzen, Gesamtlänge.
  - `LegacyMandateMapperTest` (erweitert): alle Kombinationen der drei Felder, Hinweis (SC-008).
  - `ListFilterTest`: jede Angabe aus FR-001 (SC-003), Wörter in verschiedenen Angaben, nicht
    berücksichtigte Angaben.
  - `ListOrderTest`: jede Spalte in beiden Richtungen, Umlaute, Gleichstand, fehlende Werte.
- **Integration:**
  - `MandateListIT`: vier Statusstufen, Anzahlen, Seiten vollständig und ohne Dopplung (SC-004), Seite
    hinter dem Ende, Entwurf, nicht lesbares Mandat, eingeschränkte und gelöschte Mandate.
  - `MandateListAccessIT`: fremde Mandate, Ereignis mit und ohne Begriff, Grenze getrennt vom Öffnen,
    unlesbare Eingaben zählen, 503 ohne Protokoll, Sperre bei Wiederherstellung.
  - Erweitert: `AuthorizationMatrixIT`, `HttpSurfaceIT`, `MarkerValueLeakIT`, `SecurityEventLogIT`, Tests
    zu Versionen, Export, Aufbewahrung, Entwürfen, Übernahme und Versicherungsschein.
- **Leistung:** `MandateListPerformanceTest` im Source-Set `performanceTest`: 1.000 Mandate mit je 50
  Positionen, jede Sortierung, mit und ohne Begriff (SC-002, nächtlich).
- **Vitest:** Filter mit Wartezeit, verspätete Antworten, Lebensdauer der Auswahl samt Kontowechsel,
  Sortierknöpfe, alle Meldungen, Formular mit drei Feldern, Anzeige des Namens.
- **Playwright:** `us46-mandatsliste.spec.ts`: Filtern, Sortieren, Zurückkehren, zweites Konto, keine
  Spuren, schmales Fenster, Tastatur.

**Target Platform**: wie 001

**Project Type**: Webanwendung. Betroffen sind:

- `mandate` (Liste, Inhalt, Prüfung, Übernahme, Versicherungsschein), `export`, `audit`, `shared` und
  `web` (Nutzungsgrenze)
- im Frontend `features/mandates` und `app` (`Layout`)

**Performance Goals**: SC-002: 95 % der Abrufe unter 2 s bei 1.000 Mandaten, mit jedem Filter und jeder
Sortierung. Die Messung aus 026 (0,4 s Median für dieselbe Arbeit) lässt das erwarten; für die Liste
selbst ist es noch nicht gemessen.

**Constraints**:

- Nichts auf dem Endgerät, kein Begriff in Adressen und Protokollen (FR-017).
- Feste technische Grenzen: 100 Zeichen, 300 Abrufe je 10 Minuten, 100 Mandate je Seite.

**Scale/Scope**: 1 Endpunkt ersetzt, OpenAPI 1.31.0 und 1.32.0, 1 Nutzungsart, 0 Sammlungen, 0 Abhängigkeiten, 1
Seite neu gestaltet, 1 Formular geändert, Anzeige des Namens an rund 20 Stellen, Exportformat 2, ADR 0028.

Keine offenen NEEDS CLARIFICATION. Beim Planen in der Spec geändert: Die Grenze gilt für jeden Abruf der
Liste (FR-018), und nur Fehler am Begriff sind Feldfehler (FR-003).

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-L1 | Liste oder Anzahlen verraten fremde, eingeschränkte oder gelöschte Mandate | Zuständigkeit und Sperren stehen im Datenbankfilter; Anzahlen entstehen nur aus geladenen Mandaten | `MandateListAccessIT`, `MandateListIT` |
| T-L2 | Begriff gelangt in Adresse, Protokoll, Ereignis oder Fehlertext | `POST` mit Rumpf; `toString` ohne Werte; Fehler nennen nur Feld und Code; Ereignis nur mit `scope=FILTERED` | `MarkerValueLeakIT`, `us46` |
| T-L3 | Begriff oder Liste bleiben auf dem Gerät oder erscheinen beim nächsten Konto | nur Speicher der Seite, an das Konto gebunden; `no-store`; kein Vorschlag im Feld | Vitest, `us46` |
| T-L4 | Übernommene Sitzung liest alle Listeneinträge | 300 Abrufe je 10 Minuten; Ereignis mit den ausgegebenen IDs | `MandateListAccessIT`; Restrisiko R-25 |
| T-L5 | Überlast durch wiederholtes Entschlüsseln aller Mandate | Grenze zählt vor dem Lesen des Rumpfes; Gruppen zu 50; höchstens 100 Zeichen, nur `contains` | `MandateListAccessIT`, Leistungstest |
| T-L6 | Einschleusen über Begriff, Sortierung oder Namen | Begriff erreicht die Datenbank nie; Sortierung und Status sind Aufzählungen; Ausgabe nur als Text | `ListFilterTest`, `HttpSurfaceIT` |
| T-L7 | Liste wirkt vollständig, obwohl Mandate fehlen | Anzahl nicht lesbarer Mandate in Antwort und Meldung | `MandateListIT`, Vitest |
| T-L8 | Ausgabe ohne Nachweis | Ereignis vor der Antwort, sonst 503 | `MandateListAccessIT` |
| T-L9 | Neue Namensfelder umgehen Aufbewahrung, Versionierung oder Maskierung | Feldlisten für Aufbewahrung und Versicherungsschein nennen alle drei; vorhandene Vollständigkeitstests; `toString` ohne Werte | Tests zu Aufbewahrung und Versionen, `MarkerValueLeakIT` |

**Restrisiko**: T-L4, von Jochen am 2026-12-25 angenommen; Eintrag R-25 in `docs/risk-acceptance.md`.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-L1 bis T-L9; Filter in der Datenbank; Protokoll vor Ausgabe | ✅ | ✅ |
| II Eingabeprüfung | Positivliste mit Länge, Zeichen und Aufzählungen am Rand des Moduls | ✅ | ✅ |
| III Modulith | Liste in `mandate`; andere Module erhalten nur die Anzeige; keine neue Abhängigkeit zwischen Modulen | ✅ | ✅ |
| IV Lesbarkeit | getrennte Bausteine für Lesen, Filtern, Sortieren und Ablauf | ✅ | ✅ |
| V Dokumentation | ADR 0028, Ergänzung ADR 0007, OpenAPI 1.31.0 und 1.32.0, README `mandate`, Specs 001, 005 und 024, Sicherheitsinventar, Aufbewahrung, Release-Hinweise (FR-020) | ✅ | ✅ |
| VI Test-First | Name, Filter und Sortierung zuerst als Unit-Tests, dann Zugriff, dann Oberfläche | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E, Leistung | ✅ | ✅ |
| VIII Einfachheit | ein Weg für alle Abrufe, kein Index, kein Zwischenspeicher, kein Übergangscode, keine Abhängigkeit | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/028-mandatsliste-filtern/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
├── checklists/requirements.md, checklists/security.md
└── tasks.md

backend/src/main/java/de/vera/next/mandate/internal/
├── MandateContent.java                # Policyholder mit drei Feldern, displayName()
├── RetentionFields.java, MandateRetentionService.java
├── ListedMandates.java                # liest und entschlüsselt gruppenweise
├── MandateRepository.java             # Filter je Status, Gruppe ab Mandatsnummer
├── MandateService.java                # bisherige Methode list entfällt
├── list/
│   ├── ListRequest.java, ListEntry.java, ListPage.java
│   ├── ListFilter.java                # Vergleich mit SearchText
│   ├── ListOrder.java                 # Sortierung
│   ├── MandateList.java               # Ablauf, Seite, Protokoll
│   └── web/{MandateListController,MandateListCounter}.java
├── validation/MandateInputValidator.java
├── legacy/LegacyMandateMapper.java    # drei Felder, FIRST_NAME_ONLY
├── document/InsuranceDocument.java, SampleInput.java
└── web/{MandateInput,MandateResponse,MandateSummaryResponse,MandatePageResponse}.java
backend/src/main/resources/mandate/draft-fields.json
backend/src/main/java/de/vera/next/export/internal/ExportFormat.java   # Version 2
backend/src/main/java/de/vera/next/shared/UsageKind.java               # MANDATE_LIST
backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java
backend/src/performanceTest/java/de/vera/next/mandate/internal/MandateListPerformanceTest.java
frontend/src/features/mandates/
├── MandateListPage.tsx, MandateListFilter.tsx, MandateListTable.tsx
├── MandateListContext.tsx, mandateListApi.ts
├── policyholderName.ts
└── MandateForm.tsx, mandateFormValues.ts, fieldMessages.ts, VersionSummaryView.tsx, Dialoge
frontend/src/app/Layout.tsx            # MandateListProvider
frontend/e2e/us46-mandatsliste.spec.ts, frontend/e2e/support/{mandates,session}.ts
docs/adr/0028-mandatsliste-nach-dem-entschluesseln.md
docs/risk-acceptance.md                # R-25
```

**Structure Decision**: Die Liste bekommt wie die Suche (026) ein eigenes Unterpaket in `mandate`; eine
Klasse im Paket `internal` trennt den Zugriff auf Datenbank und Schlüssel von der Fachlogik. Wo genau
Klassen der Web-Schicht heute liegen, richtet sich nach dem Bestand.

## Umsetzungsreihenfolge und Risiken

Zwei Pull Requests, weil es zwei Anliegen sind (Constitution, kleine PRs):

**PR 1, Namensfelder (US6):**

1. `Policyholder`, Prüfung, Versionen, Aufbewahrung, Übernahme, Export, Versicherungsschein, OpenAPI.
2. Formular, Anzeige, Entwürfe, E2E-Hilfen, Release-Hinweise.

**PR 2, Liste (US1 bis US5), baut auf PR 1 auf:**

3. Filter und Sortierung mit Unit-Tests; Lesen, Endpunkt, Grenze, Protokoll; Leistungstest.
4. Oberfläche: Filter und Erhalten der Auswahl (US1, US2), Status (US3), Sortierung (US4).
5. E2E, ADR 0028, Doku, R-25.

Risiken:

- **Überschneidung mit 027:** 027 wird zuerst gemergt, dann dieser Branch nachgezogen (research R10).
- **Umfang von PR 1:** 46 Testdateien im Backend nennen den Versicherungsnehmer oder ein Feld `name`.
  Gegenmaßnahme: Testhilfen zuerst umstellen; keine fachliche Änderung im selben Schritt.
- **Alte Testdaten:** Nach dem Update sind bestehende Testmandate nicht lesbar. Vor dem Ausliefern muss
  weiter gelten, dass es keine echten Mandate gibt.
- **Leistung auf langsameren Servern:** Leistungstest vor der Oberfläche; reicht er nicht, bekommt die
  Voreinstellung einen eigenen Weg über die Datenbank (research R1).
- **Entfall von `GET /api/mandates`:** Tests und Leistungstests nutzen ihn. Gegenmaßnahme: gemeinsame
  Hilfsmethode vor dem Entfernen.

## Complexity Tracking

Keine Abweichungen von der Constitution.

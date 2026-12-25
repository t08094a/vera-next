# Implementation Plan: Suche nach Versicherungspositionen

**Branch**: `026-positionssuche` | **Date**: 2026-12-24 | **Spec**: [spec.md](spec.md) |
**Issue**: [#57](https://github.com/t08094a/vera-next/issues/57)

**Input**: Feature specification from `/specs/026-positionssuche/spec.md`

## Summary

Vertrauenspersonen suchen Positionen in der Mandatsübersicht über alle eigenen Mandate und im
geöffneten Mandat nur in diesem. Der Server liest die Mandate gruppenweise, entschlüsselt sie und
vergleicht im Speicher; ein Suchindex ist nach der Messung nicht nötig (research R1: 0,4 s für 1.000
Mandate, 1,8 s mit 5.000 Versionen). Jeder Treffer trägt eine Kennzeichnung, ob er dem heute gültigen
Stand entspricht (R4). Begriff und Auswahl gehen im Rumpf eines `POST` an einen neuen Endpunkt (R5);
jede Suche wird ohne Begriff protokolliert (R6). Im Frontend hält das `Layout` die Trefferliste im
Speicher und lässt sie beim Springen zwischen Treffern stehen (R7, R8).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9

**Primary Dependencies**: keine neuen

**Storage**: keine neuen Daten; gelesen werden `mandates` und `mandate_versions`
([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind:

- V2: Positivliste, Länge und Zeichen der Eingabe; feste Grenzen gegen Massenabfragen.
- V8: nur eigene Mandate, Rolle Vertrauensperson; fremd = nicht vorhanden.
- V14: kein Begriff und keine Mandatsdaten in Adresse, Protokoll und Browser-Speicher; `no-store`.
- V16: Ereignis je Suche ohne Begriff; ohne Protokolleintrag keine Ausgabe.

**Testing**:

- **JUnit:**
  - `SearchTextTest`: Groß- und Kleinschreibung, Umlaute, zerlegte Umlaute, Akzente, Kennungen ohne
    Trennzeichen, Sonderzeichen ohne Sonderwirkung.
  - `PositionMatcherTest`: jede Angabe aus FR-002 mit eindeutigem Wert (SC-003), Wörter in
    verschiedenen Angaben, nur eingrenzende Angaben, nicht durchsuchte Angaben.
  - `HitStateTest`: jede Zeile der Kennzeichnung (SC-006), samt künftig gültiger Versionen.
  - `SearchRequestTest`: Grenzen, Steuerzeichen, unerlaubte Kombinationen.
- **Integration:**
  - `PositionSearchIT`: beide Suchbereiche, Entwurf, frühere Versionen, gekündigt, archiviert, reduziert,
    eingeschränkt, gelöscht, Reihenfolge, über 200 Treffer, unlesbares Mandat, Zeitgrenze mit
    verstellbarer Uhr.
  - `PositionSearchIT` prüft außerdem: Text einer internen Bemerkung nie in der Antwort (FR-009).
  - `PositionSearchAccessIT`: gleiche Werte in fremden Mandaten, fremdes Mandat und unbekannte
    Version, Ereignis, Nutzungsgrenze, 503 ohne Protokoll, Sperre bei Wiederherstellung.
  - Erweitert: `AuthorizationMatrixIT`, `HttpSurfaceIT`, `MarkerValueLeakIT` (Begriff und Treffer),
    `SecurityEventLogIT`.
- **Leistung:** `PositionSearchPerformanceTest` im Source-Set `performanceTest` (SC-002, nächtlich).
- **Vitest:** Suchfeld mit Fehlern, Trefferliste mit allen Kennzeichnungen und Lagen, Lebensdauer beim
  Seitenwechsel, verspätete Antwort nach Schließen, neuer Suche und Abmelden, Druck ausgeblendet, Sprung und fehlende Position, Abgleich von
  `type-labels.json`.
- **Playwright:** `us45-positionssuche.spec.ts`: Suche über Mandate, Sprung zwischen Treffern, Suche im
  Entwurf mit früheren Versionen, zweites Konto, keine Spuren, schmales Fenster.

**Target Platform**: wie 001

**Project Type**: Webanwendung. Betroffen sind:

- `mandate` (neues Paket `internal.search`), `audit` (Ereignistyp), `shared` und `web`
  (Nutzungsgrenze)
- im Frontend `features/search` (neu), `features/mandates` (drei Seiten), `app` (`Layout`)

**Performance Goals**: SC-002: 95 % unter 3 s bei 1.000 Mandaten mit je 50 Positionen, unter 10 s mit
durchschnittlich 5 Versionen, unter 2 s in einem Mandat.

**Constraints**:

- Nichts auf dem Endgerät, kein Begriff in Adressen und Protokollen (FR-016).
- Feste Grenzen: 100 Zeichen, 200 Treffer, 60 Suchen je 10 Minuten, 15 Sekunden je Suche.

**Scale/Scope**: 1 Endpunkt, OpenAPI 1.29.0, 1 Ereignistyp, 1 Nutzungsart, 0 Sammlungen, 0
Abhängigkeiten, 1 Suchfeld auf 3 Seiten, 1 Trefferliste, ADR 0026.

Keine offenen NEEDS CLARIFICATION. Beim Planen ergänzt und in der Spec vermerkt: die Kennzeichnung
„ändert sich ab …“ (FR-010) und die Zeitgrenze von 15 Sekunden (FR-013).

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-S1 | Suche liefert oder verrät Positionen fremder Mandate (Treffer, Anzahl, Fehlertext) | Zuständigkeit steht im Datenbankfilter, fremde Mandate werden nie geladen; Anzahl nur aus eigenen; fremde `mandateId` = 404 wie unbekannt | `PositionSearchAccessIT` |
| T-S2 | Begriff oder Treffer gelangen in Adresse, Protokoll, Ereignis, Fehlertext | `POST` mit Rumpf; `toString` ohne Werte; Fehler nennen nur Feld und Code; Ereignis nur mit IDs | `MarkerValueLeakIT`, `us45` |
| T-S3 | Mandatsdaten bleiben auf dem Gerät | nur Speicher der Seite, keine `history.state`; `no-store`; Neuladen und Abmelden leeren | Vitest, `us45` |
| T-S4 | Übernommene Sitzung greift Kennzeichen massenhaft ab | 60 Suchen je 10 Minuten, 200 Treffer; eigener Ereignistyp mit den Mandaten | `PositionSearchAccessIT` |
| T-S5 | Überlast durch teure Suchen oder Begriffe | Eingabe höchstens 100 Zeichen; nur `contains`, keine regulären Ausdrücke; Gruppen zu 10, je ein Mandat entschlüsselt; 15 Sekunden | `PositionSearchIT`, Leistungstest |
| T-S6 | Einschleusen über Begriff oder Positionstexte | Begriff erreicht die Datenbank nie; Ausgabe nur als Text (React) | `SearchTextTest`, Vitest |
| T-S7 | Falsche Auskunft „versichert“ | Kennzeichnung aus einer Tabelle mit Test je Zeile; unvollständige Suche nie als Fehlanzeige | `HitStateTest`, `PositionSearchIT` |
| T-S8 | Suche umgeht Aufbewahrung (eingeschränkt, gekürzt, gelöscht) | dieselben Filter wie Liste und Öffnen; keine zusätzlichen Daten | `PositionSearchIT` |
| T-S9 | Ausgabe ohne Nachweis | Ereignis vor der Antwort, sonst 503 | `PositionSearchAccessIT` |

**Restrisiken**: Die Trefferliste zeigt neben einem Mandat auch Angaben anderer Mitglieder. Jochen hat
das bewusst so entschieden (2026-12-24, FR-012); „Schließen“ ist immer erreichbar. Das gezielte
Abgreifen über eine übernommene Sitzung (T-S4) hat er als R-23 angenommen (2026-12-24).

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-S1 bis T-S9; Filter in der Datenbank; Protokoll vor Ausgabe | ✅ | ✅ |
| II Eingabeprüfung | Positivliste mit Länge, Zeichen und erlaubten Kombinationen am Rand des Moduls | ✅ | ✅ |
| III Modulith | alles in `mandate`; Datenbank und Schlüssel nur in `SearchMandates`; keine neue Abhängigkeit zwischen Modulen | ✅ | ✅ |
| IV Lesbarkeit | getrennte Bausteine für Text, Vergleich, Kennzeichnung und Ablauf | ✅ | ✅ |
| V Dokumentation | ADR 0026, OpenAPI 1.29.0, README `mandate`, Ergänzung ADR 0007, Sicherheitsinventar, Aufbewahrung mit Hinweis zum Verarbeitungsverzeichnis (FR-020), Release-Hinweise | ✅ | ✅ |
| VI Test-First | Vergleich und Kennzeichnung zuerst als Unit-Tests, dann Zugriff, dann Oberfläche | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E, Leistung | ✅ | ✅ |
| VIII Einfachheit | kein Index, kein Zwischenspeicher, ein Endpunkt, ein Thread, keine Abhängigkeit | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/026-positionssuche/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md

backend/src/main/java/de/vera/next/mandate/internal/
├── SearchMandates.java               # liest und entschlüsselt gruppenweise
├── MandateRepository.java            # Seite ab Mandatsnummer
├── MandateVersionStore.java          # Köpfe und einzelne Schnappschüsse
└── search/
    ├── SearchText.java               # Normalisierung, Wörter
    ├── PositionMatcher.java          # Angaben einer Position, Treffer, Fundstellen
    ├── TypeLabels.java               # Bezeichnungen aus type-labels.json
    ├── HitState.java                 # Kennzeichnung
    ├── PositionSearch.java           # Ablauf, Grenzen, Protokoll
    ├── SearchRequest.java, SearchResult.java
    └── web/PositionSearchController.java
backend/src/main/resources/mandate/type-labels.json
backend/src/main/java/de/vera/next/audit/SecurityEventType.java        # POSITION_SEARCHED
backend/src/main/java/de/vera/next/shared/UsageKind.java               # POSITION_SEARCH
backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java
backend/src/performanceTest/java/de/vera/next/mandate/internal/PositionSearchPerformanceTest.java
frontend/src/features/search/
├── searchApi.ts, PositionSearchContext.tsx
├── PositionSearchForm.tsx, PositionSearchResults.tsx, hitState.ts
├── useTargetPosition.ts, search.css
frontend/src/app/Layout.tsx
frontend/src/features/mandates/{MandateListPage,MandateDetailPage,MandateVersionPage,PositionsSection}.tsx
frontend/e2e/us45-positionssuche.spec.ts
docs/adr/0026-suche-nach-dem-entschluesseln.md
docs/risk-acceptance.md                                                # R-23
```

**Structure Decision**: Die Suche liegt im Modul `mandate`, weil Zugriffsrecht, Status, Versionen und
Schlüssel dort liegen. Wie bei den Entwürfen (025) trennt eine Klasse im Paket `internal` den Zugriff
auf Datenbank und Schlüssel von der Fachlogik im Unterpaket.

## Umsetzungsreihenfolge und Risiken

1. **Backend, Logik:** `SearchText`, `PositionMatcher`, `TypeLabels`, `HitState` mit Unit-Tests.
2. **Backend, Zugriff:** gruppenweises Lesen, `PositionSearch`, Ereignis, Nutzungsgrenze, Controller,
   OpenAPI; Leistungstest.
3. **Frontend, Suche in allen Mandaten:** Suchfeld, Trefferliste im `Layout`, Sprung (US1, US2).
4. **Frontend, Suche im Mandat und frühere Versionen:** Mandatsseite, Versionsseite (US1, US3).
5. **Abschluss:** E2E, ADR, Doku.

Risiken:

- **Kennzeichnung bei mehreren Ständen:** offener Entwurf und künftig gültige Version zugleich sind
  leicht falsch zu werten. Gegenmaßnahme: Tabelle im Datenmodell, ein Test je Zeile.
- **Trefferliste im `Layout`:** Sie steht auf allen Seiten unter `/mandate`, auch neben Formularen und
  beim Drucken. Gegenmaßnahme: Vitest für Seitenwechsel, Druck ausgeblendet, Entwürfe (025) sichern
  Eingaben beim Wechsel.
- **Langsamerer Server im Betrieb:** Die Messung lief auf einem Entwicklungsrechner. Gegenmaßnahme:
  nächtlicher Leistungstest in der CI, Zeitgrenze mit ehrlicher Meldung.

## Complexity Tracking

Keine Abweichungen von der Constitution.

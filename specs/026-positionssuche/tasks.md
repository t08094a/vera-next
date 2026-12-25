# Tasks: Suche nach Versicherungspositionen

**Input**: Design documents from `/specs/026-positionssuche/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#57](https://github.com/t08094a/vera-next/issues/57)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen
Umsetzung geschrieben und muss zuerst fehlschlagen. Jede Prüfregel braucht Negativ- und
Angriffsfälle (Konstitution II).

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next/mandate/internal`,
`BT` = `backend/src/test/java/de/vera/next`, `FS` = `frontend/src/features/search`,
`FM` = `frontend/src/features/mandates`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Einen Gegenstand in allen eigenen Mandaten finden, auch im geöffneten Mandat (P1)
  - US2: Erkennen, ob der Gegenstand versichert ist (P1)
  - US4: Nur eigene Mandate, keine Spuren (P1)
  - US3: Frühere Versicherung nachschlagen (P2)

## Phase 1: Setup

- [X] T001 [P] OpenAPI 1.29.0 nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml: `POST /api/mandates/position-search` mit den Schemas `PositionSearchRequest`, `PositionSearchResult`, `PositionSearchHit`, `PositionMatch` und `PositionHitState` (Werte aus data-model.md, Kennzeichnung) und allen Statuscodes; danach `npm run generate:api` für frontend/src/shared/api/schema.d.ts.
- [X] T002 [P] Ereignisart `POSITION_SEARCHED` in backend/src/main/java/de/vera/next/audit/SecurityEventType.java (spec FR-015) mit Test in BT/audit/SecurityEventLogIT.java (IDs der Mandate, kein weiterer Inhalt); Eintrag in specs/001-mandatsverwaltung/contracts/modules.md.
- [X] T003 [P] Nutzungsart `POSITION_SEARCH` in backend/src/main/java/de/vera/next/shared/UsageKind.java und backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java: 60 je 10 Minuten im Fenster von `MANDATE_READ`, eigener Zähler (spec FR-017, research R6). Test in BT/web/UsageLimiterIT.java: 60 erlaubt, 61. abgewiesen mit Ereignis, `MANDATE_READ` unberührt, neues Fenster.

## Phase 2: Foundational (blockiert alle Stories)

- [X] T004 [P] Test `SearchTextTest` in BT/mandate/internal/search/ (research R3): Groß- und Kleinschreibung, „ä/ae“, „ö/oe“, „ü/ue“, „ß/ss“ in beide Richtungen, zerlegte Umlaute, übrige Akzente; Teilen in Wörter, Wörter nur aus Trennzeichen entfallen; Kennungen ohne Leerzeichen, `-`, `.`, `/`; `*`, `%`, `(`, `\`, `.*` wirken als gewöhnliche Zeichen.
- [X] T005 `SearchText` in BM/search/SearchText.java und BM/search/package-info.java (`@NullMarked`) nach spec FR-003, FR-004, bis T004 grün ist.
- [X] T006 [P] Bezeichnungen: backend/src/main/resources/mandate/type-labels.json mit Fahrzeug-, Maschinen- und Fruchtarten, `TypeLabels` in BM/search/TypeLabels.java (Fehler beim Start, wenn ein Aufzählungswert fehlt) mit `TypeLabelsTest` in BT/mandate/internal/search/; Vitest FS/typeLabels.test.ts gleicht die Datei mit `VEHICLE_TYPES`, `MACHINE_TYPES` und den Fruchtarten in FM/positionsApi.ts und FM/harvest.ts ab.
- [X] T007 Test `PositionMatcherTest` in BT/mandate/internal/search/:
  - jede Angabe der Tabelle „Durchsuchte Angaben“ in data-model.md mit eindeutigem Wert (spec SC-003)
  - Wörter in verschiedenen Angaben; „nur eingrenzend“ reicht allein nicht („huber“, „schweinestall“)
  - Versicherungsnehmer zählt nur bei der Suche in allen Mandaten
  - Betrag, Menge, Anschrift, IBAN und Bemerkungen zum Mandat finden nichts
  - Fundstellen: höchstens drei, ohne Titel, Ausschnitt höchstens 160 Zeichen, `internalNote` ohne Text, nie Name, Gruppe oder Gebäude
- [X] T008 `PositionMatcher` in BM/search/PositionMatcher.java, durchsucht die Angaben aus spec FR-002, liefert die Fundstellen nach data-model.md `Hit.matches`, bis T007 grün ist.
- [X] T009 [P] Test `SearchRequestTest` in BT/mandate/internal/search/: Grenzen 1, 2, 100, 101 Zeichen nach dem Kürzen, nur Trennzeichen, Steuerzeichen, unerlaubte Kombinationen; eine falsch geformte `mandateId` ist kein Feldfehler (404, siehe T025); `toString` ohne Begriff.
- [X] T010 `SearchRequest` in BM/search/SearchRequest.java mit den Prüfungen aus data-model.md für `SearchRequest.query`, data-model.md `SearchRequest.mandateId`, data-model.md `SearchRequest.versionNumber`, data-model.md `SearchRequest.includeArchived` und data-model.md `SearchRequest.includeEarlierVersions` (spec FR-005, FR-007), bis T009 grün ist.
- [X] T011 Lesender Zugriff (research R2, R4), Test zuerst in BT/mandate/internal/SearchMandatesIT.java (Gruppen über die Mandatsnummer, wirksamer Status, eingeschränkt und gelöscht nie, fremde nie geladen, unlesbares Mandat einzeln gemeldet):
  - BM/MandateRepository.java: eigene Mandate mit wirksamem Status ab einer Mandatsnummer, höchstens 50.
  - BM/MandateVersionStore.java: Köpfe (`mandateId`, `number`, `validFrom`) mehrerer Mandate; einzelne Schnappschüsse ohne Zusammenfassung.
  - BM/SearchMandates.java: entschlüsselte Stände je Mandat; einzige Klasse mit Zugriff auf Datenbank und Schlüssel.

**Checkpoint**: Vergleich, Eingabeprüfung und Lesen stehen; noch kein Endpunkt.

## Phase 3: User Story 1 - Einen Gegenstand finden (Priority: P1)

**Goal**: Suche in der Mandatsübersicht und im geöffneten Mandat, Trefferliste bleibt offen, Sprung zur
Position.

**Independent Test**: Zwei Mandate mit je einem Traktor anlegen, in der Übersicht nach dem Kennzeichen
suchen, den Treffer öffnen: Die Position ist hervorgehoben, die Liste steht noch da.

### Tests und Umsetzung im Backend

- [X] T012 [US1] Test `PositionSearchIT` in BT/mandate/ für den Endpunkt (spec US1; FR-006 bis FR-009, FR-013):
  - alle Mandate und ein Mandat; Stand der Mandatsseite und geöffnete Version
  - Eingrenzen mit Name, Gruppe, Gebäude; nur aktive Mandate, mit Auswahl auch archivierte; reduziertes Mandat
  - Reihenfolge samt Treffern aus der abgeschlossenen Version, 201 Treffer (`total` 201, 200 ausgegeben)
  - Zeitgrenze mit verstellbarer Uhr und unlesbares Mandat ergeben `complete: false`; Protokoll nennt nur die Mandats-ID
  - Text einer internen Bemerkung nie in der Antwort
  - genau ein Ereignis `POSITION_SEARCHED` mit den ausgegebenen Mandaten, auch ohne Treffer
- [X] T013 [US1] `PositionSearch` in BM/search/PositionSearch.java und BM/search/SearchResult.java: Ablauf in der Reihenfolge aus contracts/api.md, Gruppen und Zeitgrenze (research R2), Reihenfolge nach `DisplayOrder` (spec FR-008); Grenze nach data-model.md `SearchResult.hits`, Meldung nach data-model.md `SearchResult.complete`, Felder nach data-model.md `Hit`. `Hit.state` ist bis T022 `CURRENT`.
- [X] T014 [US1] `PositionSearchController` in BM/search/web/PositionSearchController.java mit package-info.java, Fehlerantworten wie in den übrigen Controllern des Moduls, bis T012 grün ist.

### Tests und Umsetzung im Frontend

- [X] T015 [P] [US1] `searchApi` in FS/searchApi.ts mit Test: `POST` mit Rumpf, Meldungen zu 422, 429 und 503 nach contracts/ui.md.
- [X] T016 [US1] `PositionSearchContext` in FS/PositionSearchContext.tsx, Test zuerst (spec FR-012, FR-016): Lebensdauer nach der Tabelle in contracts/ui.md, verspätete Antwort nach Schließen, neuer Suche und Abmelden verworfen, nichts in `localStorage`, `sessionStorage`, `history.state` und Adresse.
- [X] T017 [P] [US1] `PositionSearchForm` in FS/PositionSearchForm.tsx mit Test (spec FR-001, FR-019): Beschriftung je Seite, „auch archivierte Mandate“ nur in der Übersicht, Suche nur auf Auslösung, Fehler am Feld, `autoComplete="off"`.
- [X] T018 [US1] `PositionSearchResults` in FS/PositionSearchResults.tsx und FS/search.css mit Test (contracts/ui.md, research R7; spec FR-019): alle Lagen der Tabelle „Trefferliste“, Fundstelle mit Feldbezeichnung, „gefunden in: Bemerkung intern“, geöffneter Treffer gekennzeichnet, Ansagen, Schließen; neben der Seite ab 60rem, sonst eigener Rollbereich; im Druck ausgeblendet. „unvollständig“ und „Keine Position gefunden“ nie zusammen.
- [X] T019 [US1] `useTargetPosition` in FS/useTargetPosition.ts mit Test (research R8; spec FR-011): Rollen, Fokus, „Gesuchte Position“, erneuter Klick, fehlende Position. Ziele mit `id="position-<id>"` in FM/PositionsSection.tsx und FM/MandateVersionPage.tsx.
- [X] T020 [US1] Einbau: Provider und Trefferliste in frontend/src/app/Layout.tsx nur unter `/mandate`; Suchfeld in FM/MandateListPage.tsx, FM/MandateDetailPage.tsx (Text für Entwurf und abgeschlossenen Stand) und FM/MandateVersionPage.tsx. Test in frontend/src/app/Layout.test.tsx: Wechsel zwischen Treffern zweier Mandate, Verlassen des Bereichs, offenes Formular sichert seinen Entwurf (025).

**Checkpoint**: Die Suche funktioniert, Treffer sind aber noch nicht gekennzeichnet. Nicht ausliefern ohne
US2 und US4.

## Phase 4: User Story 2 - Erkennen, ob der Gegenstand versichert ist (Priority: P1)

**Goal**: Jeder Treffer sagt, ob er dem heute gültigen Stand entspricht, und zeigt den Status des Mandats.

**Independent Test**: In Version 2 eine Position neu anlegen, eine ändern, eine entfernen; alle drei suchen
und die Kennzeichnungen vergleichen.

- [X] T021 [P] [US2] Test `HitStateTest` in BT/mandate/internal/search/: je Zeile der Tabelle „Kennzeichnung“ in data-model.md mindestens ein Fall (spec SC-006), dazu Entwurf und künftige Version zugleich (Fassung nur im Entwurf, Fassung aus einer abgeschlossenen Version), zwei künftige Versionen, Version 1 erst künftig gültig, keine abgeschlossene Version, nur Foto oder Reihenfolge geändert.
- [X] T022 [US2] `HitState` in BM/search/HitState.java (spec FR-010) mit dem Vergleich über `VersionChanges.fieldsOf`; liefert data-model.md `Hit.state`, data-model.md `Hit.stateVersion` und data-model.md `Hit.stateDate`, bis T021 grün ist.
- [X] T023 [US2] Stände in BM/search/PositionSearch.java (research R4), Test zuerst in BT/mandate/PositionSearchIT.java: bei allen Mandaten zusätzlich neueste abgeschlossene und heute gültige Version, je Position nur ein Treffer, Schnappschüsse nur für Mandate mit offener oder künftig gültiger Version geladen; in einem Mandat alle Versionen dieses Mandats für die Kennzeichnung, sodass ein Treffer in der geöffneten Version 1 auch ohne „auch frühere Versionen“ „nicht mehr versichert“ zeigt; Name in der gefundenen Fassung; data-model.md `Hit.versionNumber` für die zu öffnende Version; data-model.md `Hit.terminationKind` und data-model.md `Hit.terminationEndsOn` für gekündigte und ausgeschlossene Mandate.
- [X] T024 [US2] Texte der Kennzeichnung in FS/hitState.ts mit Test und Anzeige in FS/PositionSearchResults.tsx: jede Kennzeichnung als Text, zusätzlich `statusText` aus FM/mandateStatus.ts außer bei „aktiv“; Treffer mit Version öffnet `/mandate/:id/version/:n`.

**Checkpoint**: Die Auskunft „versichert“ stimmt.

## Phase 5: User Story 4 - Nur eigene Mandate, keine Spuren (Priority: P1)

**Goal**: Nachweis, dass die Suche nichts über fremde Mandate verrät und keine Spuren hinterlässt.

**Independent Test**: Zwei Konten mit denselben Werten; mit einem suchen und danach Ereignisse, Protokolle,
Adresse und Browser-Speicher nach dem Begriff durchsehen.

- [X] T025 [P] [US4] Test `PositionSearchAccessIT` in BT/mandate/ (plan T-S1, T-S4, T-S9; spec SC-004, FR-014, FR-015, FR-017): gleiche Werte in fremden Mandaten ohne Einfluss auf Treffer, `total` und `complete`; fremdes, eingeschränktes, gelöschtes, unbekanntes und falsch geformtes Mandat mit gleicher `404` und `MANDATE_NOT_ACCESSIBLE`, bei falsch geformter ID ohne ID; unbekannte Version `404`; abgewiesene Eingaben und Suchen in fremden Mandaten zählen zur Grenze; `503` ohne Treffer, wenn das Ereignis nicht geschrieben werden kann; `503` während einer Wiederherstellung.
- [X] T026 [P] [US4] Rolle, Anmeldeschritt und CSRF in BT/security/AuthorizationMatrixIT.java, `no-store` jeder Antwort in BT/mandate/PositionSearchIT.java (keine neue Seite, daher HttpSurfaceIT unverändert).
- [X] T027 [P] [US4] BT/security/MarkerValueLeakIT.java: Begriff und Treffer (auch bei Feldfehler, Grenze und unlesbarem Mandat) in keiner Sammlung, keinem Protokoll und keiner Fehlerantwort (spec SC-005); nach einer Suche gibt es außer Zähler und Ereignis keine neuen oder geänderten Dokumente (spec FR-018).
- [X] T028 [US4] Abweichungen aus T025 bis T027 beheben in BM/search/PositionSearch.java und BM/search/web/PositionSearchController.java, bis alle drei grün sind.

**Checkpoint**: US1, US2 und US4 zusammen sind auslieferbar.

## Phase 6: User Story 3 - Frühere Versicherung nachschlagen (Priority: P2)

**Goal**: „auch frühere Versionen“ findet entfernte Positionen und frühere Fassungen.

**Independent Test**: Eine Position mit Version 1 abschließen und mit Version 2 entfernen; ohne Auswahl kein
Treffer, mit Auswahl „nicht mehr versichert, zuletzt in Version 1“.

- [X] T029 [US3] Test in BT/mandate/PositionSearchIT.java (spec US3, FR-006): beide Suchbereiche, Suche in Version N nur in N und älteren, neueste passende Fassung zuerst, altes Kennzeichen als „frühere Fassung“, archiviert und frühere Versionen zusammen, reduzierte Versionen nur in vorhandenen Angaben.
- [X] T030 [US3] Ältere Versionen gruppenweise in BM/search/PositionSearch.java und BM/SearchMandates.java, bis T029 grün ist.
- [X] T031 [US3] Auswahl „auch frühere Versionen“ in FS/PositionSearchForm.tsx (in Version 1 ausgeblendet) und Hinweis bei fehlendem Treffer im Mandat in FS/PositionSearchResults.tsx, nur wenn es nach contracts/ui.md frühere Versionen gibt (`openVersion`, `lastVersion`), mit Tests.

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T032 [P] Leistungstest `PositionSearchPerformanceTest` in backend/src/performanceTest/java/de/vera/next/mandate/internal/ (spec SC-002): 1.000 Mandate mit je 50 Positionen und 5 Versionen; 95 % unter 3 s, mit früheren Versionen unter 10 s, in einem Mandat unter 2 s. Daten direkt über die Speicherklassen anlegen; nächtlicher Lauf in .github/workflows/ci.yml unverändert.
- [X] T033 [P] E2E frontend/e2e/us45-positionssuche.spec.ts (quickstart.md): Suche über zwei Mandate, Sprung zwischen Treffern mit offener Liste, Suche im Entwurf, frühere Versionen, zweites Konto ohne Treffer, kein Begriff in Adresse und Speicher, Liste nach Neuladen leer, 400 Pixel Breite ohne Verdecken, Bedienung nur mit Tastatur. Neue Konten e2e.99 bis e2e.101 in .github/workflows/ci.yml.
- [X] T034 [P] Dokumentation (spec FR-020):
  - ADR docs/adr/0026-suche-nach-dem-entschluesseln.md; Ergänzung docs/adr/0007-read-access-log.md (`POSITION_SEARCHED`).
  - backend/src/main/java/de/vera/next/mandate/README.md.
  - docs/operations/security-inventory.md: Protokollinventar, Berechtigungen, ressourcenintensive Funktionen.
  - docs/data-retention.md: Ereignis 731 Tage, keine zusätzlichen Daten, Hinweis zum Verzeichnis der Verarbeitungstätigkeiten.
  - docs/risk-acceptance.md: R-23 (angenommen von Jochen am 2026-12-24).
  - docs/release-notes.md.
- [X] T035 Gesamtprüfung:
  - `./gradlew -p backend check` und `performanceTest` (`ExportPerformanceTest` scheitert unabhängig von 026, seit 2026-12-23 auch im nächtlichen Lauf auf `main`: seine Testmandate haben keine abgeschlossene Version, 020 FR-015).
  - `cd frontend && npm run check`.
  - E2E auf frischem Stack.
- [X] T036 Schritte aus specs/026-positionssuche/quickstart.md von Hand, dabei Finden und Öffnen in höchstens 30 Sekunden (spec SC-001).

## Dependencies & Execution Order

- **Setup (Phase 1)**: T001, T002, T003 parallel.
- **Foundational (Phase 2)**: T004 vor T005; T006 unabhängig; T007 nach T005 und T006, vor T008; T009 vor
  T010; T011 unabhängig von T004 bis T010.
- **US1 (Phase 3)**: nach Phase 1 und 2. T012 vor T013, T013 vor T014. T015 nach T001; T016 nach T015; T017
  unabhängig; T018 nach T016; T019 unabhängig; T020 zuletzt.
- **US2 (Phase 4)**: T021 vor T022, T022 vor T023 (nach T013); T024 nach T018 und T023.
- **US4 (Phase 5)**: T025 bis T027 nach T014, parallel; T028 danach.
- **US3 (Phase 6)**: nach T023 (Kennzeichnung), T029 vor T030; T031 nach T017 und T018.
- **Polish (Phase 7)**: T032 nach T030; T033 nach T031; T034 parallel; T035 zuletzt automatisch, T036 durch
  Jochen.

## Parallel Example: Setup und Foundational

```text
T001 OpenAPI  ∥  T002 Ereignis  ∥  T003 Nutzungsgrenze
T004 SearchText  ∥  T006 Bezeichnungen  ∥  T009 Eingabeprüfung  ∥  T011 Lesen
```

## Parallel Example: User Story 1

```text
T012 PositionSearchIT  ∥  T015 searchApi  ∥  T017 Suchfeld
```

## Parallel Example: User Story 4

```text
T025 Zugriff  ∥  T026 Rollen und HTTP  ∥  T027 Markerwerte
```

## Implementation Strategy

1. **MVP**: Phasen 1 und 2, dann US1, US2 und US4. Alle drei haben Priorität P1: Ohne Kennzeichnung gäbe
   die Suche falsche Auskunft, ohne den Nachweis der Trennung darf sie nicht in Betrieb.
2. **Dann US3** (frühere Versionen).
3. **Dann Polish** mit Leistungstest, E2E und Dokumentation.

## Phase 8: Convergence

- [X] T037 Zeitgrenze von 15 Sekunden je Mandat statt nur je Gruppe prüfen, auch bei der Suche in einem Mandat, und die Schnappschüsse einer Gruppe in Portionen laden, sodass nie alle Versionen von 50 Mandaten zugleich entschlüsselt im Speicher liegen: backend/src/main/java/de/vera/next/mandate/internal/SearchMandates.java und backend/src/main/java/de/vera/next/mandate/internal/search/PositionSearch.java, Tests zuerst in PositionSearchTest und SearchMandatesIT per FR-013, plan: T-S5 (partial)
- [X] T038 Tests über den Endpunkt in backend/src/test/java/de/vera/next/mandate/PositionSearchIT.java ergänzen: reduziertes Mandat und seine früheren Versionen werden nur in den noch vorhandenen Angaben gefunden (Beschreibung und Bemerkungen nicht mehr); Eingrenzen mit Gruppe, Raum und Gebäude; Gebäudename nur bei mehreren Gebäuden; Reihenfolge nach Gruppe und Gebäude per T012, T029, Edge Case „reduziertes Mandat“ (partial)
- [X] T039 Nach „Trefferliste schließen“ den Fokus auf das Suchfeld der Seite setzen, ohne Suchfeld auf den Seiteninhalt: frontend/src/features/search/PositionSearchResults.tsx, mit Test per FR-019 (partial)
- [X] T040 Test in frontend/src/features/search/PositionSearch.test.tsx ergänzen: Eine Antwort, die erst nach dem Abmelden eintrifft, zeigt keine Treffer per FR-012, T016 (partial)
- [X] T041 Kopf, Statuszeile und Beschriftung der Schaltfläche in specs/026-positionssuche/contracts/ui.md an die gebaute Fassung angleichen („Suche nach „…“ in allen Ihren Mandaten“, „7 Treffer“, „Trefferliste schließen“) per contracts/ui.md: Trefferliste (contradicts)

## Phase 9: Nach dem Code-Review (Jochen 2026-12-24: alle Befunde beheben)

- [X] T042 Eigener Zustand je Mandat, damit weder ein offener Dialog noch eine verspätete Antwort in das nächste Mandat gelangt: frontend/src/features/mandates/MandateDetailPage.tsx, Tests in frontend/src/features/search/PositionSearch.test.tsx per FR-011
- [X] T043 In einem Mandat nur die Versionen ab der geöffneten bzw. heute gültigen lesen: backend/src/main/java/de/vera/next/mandate/internal/SearchMandates.java, Test in PositionSearchIT per FR-006, FR-013
- [X] T044 Schnappschüsse erst laden, wenn das Mandat an der Reihe ist, zu je 5; ein Ausfall der Datenbank beendet die Suche: SearchMandates.java und MandateVersionStore.java, Tests in SearchMandatesIT per plan: T-S5
- [X] T045 Die Suche nicht als gespeicherte Änderung eines Einstellungsformulars werten: frontend/src/shared/api/client.ts, Test in searchApi.test.ts per 025 FR-014
- [X] T046 Auch unlesbare Anfragen zur Grenze zählen: backend/src/main/java/de/vera/next/mandate/internal/search/web/PositionSearchCounter.java, Test in PositionSearchIT per FR-017
- [X] T047 Befund „Trefferliste scrollt auf schmalen Bildschirmen weg“ geprüft und widerlegt (Chromium und Firefox, 2026-12-25); frontend/e2e/us45-positionssuche.spec.ts prüft es jetzt per FR-012

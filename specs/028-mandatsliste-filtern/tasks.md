# Tasks: Mandatsliste filtern und sortieren

**Input**: Design documents from `/specs/028-mandatsliste-filtern/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#77](https://github.com/t08094a/vera-next/issues/77)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen
Umsetzung geschrieben und muss zuerst fehlschlagen. Jede Prüfregel braucht Negativ- und
Angriffsfälle (Konstitution II).

**Kurzform der Pfade**: `BV` = `backend/src/main/java/de/vera/next`, `BM` = `BV/mandate/internal`,
`BT` = `backend/src/test/java/de/vera/next`, `FM` = `frontend/src/features/mandates`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US6: Vor- und Nachname getrennt erfassen (P1), **Pull Request 1**
  - US1: Ein Mandat über einen Begriff finden (P1), ab hier **Pull Request 2**
  - US2: Zur gefilterten Liste zurückkehren (P1)
  - US5: Nur eigene Mandate, keine Spuren (P1)
  - US3: Nach Status eingrenzen (P2)
  - US4: Die Liste sortieren (P2)

US6 steht vorn, weil Filter, Sortierung und Anzeige die getrennten Felder brauchen.

## Phase 1: Setup

- [X] T001 Feature 027 ist in `main`; diesen Branch darauf nachziehen (research R10). Freie Nummern prüfen und bei Abweichung in plan.md, research.md und contracts/api.md nachziehen: OpenAPI in specs/001-mandatsverwaltung/contracts/openapi.yaml, ADR in docs/adr/, Risiko in docs/risk-acceptance.md. Weiter gilt: keine echten Mandate (spec Assumptions).

## Phase 2: User Story 6 - Vor- und Nachname getrennt erfassen (Priority: P1) — Pull Request 1

**Goal**: Firma, Vorname und Nachname sind eigene Felder in Formular, Übernahme und Export; überall gilt
dieselbe Schreibweise.

**Independent Test**: Je ein Mandat mit Person, mit Firma und mit beidem anlegen und eine Prüfdatei des
Altsystems übernehmen; Mandatsseite, Versicherungsschein, Liste und Export vergleichen.

### Backend

- [X] T002 [US6] OpenAPI 1.31.0 nach contracts/api.md, Abschnitte `Policyholder` und Übernahme, in specs/001-mandatsverwaltung/contracts/openapi.yaml: `company`, `firstName`, `lastName` statt `name`, Hinweis `FIRST_NAME_ONLY`; danach `npm run generate:api` für frontend/src/shared/api/schema.d.ts.
- [X] T003 [P] [US6] Test `PolicyholderTest` in BT/mandate/internal/PolicyholderTest.java: Anzeige für jede Zeile der Tabelle „Anzeige“ in data-model.md; ohne Firma und Nachname nicht erzeugbar; gespeicherter Inhalt nur mit `name` lässt sich nicht lesen (research R8); `toString` ohne Werte.
- [X] T004 [P] [US6] Test in BT/mandate/MandateInputValidationTest.java erweitern: jede Zeile der Feldfehler zu `Policyholder` in data-model.md, Grenzen 200 und 201 Zeichen je Feld und für die Anzeige, Leerzeichen gelten als leer, Steuerzeichen, unbekanntes Feld `name` ergibt 400.
- [X] T005 [US6] `Policyholder` in BM/MandateContent.java mit `displayName()` und den Regeln aus data-model.md `Policyholder.company`, data-model.md `Policyholder.firstName` und data-model.md `Policyholder.lastName`; Prüfung in BM/validation/MandateInputValidator.java; Ein- und Ausgabe in BM/web/MandateInput.java und BM/web/MandateResponse.java, bis T003 und T004 grün sind. Alle Stellen, die bisher `policyholder().name()` lesen, nutzen `displayName()`: BM/ContributionMandatesService.java, BM/DraftMandates.java, BM/search/PositionSearch.java, BM/web/MandateSummaryResponse.java, BM/document/InsuranceDocument.java und BM/document/SampleInput.java (spec FR-023).
- [X] T006 [US6] Testhilfen und Rümpfe auf die neuen Felder umstellen, ohne fachliche Änderung: zuerst BT/mandate/MandateTestData.java, BT/mandate/internal/RetentionTestMandates.java und BT/mandate/internal/search/TestMandates.java, dann alle übrigen Treffer von `policyholder` in backend/src/test und backend/src/performanceTest.
- [X] T007 [US6] Versionen und Aufbewahrung, Tests zuerst in BT/mandate/internal/VersionChangesTest.java, BT/mandate/internal/VersionResetTest.java, BT/mandate/MandateVersionsIT.java, BT/audit/ChangeLogIT.java, BT/mandate/RetentionFieldsTest.java und BT/retention/internal/run/ReduceIT.java: die drei Pfade statt `policyholder.name` in `CERTIFICATE_FIELDS`, `withCertificateOf` und `values()` in BM/MandateContent.java, `MANDATORY` in BM/RetentionFields.java, Kürzen in BM/MandateRetentionService.java behält alle drei Felder (spec FR-022, FR-025).
- [X] T008 [P] [US6] Export, Tests zuerst in BT/export/internal/ExportFormatContractTest.java, BT/export/ExportContentIT.java und BT/mandate/MandateExportIT.java: drei Felder statt `versicherungsnehmer.name` und `VERSION` 2 in BV/export/internal/ExportFormat.java (spec FR-025); specs/005-export-finanzbehoerde/contracts/export-format.md anpassen.
- [X] T009 [P] [US6] Übernahme, Tests zuerst in BT/mandate/internal/legacy/LegacyMandateMapperTest.java und BT/mandate/LegacyImportIT.java: alle Kombinationen der drei Felder unverändert (spec SC-008), ohne Nachname wird der Vorname Nachname mit Hinweis `FIRST_NAME_ONLY`, mit und ohne Firma; alle drei leer oder Anzeige über 200 Zeichen ist ein Fehler; Kontoinhaber bleibt Firma, sonst „Vorname Nachname“; Umsetzung in BM/legacy/LegacyMandateMapper.java (spec FR-024, research R9).
- [X] T010 [P] [US6] Entwürfe: Felder `company`, `firstName`, `lastName` statt `name` in backend/src/main/resources/mandate/draft-fields.json, Test zuerst in BT/mandate/internal/draft/DraftFormTest.java; die Bezeichnung eines neuen Mandats in der Entwurfsliste bildet BM/draft/DraftService.java aus den drei Feldern nach der Tabelle „Anzeige“ in data-model.md, bei unvollständiger Eingabe aus den vorhandenen (nur Vorname: der Vorname), ohne Angabe wie bisher leer; Test zuerst in BT/mandate/DraftServiceIT.java (spec FR-023, FR-025).
- [X] T011 [P] [US6] Test in BT/mandate/internal/document/InsuranceDocumentTest.java: Versicherungsschein zeigt „Huber GbR, Hans Huber“, auch mit 200 Zeichen ohne Überlauf (spec FR-023).

### Frontend

- [X] T012 [P] [US6] `policyholderName()` in FM/policyholderName.ts mit Test FM/policyholderName.test.ts: dieselben Zeilen der Tabelle „Anzeige“ in data-model.md wie T003.
- [X] T013 [US6] Formular nach contracts/ui.md, Tests zuerst in FM/MandateForm.test.tsx, FM/mandateFormValues.test.ts, FM/fieldMessages.test.ts und frontend/src/features/drafts/draftFields.test.ts: Feldgruppe mit drei Feldern und Meldungen in FM/MandateForm.tsx, FM/mandateFormValues.ts, FM/fieldMessages.ts und frontend/src/features/drafts/draftFields.ts; nur in einer offenen Version änderbar.
- [X] T014 [US6] Alle Anzeigen von `content.policyholder.name` in FM (Mandatsseite, Versionsseite, Dialoge, Formulare für Positionen, Gruppen und Gebäude) auf `policyholderName()` umstellen; einzelne Felder in FM/VersionSummaryView.tsx; Hinweis `FIRST_NAME_ONLY` in FM/LegacyImportPage.tsx mit Test in FM/LegacyImportPage.test.tsx; Testdaten in frontend/src/test/mandates.ts.
- [X] T015 [US6] E2E-Hilfen frontend/e2e/support/mandates.ts und frontend/e2e/support/session.ts, dazu frontend/e2e/us2-anlegen.spec.ts und frontend/e2e/us7-loeschen.spec.ts anpassen; in us2-anlegen.spec.ts ein Mandat mit Firma und Person anlegen und Schreibweise auf Mandatsseite und Liste prüfen; Übernahme in frontend/e2e/us43-altsystem-uebernahme.spec.ts mit allen drei Feldern.
- [X] T016 [P] [US6] Dokumentation: docs/release-notes.md (getrennte Felder, Exportformat 2, bestehende Testmandate neu anlegen), docs/data-retention.md, specs/001-mandatsverwaltung/spec.md (FR-016) und data-model.md, specs/004-aufbewahrung-loeschung/data-model.md, specs/005-export-finanzbehoerde/spec.md, specs/020-versionierung-versicherungsschein/data-model.md, specs/024-altsystem-import/spec.md (FR-006) mit Verweis auf 028.
- [X] T017 [US6] Sicherheitsprüfung von Pull Request 1 mit `/security-review` (Constitution, Governance): Eingabeprüfung der Namensfelder, Übernahme, Export, Aufbewahrung nach plan.md T-L9. Befunde beheben, Ergebnis in die Beschreibung des Pull Requests.
- [X] T018 [US6] Prüfungen für Pull Request 1: `./gradlew -p backend check`, `npm run check`, volle E2E-Suite auf frischem Stack (quickstart.md Punkte 9 und 10).

**Checkpoint**: Pull Request 1 ist für sich lieferbar; die Liste arbeitet noch wie bisher.

## Phase 3: Foundational für die Liste (blockiert US1 bis US5) — Pull Request 2

- [X] T019 OpenAPI 1.32.0 nach contracts/api.md: `POST /api/mandates/list` mit `MandateListRequest` und erweiterten `MandatePage` und `MandateSummary` in specs/001-mandatsverwaltung/contracts/openapi.yaml; `GET /api/mandates` bleibt bis T029; danach `npm run generate:api`.
- [X] T020 [P] Nutzungsart `MANDATE_LIST` in BV/shared/UsageKind.java und BV/web/internal/MongoUsageLimiter.java: 300 je 10 Minuten, eigener Zähler (spec FR-018, research R5). Test zuerst in BT/web/UsageLimiterIT.java: 300 erlaubt, 301. abgewiesen mit Ereignis, `MANDATE_READ` unberührt und umgekehrt, neues Fenster.
- [X] T021 [P] Test `ListRequestTest` in BT/mandate/internal/list/: Grenzen 1, 2, 100, 101 Zeichen nach dem Kürzen, nur Satzzeichen, Steuerzeichen, `null` und fehlende Felder ergeben die Vorgaben, Grenzen von Seite und Größe, `toString` ohne Begriff.
- [X] T022 `ListRequest` in BM/list/ListRequest.java mit package-info.java (`@NullMarked`) und den Prüfungen nach data-model.md `MandateListRequest.query`, data-model.md `MandateListRequest.status`, data-model.md `MandateListRequest.sort`, data-model.md `MandateListRequest.direction`, data-model.md `MandateListRequest.page` und data-model.md `MandateListRequest.size` (spec FR-003), bis T021 grün ist.
- [X] T023 Lesender Zugriff (research R2), Test zuerst in BT/mandate/internal/ListedMandatesIT.java: jede Zeile der Tabelle „Status“ in data-model.md, Gruppen zu 50 über die Mandatsnummer, fremde, eingeschränkte und gelöschte nie geladen, unlesbares Mandat einzeln gemeldet und nur mit Kennung im Protokoll, Ausfall der Datenbank beendet den Abruf. Umsetzung in BM/MandateRepository.java, BM/ListedMandates.java und BM/list/ListEntry.java mit den Angaben aus data-model.md `MandateSummary`.

**Checkpoint**: Eingabeprüfung, Grenze und Lesen stehen; noch kein neuer Endpunkt.

## Phase 4: User Story 1 - Ein Mandat über einen Begriff finden (Priority: P1)

**Goal**: Tippen grenzt die Liste ein, mit Anzahl und „Filter zurücksetzen“.

**Independent Test**: Mandate mit verschiedenen Namen, Firmen, Postleitzahlen und Orten anlegen, nach
jedem Merkmal filtern und das Mandat aus der Liste öffnen.

- [X] T024 [P] [US1] Test `ListFilterTest` in BT/mandate/internal/list/: jede Angabe aus spec FR-001 mit eindeutigem Wert (SC-003), Wörter in verschiedenen Angaben, „mueller“ und „MÜLLER“, Wortteile (spec FR-002); Bankverbindung, Kontaktdaten, Straße und Bemerkungen finden nichts; `*`, `%`, `.*` wirken als gewöhnliche Zeichen.
- [X] T025 [US1] `ListFilter` in BM/list/ListFilter.java mit `SearchText` (research R3), bis T024 grün ist.
- [X] T026 [US1] Test `MandateListIT` in BT/mandate/MandateListIT.java für `POST /api/mandates/list`: Begriff mit `totalItems` und `totalInStatus`, Seite hinter dem Ende ergibt die letzte vorhandene, leere Liste, Entwurf und Gesamtsumme bei offener Version, unlesbares Mandat in `unreadableItems` und `totalInStatus`, keine Angaben außerhalb von spec FR-009 in der Antwort, `{}` ergibt die Voreinstellung.
- [X] T027 [US1] `MandateList` in BM/list/MandateList.java und BM/list/ListPage.java in der Reihenfolge aus contracts/api.md, Felder nach data-model.md `MandatePage.page`, data-model.md `MandatePage.totalItems`, data-model.md `MandatePage.totalInStatus` und data-model.md `MandatePage.unreadableItems`; `MandateListController` und `MandateListCounter` in BM/list/web/ mit package-info.java, Antworten in BM/web/MandateSummaryResponse.java und BM/web/MandatePageResponse.java; Ereignis `MANDATE_LIST_READ`, mit Begriff `scope=FILTERED` (research R6), bis T026 grün ist. Sortierung bis T043 nur nach Mandatsnummer.
- [X] T028 [US1] Leistungstest `MandateListPerformanceTest` in backend/src/performanceTest/java/de/vera/next/mandate/internal/: 1.000 Mandate mit je 50 Positionen, mit und ohne Begriff, 95 % unter 2 s (SC-002). Vor der Oberfläche ausführen; reicht es nicht, erst research R1 überarbeiten.
- [X] T029 [US1] Alle Aufrufe von `GET /api/mandates` in backend/src/test und backend/src/performanceTest über eine gemeinsame Hilfsmethode in BT/mandate/MandateIntegrationSupport.java bzw. der gemeinsamen Basis auf den neuen Endpunkt umstellen; danach `GET /api/mandates` aus specs/001-mandatsverwaltung/contracts/openapi.yaml, BM/web/MandateController.java, BM/MandateService.java und BM/MandateRepository.java entfernen. Zusammen mit T031 ausliefern, weil die Seite bis dahin den alten Endpunkt nutzt.
- [X] T030 [P] [US1] `mandateListApi` in FM/mandateListApi.ts mit Test FM/mandateListApi.test.ts: `POST` mit Rumpf, Abbruch, Meldungen zu 422, 429 und 503 nach contracts/ui.md; der Abruf gilt nicht als gespeicherte Änderung eines Formulars (wie 026 T045, frontend/src/shared/api/client.ts).
- [X] T031 [US1] Seite nach contracts/ui.md, Tests zuerst in FM/MandateListPage.test.tsx: FM/MandateListFilter.tsx und FM/MandateListTable.tsx in FM/MandateListPage.tsx; Wirkung 300 ms nach der letzten Eingabe, verspätete Antworten verworfen, Fokus bleibt im Feld, zu kurzer Begriff mit Hinweis, Statuszeile, Ansage des Ladens erst nach 1 Sekunde, alle Meldungen der Tabelle, „Filter zurücksetzen“ mit Fokus, neue Spalten mit „(Entwurf)“, getrennt von der Positionssuche (spec FR-004, FR-006 bis FR-010).

**Checkpoint**: Filtern mit Begriff ist nutzbar.

## Phase 5: User Story 2 - Zur gefilterten Liste zurückkehren (Priority: P1)

**Goal**: Begriff, Status, Sortierung und Seite bleiben bis zum Abmelden.

**Independent Test**: Filtern, auf Seite 2 blättern, ein Mandat öffnen, zurückkehren, in die Einstellungen
wechseln, zurückkehren, abmelden und wieder anmelden.

- [X] T032 [US2] Test FM/MandateListContext.test.tsx: jede Zeile der Tabelle „Listenauswahl“ in data-model.md; Kontowechsel im selben Fenster; Antwort nach dem Abmelden zeigt nichts (spec FR-013, FR-017); nichts in Adresse, `history.state`, `localStorage` und `sessionStorage` (spec SC-007).
- [X] T033 [US2] `MandateListProvider` in FM/MandateListContext.tsx, eingebunden in frontend/src/app/Layout.tsx und genutzt in FM/MandateListPage.tsx; die Liste wird bei jeder Rückkehr neu geladen, eine andere Seite in der Antwort wird übernommen, bis T032 grün ist.

## Phase 6: User Story 5 - Nur eigene Mandate, keine Spuren (Priority: P1)

**Goal**: Nachweis der Trennung, des Protokolls und der Spurenfreiheit.

**Independent Test**: Mit Markerwerten filtern und Adressen, Protokolle, Ereignisse, Fehlermeldungen und
Browser-Speicher danach durchsuchen; mit einem zweiten Konto dieselben Werte filtern.

- [X] T034 [P] [US5] Test `MandateListAccessIT` in BT/mandate/MandateListAccessIT.java: gleiche Werte in fremden, eingeschränkten und gelöschten Mandaten ohne Spur in Einträgen und Anzahlen; genau ein Ereignis mit den ausgegebenen IDs, auch ohne Treffer, `scope=FILTERED` nur mit Begriff; Grenze getrennt vom Öffnen, auch für unlesbare und abgewiesene Eingaben; 503 ohne Protokoll und während der Wiederherstellung; nach Abrufen mit Markerwert enthält die Datenbank außer Zähler und Ereignis nichts Neues, beide ohne Begriff und Mandatsdaten (spec FR-014 bis FR-019, SC-005).
- [X] T035 [P] [US5] BT/security/AuthorizationMatrixIT.java und BT/security/HttpSurfaceIT.java um den Endpunkt erweitern: jede Rolle, ohne Anmeldung, ohne CSRF-Token, unbekannte Felder und Aufzählungswerte, `Cache-Control: no-store`; `GET /api/mandates` gibt es nicht mehr.
- [X] T036 [P] [US5] BT/security/MarkerValueLeakIT.java und BT/audit/SecurityEventLogIT.java: Begriff und die Felder Firma, Vorname und Nachname als Markerwerte, auch bei 400, 422, 429 und 503 (spec SC-006).
- [X] T037 [US5] Abweichungen aus T034 bis T036 in BM/list/ und BM/ListedMandates.java beheben.

## Phase 7: User Story 3 - Nach Status eingrenzen (Priority: P2)

**Goal**: „Laufende“, „Nur gekündigte“, „Archivierte“ und „Alle“.

**Independent Test**: Je ein laufendes, gekündigtes, ausgeschlossenes und archiviertes Mandat anlegen und
jede Stufe wählen.

- [X] T038 [US3] BT/mandate/MandateListIT.java erweitern: alle vier Stufen über den Endpunkt, mit Vertragsende und Art der Kündigung, zusammen mit einem Begriff; eine Kündigung, deren Vertragsende heute verstreicht, wechselt zu „Archivierte“ (spec FR-005).
- [X] T039 [US3] Statusauswahl in FM/MandateListFilter.tsx statt der bisherigen Knöpfe, Tests zuerst in FM/MandateListPage.test.tsx: vier Stufen, Begriff bleibt beim Wechsel, Seite 1, Texte der leeren Liste je Stufe nach contracts/ui.md.

## Phase 8: User Story 4 - Die Liste sortieren (Priority: P2)

**Goal**: Jede Spalte auf- und absteigend, über alle Seiten.

**Independent Test**: Mehr als 50 Mandate anlegen, nach jeder Spalte in beide Richtungen sortieren und die
Reihenfolge über die Seiten hinweg vergleichen.

- [X] T040 [P] [US4] Test `ListOrderTest` in BT/mandate/internal/list/: jede Zeile der Tabelle „Sortierung“ in data-model.md in beiden Richtungen, Beispiel aus spec US4 Szenario 4, Gleichstand nach Mandatsnummer aufsteigend, fehlende Werte am Ende (spec FR-012).
- [X] T041 [US4] `ListOrder` in BM/list/ListOrder.java (research R4), bis T040 grün ist.
- [X] T042 [US4] BT/mandate/MandateListIT.java erweitern: 120 Mandate, jede Sortierung über alle Seiten, jedes Mandat genau einmal (spec SC-004).
- [X] T043 [US4] `ListOrder` in BM/list/MandateList.java einbinden, bis T042 grün ist; `MandateListPerformanceTest` um jede Sortierung erweitern (SC-002).
- [X] T044 [US4] Sortierknöpfe in FM/MandateListTable.tsx, Tests zuerst in FM/MandateListPage.test.tsx: `aria-sort`, Zeichen für die Richtung, zweite Wahl kehrt um, Seite 1, Sortierung bleibt bei Änderung und Zurücksetzen des Filters (spec FR-007, FR-011, FR-021).

## Phase 9: Polish

- [X] T045 E2E frontend/e2e/us46-mandatsliste.spec.ts: Filtern, Status, Sortieren, Zurückkehren, Neuladen, Abmelden, zweites Konto, keine Spuren in Adresse, Verlauf und Speicher, 400 Pixel Breite, nur Tastatur (spec FR-021); übrige E2E-Dateien, die die Liste nutzen, anpassen.
- [X] T046 [P] Dokumentation (spec FR-020): docs/adr/0028-mandatsliste-nach-dem-entschluesseln.md, Ergänzung docs/adr/0007-read-access-log.md, R-25 in docs/risk-acceptance.md, docs/data-retention.md mit Hinweis zum Verzeichnis der Verarbeitungstätigkeiten, docs/operations/security-inventory.md, BV/mandate/README.md, specs/001-mandatsverwaltung/spec.md (FR-023, FR-056) und contracts/ui.md, docs/release-notes.md.
- [X] T047 Sicherheitsprüfung von Pull Request 2 mit `/security-review` (Constitution, Governance): Zugriff, Eingabeprüfung, Protokoll, Grenze und Spuren nach plan.md T-L1 bis T-L8. Befunde beheben, Ergebnis in die Beschreibung des Pull Requests.
- [X] T048 Prüfungen für Pull Request 2: `./gradlew -p backend check`, `performanceTest --tests '*MandateListPerformanceTest'`, `npm run check`, volle E2E-Suite auf frischem Stack.
- [X] T049 quickstart.md von Hand durchgehen (Jochen), dabei SC-001 prüfen.

## Dependencies & Execution Order

- **T001** zuerst, sobald 027 gemergt ist. T003, T004 und T012 lassen sich vorher schreiben.
- **US6 (Phase 2)**: T002 → T003, T004 → T005 → T006 → T007 bis T011; T012 → T013, T014 → T015; T017, dann T018 zuletzt.
- **Foundational (Phase 3)**: braucht US6; T021 → T022 → T023.
- **US1**: T024 → T025 → T027; T026 → T027 → T028 → T031; T029 mit T031.
- **US2**: braucht T031. **US5**: braucht T027, für T035 auch T029. **US3**: braucht T031.
- **US4**: T040 → T041 → T043; T044 braucht T043 und T033, damit die Sortierung erhalten bleibt.
- **Polish**: T045 nach US1 bis US5; T046 parallel; T047, dann T048, dann T049.

## Parallel Example: User Story 6

```text
T003 PolicyholderTest  ∥  T004 Eingabeprüfung  ∥  T012 Anzeige im Frontend
T008 Export  ∥  T009 Übernahme  ∥  T010 Entwürfe  ∥  T011 Versicherungsschein  ∥  T016 Doku
```

## Parallel Example: Liste

```text
T020 Grenze  ∥  T021 Eingabe
T024 Filter  ∥  T030 Abruf im Frontend  ∥  T040 Sortierung
T034 Zugriff  ∥  T035 Rollen und HTTP  ∥  T036 Markerwerte
```

## Implementation Strategy

1. **Pull Request 1**: US6 mit Phase 1 und 2. Für sich nützlich und vor dem Produktivstart nötig.
2. **MVP der Liste**: Phase 3, dann US1, US2 und US5 (alle P1).
3. **Dann US3 und US4** (P2), danach Polish. Alles zusammen ist Pull Request 2.

## Phase 10: Convergence

- [X] T050 CRITICAL: Zahlen als Aufzählungswerte mit 400 abweisen (`{"status":0}`, `{"sort":1}`, `{"direction":1}` werden heute angenommen); Test zuerst in BT/mandate/MandateListIT.java (`refusesMalformed`), Umsetzung für alle Endpunkte in BV/web/internal/StrictJsonConfiguration.java per FR-003, Constitution II (contradicts)
- [X] T051 Ohne Begriff die Anzahl aller eigenen Mandate des Status (`totalInStatus`) statt der lesbaren (`totalItems`) nennen, damit bei nicht lesbaren Mandaten nicht „0 Mandate“ erscheint; Test zuerst in FM/MandateListPage.test.tsx, Umsetzung in FM/MandateListSection.tsx per FR-006, FR-014 (partial)
- [X] T052 Markerprüfung um den Fall 503 ohne Protokolleintrag ergänzen: Begriff, Firma, Vorname und Nachname weder in Antwort, Kopfzeilen noch technischem Protokoll, in BT/security/MarkerValueLeakIT.java oder BT/mandate/MandateListAccessIT.java; in BT/audit/SecurityEventLogIT.java `MANDATE_LIST_READ` mit `scope=FILTERED` prüfen per SC-006, T036 (partial)
- [X] T053 `useMandateList` in FM/useMandateList.ts (68 Zeilen) und `MandateListFilter` in FM/MandateListFilter.tsx (58 Zeilen) aufteilen oder die Länge im Pull Request begründen per Constitution IV (partial)

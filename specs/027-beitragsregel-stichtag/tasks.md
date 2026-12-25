# Tasks: Beitragsregel mit Stichtag für Reduzierungen

**Input**: Design documents from `/specs/027-beitragsregel-stichtag/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#93](https://github.com/t08094a/vera-next/issues/93)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen
Umsetzung geschrieben und muss zuerst fehlschlagen. Jede Prüfregel braucht Negativ- und
Angriffsfälle (Konstitution II).

**Kurzform der Pfade**: `BC` = `backend/src/main/java/de/vera/next/contribution/internal`,
`BM` = `backend/src/main/java/de/vera/next/mandate`, `BT` = `backend/src/test/java/de/vera/next`,
`FC` = `frontend/src/features/contribution`, `FA` = `frontend/src/features/admin`,
`FM` = `frontend/src/features/mandates`,
`API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**OpenAPI**: Jede Story ergänzt ihren Teil in `API` und führt danach `npm run generate:api` in `frontend`
aus. So bleiben Server und Oberfläche nach jeder Story zueinander passend.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Beitrag nach der Stichtagsregel einziehen (P1)
  - US2: Bezugstag wählen und rückwirkend einziehen (P1)
  - US3: Abweichende Summen nachvollziehen (P2)
  - US4: Stichtag in den Einstellungen pflegen (P2)
  - US5: Hinweis bei später Reduzierung (P3)

## Phase 1: Setup

- [X] T001 [P] Version 1.30.0 mit Eintrag zu 027 in `API`; noch keine Änderung an Schemas.
- [X] T002 [P] Vier erlaubte Schlüssel für Bezugstag, Stichtag, Zahl der abweichenden und der archivierten Mandate in backend/src/main/java/de/vera/next/audit/SecurityEvent.java (research R7), Test zuerst in BT/audit/SecurityEventLogIT.java: Datum nur als `yyyyMMdd`, sonst nur Zahlen, anderes wird abgewiesen.

## Phase 2: Foundational (blockiert alle Stories)

- [X] T003 [P] Test `ReductionCutoffTest` in BT/contribution/internal/: jede Zeile der Tabelle `dateIn` in data-model.md, Auswahl nach dem ersten Tag des Wirtschaftsjahres (spec FR-007), Jahr ohne passenden Eintrag.
- [X] T004 `ReductionCutoff` in BC/ReductionCutoff.java mit den Feldern data-model.md `ReductionCutoff.month`, data-model.md `ReductionCutoff.day`, data-model.md `ReductionCutoff.validFrom`, data-model.md `ReductionCutoff.validUntil` und data-model.md `ReductionCutoff.note`, bis T003 grün ist.
- [X] T005 Stichtage lesen und speichern in BC/ContributionSettings.java und BC/ContributionStore.java, Test zuerst in BT/contribution/ContributionIT.java: Dokument ohne das Feld ergibt „Februar, letzter Tag“ ab 01.01.2000 (spec FR-007, US4 Szenario 1); gespeicherte Einträge kommen unverändert zurück.
- [X] T006 [P] Test `ApplyingVersionTest` in BT/mandate/internal/: Tag selbst, Tag davor und danach, gleiches „gültig ab“ (zuletzt abgeschlossene zählt), offene Version nie, keine Version (spec FR-004).
- [X] T007 `ApplyingVersion` in BM/internal/ApplyingVersion.java als reine Funktion, bis T006 grün ist; BM/internal/MandateVersions.java lädt die Versionen eines Mandats einmal, liefert beide Stände aus dem entschlüsselten Schnappschuss und entschlüsselt dieselbe Version nur einmal (spec FR-004, research R3).
- [X] T008 Schnittstelle `forEachRunning(Bezugstag, Stichtag, sink)` in BM/ContributionMandates.java, BM/RunningMandate.java und BM/internal/ContributionMandatesService.java mit data-model.md `RunningMandate.totalInsuredSum`, data-model.md `RunningMandate.sumAtCutoff` und data-model.md `RunningMandate.archived`; Test zuerst in BT/mandate/internal/ContributionMandatesIT.java:
  - jede Zeile der Tabelle „Auswahl für Bezugstag T“ in data-model.md mit einem Fall dafür und dagegen (spec FR-020)
  - Stichtag nach dem Bezugstag und Beginn nach dem Stichtag ergeben `sumAtCutoff` = `null` (spec FR-003)
  - veränderte Klartextsumme an der Version ändert das Ergebnis nicht (spec FR-004, plan T-B1)
  - ein nicht lesbares Mandat bricht ab (spec FR-022)
  - `toString` nennt nur die Mandatsnummer (plan T-B8)

**Checkpoint**: Stichtag und Stände stehen; BC/ContributionService.java übergibt vorerst den Erzeugungstag
und keinen Stichtag, alle bisherigen Tests bleiben grün.

## Phase 3: User Story 1 - Beitrag nach der Stichtagsregel (Priority: P1)

**Goal**: Der Beitrag richtet sich nach dem höheren Wert aus Bezugstag und Stichtag. Bezugstag ist bis US2
der Tag der Erzeugung.

**Independent Test**: Mandate mit den Versionen der Beispiele A bis D anlegen, Datei erzeugen, Beträge 96,00,
90,00, 150,00 und 72,00 € vergleichen.

- [X] T009 [P] [US1] Test `ContributionBasisTest` in BT/contribution/internal/: Beispiele A bis D bis zum Beitrag, gleiche Summen, 0,00 € am Bezugstag mit und ohne Stand am Stichtag, ohne Stand am Stichtag (spec FR-002, FR-003, FR-005, SC-002).
- [X] T010 [US1] `ContributionBasis` in BC/ContributionBasis.java, bis T009 grün ist.
- [X] T011 [US1] Test in BT/contribution/ContributionIT.java mit `TestClock` (spec US1; FR-001 bis FR-005, FR-011, SC-001):
  - Beispiele A bis D in Vorschau und Datei
  - „gültig ab“ am Stichtag, am Tag danach, am 29.02. im Schaltjahr; Abschluss vor und „gültig ab“ nach dem Stichtag; offene Version
  - auf 0,00 € reduziertes, noch laufendes Mandat steht mit Beitrag in der Datei bzw. auf der Liste
  - beide Versicherungssummen kommen in der Datei nicht vor (plan T-B7)
  - kein Stichtag für das Jahr: 409 `NO_REDUCTION_CUTOFF`, Ereignis `CONTRIBUTION_REJECTED`, keine Datei (spec FR-007, FR-012)
- [X] T012 [US1] Berechnung in BC/ContributionService.java und BC/CollectionResult.java mit Stichtag des Wirtschaftsjahres, dabei data-model.md `CollectionResult.raisedCount` und data-model.md `CollectionResult.cutoffDate` setzen, bis T011 grün ist; Code `NO_REDUCTION_CUTOFF` in `API` und Meldung nach contracts/ui.md in FC/contributionApi.ts mit Test in FC/ContributionPage.test.tsx.

**Checkpoint**: Beträge für das laufende Jahr stimmen. Nicht ohne US2 ausliefern: Für das vorige Jahr zählt
noch der Tag der Erzeugung.

## Phase 4: User Story 2 - Bezugstag wählen und rückwirkend einziehen (Priority: P1)

**Goal**: „Heute“ oder ein bestimmter Tag; daraus folgen Wirtschaftsjahr, Prämiensatz und Stichtag.

**Independent Test**: Uhr auf 15.01.2027, Bezugstag 31.12.2026: Jahr 2026, Mandate und Beträge wie in einer
Vorschau vom 31.12.2026.

### Tests und Umsetzung im Backend

- [X] T013 [US2] Test `ContributionReferenceDateIT` in BT/contribution/ mit `TestClock` (spec US2; FR-018 bis FR-022, SC-007):
  - gleiche Mandate und Beträge am 31.12. und am 15.01. mit Bezugstag 31.12.
  - Erhöhung und Beginn erst im neuen Jahr zählen nicht; gekündigt zum 31.12. und archiviert zählt; Ausschluss mit Vertragsende nach dem Bezugstag zählt; eingeschränkt und reduziert nie
  - Einzugsermächtigung nach dem Bezugstag widerrufen: nur auf der Liste, nie in der Datei
  - Grenzen: erster Tag des vorigen Jahres, Tag davor, heute, morgen, Tageswechsel in Europe/Berlin; fehlend, kein Datum
  - Wirtschaftsjahr ab 01.07.; Stichtag nach dem Bezugstag
  - Warnung vor weiterer Datei hängt am Wirtschaftsjahr, nicht am Bezugstag (plan T-B3)
  - Fälligkeitstag und Formatversion gegen den Tag der Erzeugung
  - Datei nach geänderter Einzugsermächtigung, Version oder Prämiensatz: 409 `PREVIEW_OUTDATED`, keine Datei, kein Eintrag; `expected` fehlt oder ist unlesbar: 422
  - nicht lesbares Mandat: Vorschau und Datei brechen ab, kein Eintrag
- [X] T014 [US2] `referenceDate` statt `fiscalYear` nach contracts/api.md in `API`, BC/web/ContributionRequests.java, BC/web/ContributionController.java und BC/ContributionService.java (research R1): Prüfung mit Feldfehlern, `earliestReferenceDate`, `suggestedReferenceDate` und `ContributionYear.reductionCutoff` in der Übersicht; Vorschau mit `referenceDate`, `reductionCutoff` und `archivedCount` aus data-model.md `CollectionResult.referenceDate`, data-model.md `CollectionResult.cutoffDate` und data-model.md `CollectionResult.archivedCount` in BC/CollectionResult.java und BC/web/ContributionViews.java; `FISCAL_YEAR_NOT_ALLOWED` entfällt; Bezugstage außerhalb des Zeitraums als `CONTRIBUTION_REJECTED`, fehlende und unlesbare nicht (spec FR-012).
- [X] T015 [US2] Vergleich mit der Vorschau (spec FR-021): `expected` in `API`, BC/web/ContributionRequests.java und BC/ContributionService.java; Abweichung mit Ereignis `CONTRIBUTION_REJECTED`; danach ist T013 grün.
- [X] T016 [US2] Nachweis (spec FR-012, research R7), Test zuerst in BT/contribution/ContributionIT.java (Einträge in der bisherigen Form bleiben lesbar) und BT/audit/SecurityEventLogIT.java (Vorschau und Datei mit Bezugstag, Stichtag und Zahlen, ohne Namen, Mandatsnummern und Summen): BC/ContributionRuns.java mit data-model.md `Run.referenceDate`, data-model.md `Run.cutoffDate`, data-model.md `Run.raisedCount` und data-model.md `Run.archivedCount`; Ereignisse in BC/ContributionService.java; `ContributionRun` in `API` und BC/web/ContributionViews.java.

### Tests und Umsetzung im Frontend

- [X] T017 [US2] `ReferenceDateChoice` in FC/ReferenceDateChoice.tsx, Test zuerst in FC/ReferenceDateChoice.test.tsx (contracts/ui.md; spec FR-018, FR-019): „Heute“ vorausgewählt, Vorschlag und Grenzen vom Server, Fehler am Feld, Wirtschaftsjahr mit erstem und letztem Tag als Live-Region, Prämiensatz, Stichtag, Hinweis bei Stichtag nach dem Bezugstag, Bedienung per Tastatur.
- [X] T018 [US2] Einbau in FC/ContributionPage.tsx und FC/contributionApi.ts, Test zuerst in FC/ContributionPage.test.tsx: auch bei „Heute“ wird das Datum gesendet; Änderung verwirft Vorschau und Bestätigung; Jahr und Stand in der Überschrift, Jahr auf der Schaltfläche; Zahl der archivierten Mandate; Bezugstag früherer Dateien in Warnung und Tabelle, sonst „Tag der Erzeugung“; `expected` aus der gezeigten Vorschau; Meldung zu `PREVIEW_OUTDATED`; kein Eintrag in Adresse und Browser-Speicher.

- [X] T041 [US2] Widerruf der Einzugsermächtigung bei archivierten Mandaten (spec FR-024, contracts/api.md, contracts/ui.md), Test zuerst in BT/mandate/DirectDebitRevocationIT.java, BT/contribution/ContributionReferenceDateIT.java und FM/MandateDetailPage.test.tsx: `revokeDirectDebit` in BM/internal/MandateService.java, BM/internal/MandateRepository.java, BM/internal/web/MandateController.java und `API`; Schaltfläche und Nachfrage in FM/MandateDetailPage.tsx.
- [X] T042 [US2] Befunde der Durchsicht, Test zuerst: gespeicherte Stichtage bleiben beim Speichern anderer Einstellungen erhalten (BC/ContributionSettingsService.java); nach einem abgewiesenen Bezugstag lädt die Seite die Grenzen neu, eine verspätete Vorschau zu einem früheren Tag wird verworfen (FC/ContributionPage.tsx).

**Checkpoint**: Die Beträge stimmen für das laufende und das vorige Jahr. Nicht ohne US3 ausliefern: Erst dort
zeigt die Liste für die Rechnung, aus welcher Summe ein höherer Beitrag folgt.

## Phase 5: User Story 3 - Abweichende Summen nachvollziehen (Priority: P2)

**Goal**: Die Vorschau nennt alle Mandate mit höherer beitragsrelevanter Summe, einzeln druckbar.

**Independent Test**: Vorschau mit den Beispielen A bis D: Nur B steht auf der Liste, mit 120.000 € und
150.000 €.

- [X] T019 [US3] Test in BT/contribution/ContributionIT.java (spec FR-009, FR-010, FR-015, SC-003): B mit Einzugsermächtigung, ohne (Barzahler) und mit unvollständiger Bankverbindung; genau die abweichenden Mandate, sortiert nach Mandatsnummer; ohne IBAN, Kontaktdaten und Bemerkungen; beide Summen in der Liste ohne Lastschrift; nach der Vorschau keine Liste in der Datenbank (spec FR-016).
- [X] T020 [US3] Liste in BC/CollectionResult.java mit data-model.md `CollectionResult.raised` und je Eintrag data-model.md `ListEntry.contributionBasis`, Ausgabe in BC/web/ContributionViews.java und `API`, bis T019 grün ist.
- [X] T021 [P] [US3] Zugriff auf Vorschau und Datei je Rolle in BT/security/AuthorizationMatrixIT.java (spec SC-006) und Werte der neuen Liste in keiner Sammlung, keinem Protokoll und keiner Fehlerantwort in BT/contribution/ContributionMarkerLeakIT.java (plan T-B5, T-B8).
- [X] T022 [US3] `RaisedList` in FC/RaisedList.tsx, Test zuerst in FC/RaisedList.test.tsx (contracts/ui.md): Erklärung mit Stichtag, Spalten, drei Arten der Zahlung, Text ohne Treffer, Druckblatt.
- [X] T023 [US3] Einbau und Druck in FC/ContributionPage.tsx, Test zuerst in FC/ContributionPage.test.tsx: beide Summen und „Barzahler (keine Einzugsermächtigung)“ in der Liste ohne Lastschrift; nur das Druckblatt der gewählten Liste steht im Dokument (research R6); beide tragen den Vermerk „Vertraulich – nur für den Beitragseinzug, danach vernichten“ (spec FR-009).

**Checkpoint**: Jeder abweichende Beitrag lässt sich erklären.

## Phase 6: User Story 4 - Stichtag in den Einstellungen pflegen (Priority: P2)

**Goal**: Administratoren ändern den Stichtag mit Zeitraum, ohne neue Programmversion.

**Independent Test**: 31.03. ab 01.01.2028 eintragen: Für 2027 zählt weiter Ende Februar, für 2028 der 31.03.

- [X] T024 [US4] Test in BT/contribution/internal/ContributionSettingsValidationTest.java: jeder Code der Tabelle zu `reductionCutoffs` in contracts/api.md, 0, 1, 50 und 51 Einträge, 29.02., 31.04., Vermerk mit 200 und 201 Zeichen und mit Steuerzeichen, Überschneidung am Feld.
- [X] T025 [US4] Prüfung in BC/ContributionSettingsInput.java und BC/ContributionSettingsValidation.java nach data-model.md `ReductionCutoff.month`, data-model.md `ReductionCutoff.day`, data-model.md `ReductionCutoff.validFrom`, data-model.md `ReductionCutoff.validUntil` und data-model.md `ReductionCutoff.note`, bis T024 grün ist.
- [X] T026 [US4] Test in BT/contribution/CutoffSettingsIT.java (spec US4; FR-006 bis FR-008, FR-023):
  - Speichern mit erneuter Anmeldung, zwischenzeitliche Änderung, Verlauf `REDUCTION_CUTOFFS` mit altem und neuem Stand, Ereignis
  - Beginn mitten im Wirtschaftsjahr wirkt erst im nächsten; Beträge früherer Jahre bleiben gleich (spec SC-004)
  - Datei für das laufende oder vorige Jahr vorhanden und Stichtag dieses Jahres verschoben: 409 `CUTOFF_CHANGE_NOT_CONFIRMED`, nichts gespeichert; mit Bestätigung gespeichert; dasselbe, wenn der Stichtag des Jahres wegfällt oder das Wirtschaftsjahr anders beginnt (01.01. auf 01.07., Datei unter dem bisherigen ersten Tag gespeichert); ohne Datei oder ohne Verschiebung keine Rückfrage
  - Rolle „Lastschrift“ allein liest den Stichtag und kann ihn nicht ändern
- [X] T027 [US4] Speichern, Verlauf und Bestätigung in BC/ContributionSettingsService.java, BC/ContributionHistory.java, BC/web/AdminContributionController.java, BC/web/ContributionRequests.java, BC/web/ContributionViews.java und `API` (`reductionCutoffs`, `confirmCollectedYears`), bis T026 grün ist; Dateien nach dem ersten Tag des laufenden und des vorigen Jahres der bisherigen Einstellungen suchen (spec FR-023).
- [X] T028 [US4] `ReductionCutoffFields` in FA/ReductionCutoffFields.tsx, Test zuerst in FA/ReductionCutoffFields.test.tsx (contracts/ui.md): „letzter Tag“ und fester Tag, Hinzufügen, Entfernen nicht beim letzten Eintrag, Fehler am Feld.
- [X] T029 [US4] Einbau in FA/ContributionSettingsPage.tsx und FA/contributionSettingsApi.ts, Test zuerst in FA/ContributionSettingsPage.test.tsx: Verlauf „Stichtage für Reduzierungen“; Warnung mit Kästchen, Eingaben bleiben stehen; Grenze für Prämiensätze und Stichtage 50 statt 20 (009 FR-004).

**Checkpoint**: Der Stichtag ist ohne Programmänderung pflegbar.

## Phase 7: User Story 5 - Hinweis bei später Reduzierung (Priority: P3)

**Goal**: Der Abschlussdialog nennt vor dem Bestätigen den Stand am Stichtag, wenn die Reduzierung zu spät
kommt.

**Independent Test**: Beispiel B abschließen: Hinweis mit 150.000 €. „Gültig ab“ auf Januar des nächsten
Jahres: Der Hinweis verschwindet.

- [X] T030 [US5] Test `ContributionFloorsIT` in BT/contribution/ (spec FR-013 bis FR-015, plan T-B6): Werte für alle Jahre bis zum spätesten „gültig ab“, Neuaufnahme nach dem Stichtag, Jahr ohne Stichtag fehlt; fremdes, unbekanntes, gelöschtes und eingeschränktes Mandat mit gleicher 404; 409 `VERSION_NOT_OPEN`; Lesezugriff vor der Ausgabe protokolliert, ohne Protokoll keine Antwort; `no-store`; weder Prämiensatz noch Beitrag.
- [X] T031 [US5] Schnittstelle `ContributionCutoffs` in BM/ContributionCutoffs.java, implementiert in BC/CutoffDirectory.java, ohne Implementierung leer (research R5); BT/architecture/ModuleStructureTest.java und BT/contribution/ContributionModuleTest.java bleiben ohne Kreis.
- [X] T032 [US5] `ContributionFloors` in BM/internal/ContributionFloors.java mit data-model.md `ContributionFloor.fiscalYear`, data-model.md `ContributionFloor.start`, data-model.md `ContributionFloor.end`, data-model.md `ContributionFloor.cutoffDate` und data-model.md `ContributionFloor.sumAtCutoff`; Endpunkt `getContributionFloors` in BM/internal/web/VersionController.java und `API`, bis T030 grün ist.
- [X] T033 [P] [US5] Rolle, Anmeldeschritt und fremdes Mandat für den Endpunkt in BT/security/AuthorizationMatrixIT.java, Summen in keinem Protokoll in BT/security/MarkerValueLeakIT.java.
- [X] T034 [US5] Hinweis in FM/CloseVersionDialog.tsx und FM/versionsApi.ts, Test zuerst in FM/CloseVersionDialog.test.tsx (spec FR-013, FR-014): ein Abruf beim Öffnen, Bedingung nach data-model.md „Hinweis erscheint“, Datumswechsel ins nächste Jahr, Stichtag selbst und Tag danach, gleiche und höhere Summe, ungültiges Datum, Ladefehler; Abschließen bleibt immer möglich; Ansage als Live-Region.

**Checkpoint**: Alle Stories fertig.

## Phase 8: Polish & Cross-Cutting Concerns

- [ ] T035 [P] Leistungstest `ContributionPreviewPerformanceTest` in backend/src/performanceTest/java/de/vera/next/contribution/internal/ mit package-info.java (spec SC-005): 1.000 Mandate mit je 5 abgeschlossenen Versionen, Vorschau unter 10 s.
- [ ] T036 [P] Während einer Wiederherstellung 503 für Vorschau, Datei und Untergrenzen in BT/retention/RestoreIT.java (spec FR-022); `RestoreFilter` bleibt unverändert.
- [ ] T037 [P] E2E in frontend/e2e/us31-beitragseinzug.spec.ts (quickstart.md, research R9): Stichtag sichtbar, Hinweis beim Abschluss, Liste und Druck einzeln, Datei mit richtigem Betrag und ohne Versicherungssummen, Bezugstag im vorigen Jahr, morgen nicht wählbar. Erwartungen aus dem heutigen Tag berechnen, auch für Januar und Februar.
- [ ] T038 [P] Dokumentation (spec FR-017):
  - ADR docs/adr/0027-beitragsregel-mit-stichtag.md; Verweis in docs/adr/0014-beitragseinzug.md.
  - specs/009-sepa-einzug/spec.md (FR-013 bis FR-018, FR-021) und specs/020-versionierung-versicherungsschein/spec.md (FR-018).
  - backend/src/main/java/de/vera/next/contribution/README.md, backend/src/main/java/de/vera/next/mandate/README.md und specs/001-mandatsverwaltung/contracts/modules.md.
  - docs/data-retention.md: neue Angaben je Erzeugung (3 Jahre), Nutzung archivierter Mandate, Hinweis zum Verzeichnis der Verarbeitungstätigkeiten.
  - docs/operations/security-inventory.md: neue Endpunkte (Untergrenzen, Widerruf der Einzugsermächtigung), Angaben in den Ereignissen.
  - docs/risk-acceptance.md: R-24 (angenommen von Jochen am 2026-12-25, plan Restrisiko).
  - docs/release-notes.md: Beiträge können sich gegenüber dem bisherigen Stand ändern.
- [ ] T039 Gesamtprüfung: `./gradlew -p backend check`, `./gradlew -p backend performanceTest`, `cd frontend && npm run check`, E2E auf frischem Stack.
- [ ] T040 Schritte aus specs/027-beitragsregel-stichtag/quickstart.md von Hand, dabei Stichtag in unter 2 Minuten ändern (spec SC-004).

## Dependencies & Execution Order

- **Setup (Phase 1)**: T001 und T002 parallel.
- **Foundational (Phase 2)**: T003 vor T004 vor T005; T006 vor T007 vor T008. Beide Reihen parallel.
- **US1 (Phase 3)**: nach Phase 2. T009 vor T010; T010 und T011 vor T012.
- **US2 (Phase 4)**: nach US1. T013 vor T014 vor T015; T016 nach T002 und T014; T017 nach T014; T018 nach T015
  bis T017.
- **US3 (Phase 5)**: nach US2. T019 vor T020; T021 und T022 nach T020; T023 nach T022.
- **US4 (Phase 6)**: nach Phase 2, T026 zusätzlich nach US2 (Dateien je Bezugstag). T024 vor T025 vor T027;
  T026 vor T027; T028 nach T027; T029 nach T028.
- **US5 (Phase 7)**: nach Phase 2, unabhängig von US1 bis US4 (gemeinsame Dateien siehe unten). T030 vor T031 vor T032; T033 und T034 nach T032.
- **Polish (Phase 8)**: T035 nach US2; T036 nach T032; T037 nach US1 bis US5; T038 jederzeit nach US5; T039
  nach T035 bis T038; T040 zuletzt.

`API`, BC/ContributionService.java, BT/contribution/ContributionIT.java, BT/security/AuthorizationMatrixIT.java
und BT/security/MarkerValueLeakIT.java ändern mehrere Stories. Aufgaben an derselben Datei laufen deshalb
nacheinander.

## Parallel Example

```text
Phase 2:  T003 → T004 → T005   neben   T006 → T007 → T008
US1:      T009 neben T011 (Tests in verschiedenen Dateien)
US3:      T021 neben T022
US5:      T033 neben T034; die ganze Story neben US1 bis US3, außer an `API` und T033 neben T021
Polish:   T035, T036, T037, T038
```

## Implementation Strategy

1. **MVP**: Phase 1 und 2, US1 und US2. Erst zusammen stimmen die Beträge für das laufende und das vorige Jahr.
2. **Nachvollziehen**: US3, damit ein höherer Beitrag erklärbar ist. Vor der ersten Auslieferung nötig.
3. **Pflege und Hinweis**: US4, dann US5.
4. **Abschluss**: Phase 8.

Bis US4 gilt überall die Voreinstellung Ende Februar.

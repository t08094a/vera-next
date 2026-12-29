# Tasks: Erinnerung an die Überprüfung der Versicherungssummen

**Input**: Design documents from `/specs/040-erinnerung-ueberpruefung/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#82](https://github.com/t08094a/vera-next/issues/82)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und
muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Fällige Mandate sehen, US2 Hinweis zurückstellen, US3 Hinweis bei veränderten Getreidepreisen, US4 Frist und
  Schwellwert festlegen (spec.md)

Kurzformen: `BE` = backend/src/main/java/de/vera/next, `BT` = backend/src/test/java/de/vera/next, `FE` =
frontend/src/features.

## Phase 1: Setup

- [X] T001 OpenAPI 1.41.0 nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api` in frontend/src/shared/api/schema.d.ts
- [X] T002 [P] ADR docs/adr/0035-referenzpreise-veroeffentlichen.md nach research.md R9

## Phase 2: Foundational

**Purpose**: Einstellung lesen, Preise veröffentlichen, Tag am Mandat, Vorgangsart.

- [X] T003 [P] Test der Einträge (Regel an einem Tag, Grenztage, Zusammenfassung für den Verlauf) in BT/organisation/internal/SumReviewRulesPeriodTest.java
- [X] T004 `SumReviewRules` und `SumReviewRule` in BE/organisation/, `SumReviewRulesPeriod` und `SumReviewRulesService` in BE/organisation/internal/, Lesen in OrganisationStore.java und Kennung in OrganisationCollections.java (data-model.md: `organisation.periods[].years`, `organisation.periods[].yearsAfterReview`, `organisation.periods[].harvestDeviationPercent`)
- [X] T005 [P] Test in BT/reference/GrainPriceHistoryIT.java: Reihenfolge, Tag der Übernahme in Europe/Berlin, nur die vier Getreidearten, leere Sammlung
- [X] T006 `GrainPrices`, `GrainPriceIssue`, `Grain` in BE/reference/ und `GrainPriceHistory` in BE/reference/internal/; Abhängigkeit in BE/mandate/package-info.java, Text in BE/reference/package-info.java
- [X] T007 [P] Test: `sumsReviewedOn` und `sumsReviewNote` nicht aufbewahrungspflichtig in BT/mandate/RetentionFieldsTest.java; Vorgang `SUMMEN_UEBERPRUEFT` und beide Felder nur im Vollexport in BT/export/internal/ExportFormatContractTest.java (FR-015)
- [X] T008 [P] Test: Der Tag übersteht jede Kopie und das Speichern in BT/mandate/internal/MandateDocumentTest.java (T-U4)
- [X] T009 `ChangeAction.SUMS_REVIEWED` in BE/audit/ChangeAction.java, Klassen in BE/mandate/internal/RetentionFields.java, Export in BE/export/internal/ExportFormat.java und specs/005-export-finanzbehoerde/contracts/export-format.md, Feld in BE/mandate/internal/MandateDocument.java und allen Stellen, die Mandate kopieren, löschen, reduzieren oder exportieren (data-model.md: `mandates.sumsReviewedOn`, `change_log.sumsReviewNote`)

**Checkpoint**: Vorhandenes Verhalten unverändert, Bausteine stehen.

## Phase 3: User Story 1 – Fällige Mandate sehen (P1) 🎯 MVP

**Goal**: Liste, Zahl und Hinweis am Mandat mit dem Grund „Frist“; neue Version direkt aus dem Hinweis.

**Independent Test**: Ein Mandat mit einer Version, die genau so alt ist wie die Frist, erscheint mit Grund, ein jüngeres nicht;
aus dem Hinweis entsteht eine neue Version, nach deren Abschluss der Eintrag verschwindet.

- [X] T010 [P] [US1] Test in BT/mandate/internal/review/DueCheckTest.java: Grenztage, 29.02., späterer Tag aus Abschluss und Zurückstellen, geänderte Frist (FR-002)
- [X] T011 [P] [US1] Test in BT/mandate/SumReviewIT.java: Liste mit Ordnung, Seiten, offener Version und nicht lesbarem Mandat; Zahl; Hinweis am fälligen und nicht fälligen Mandat; ohne abgeschlossene Version, gekündigt, archiviert; neue Version, Verwerfen, Abschluss; Lesezugriffe und Grenzen; ungültige Seite (FR-001, FR-002, FR-004 bis FR-006, FR-009, FR-012, FR-013)
- [X] T012 [P] [US1] Test: fremdes, gelöschtes und unbekanntes Mandat in BT/security/ForeignMandateAccessIT.java, Rollen in BT/security/AuthorizationMatrixIT.java (FR-011)
- [X] T013 [US1] `ReviewCandidates` und `ReviewCandidate` in BE/mandate/internal/, letzte Abschlüsse in BE/mandate/internal/MandateVersionStore.java (research R5, R6)
- [X] T014 [US1] `DueCheck` und `SumReviews` in BE/mandate/internal/review/, Endpunkte `listDueReviews`, `countDueReviews`, `getSumReview` in BE/mandate/internal/review/web/SumReviewController.java
- [X] T015 [P] [US1] Leistungstest mit 1.000 Mandaten in backend/src/performanceTest/java/de/vera/next/mandate/internal/SumReviewPerformanceTest.java (SC-005)
- [X] T016 [P] [US1] Test der Seite in FE/mandates/SumReviewListPage.test.tsx (Gründe, leer, nicht lesbar, Blättern, Ladefehler) und des Hinweises für „Meine Mandate“ (`SumReviewNotice`) in derselben Datei (FR-004, FR-005)
- [X] T017 [P] [US1] Test des Hinweises in FE/mandates/SumReviewHint.test.tsx (neue Version, offene Version, Ladefehler, nicht fällig) (FR-006, FR-009)
- [X] T018 [US1] `sumReviewApi.ts`, `SumReviewListPage.tsx`, `SumReviewNotice.tsx`, `SumReviewHint.tsx` in FE/mandates/, Einbau in MandateListPage.tsx, MandateDetailPage.tsx und frontend/src/app/Router.tsx, Adresse in BE/web/internal/FrontendRoutes.java

**Checkpoint**: Erinnerung mit den Startwerten nutzbar.

## Phase 4: User Story 2 – Hinweis zurückstellen (P1)

**Goal**: „Überprüft, keine Änderung“ mit Vermerk und Nachweis.

**Independent Test**: An einem fälligen Mandat bestätigen; es verschwindet aus der Liste, Vermerk, Benutzer und Zeitpunkt stehen
im Änderungsprotokoll.

- [X] T019 [P] [US2] Test in BT/mandate/SumReviewIT.java: Eintrag mit altem und neuem Tag und Vermerk; neue Frist ab heute; Fehler aus contracts/api.md, dabei nichts gespeichert; Rückrollen, wenn das Protokoll scheitert; Tagesgrenze; Tag bleibt nach neuer Version, Änderung, Verwerfen und Kündigung (FR-007 bis FR-009, FR-013, SC-004)
- [X] T020 [P] [US2] Test: Vermerk nicht in Logs und Ereignissen in BT/security/MarkerValueLeakIT.java; gelöscht nach der Reduzierung in BT/retention/internal/run/ReduceIT.java; nur im Vollexport in BT/mandate/MandateExportIT.java und BT/export/FullExportIT.java (FR-014, FR-015, SC-006)
- [X] T021 [US2] `confirmSumReview`: Speicherschritt in BE/mandate/internal/MandateService.java, Prüfung in BE/mandate/internal/review/SumReviews.java, Endpunkt in BE/mandate/internal/review/web/SumReviewController.java (data-model.md: `mandates.sumsReviewedOn`, `change_log.sumsReviewNote`)
- [X] T022 [P] [US2] Test des Dialogs in FE/mandates/SumReviewHint.test.tsx: Pflichtfeld, Länge, Meldungen des Servers mit erhaltener Eingabe, Abbrechen, nichts im Browser-Speicher
- [X] T023 [US2] `SumReviewDialog.tsx` in FE/mandates/, Schaltfläche in SumReviewHint.tsx

**Checkpoint**: Beide Wege, einen Hinweis zu erledigen, stehen.

## Phase 5: User Story 3 – Hinweis bei veränderten Getreidepreisen (P2)

**Goal**: Grund „Erntewert“ aus den übernommenen Preisen.

**Independent Test**: Mit einem um 25 % höheren neuen Preisstand erscheint ein Mandat mit reinem Getreide-Erntewert, eines ohne
Erntewert nicht.

- [X] T024 [P] [US3] Test in BT/mandate/internal/review/HarvestDeviationTest.java: steigend, fallend, genau an der Schwelle, Anteil, Futterzukauf, fehlende Arten, Erntewert 0, ohne älteren oder neueren Preisstand (FR-003)
- [X] T025 [P] [US3] Test in BT/mandate/SumReviewIT.java: Grund in Liste, Zahl und Hinweis, mit offener Version aus der letzten abgeschlossenen; beide Gründe; nach dem Zurückstellen weg; kein Entschlüsseln unter der Schwelle
- [X] T026 [US3] `HarvestDeviation` und `PriceChange` in BE/mandate/internal/review/, Einbau in DueCheck.java
- [X] T027 [US3] Test, dann Texte zum Erntewert mit Quelle in FE/mandates/SumReviewListPage.test.tsx, SumReviewHint.test.tsx und sumReviewApi.ts (FR-016)

## Phase 6: User Story 4 – Frist und Schwellwert festlegen (P2)

**Goal**: Pflege der Regel durch den Administrator.

**Independent Test**: Frist auf 2 Jahre ändern; ein Mandat mit einer 2 Jahre alten Version wird fällig, und die Änderung steht im
Verlauf.

- [X] T028 [P] [US4] Test der Prüfung in BT/organisation/internal/SumReviewRulesValidationTest.java und der Endpunkte in BT/organisation/SumReviewRulesIT.java (Voreinstellung, Speichern, Verlauf, erneute Anmeldung, Version, Rollen); Rollen in BT/security/AuthorizationMatrixIT.java (FR-010)
- [X] T029 [US4] `SumReviewRulesInput` und `SumReviewRulesValidation` in BE/organisation/internal/, Speichern in OrganisationService.java, Ausgabe in web/OrganisationViews.java, Endpunkte in web/AdminOrganisationController.java (data-model.md: `organisation.periods`, `organisation.periods[].validFrom`, `organisation.periods[].years`, `organisation.periods[].yearsAfterReview`, `organisation.periods[].harvestDeviationPercent`)
- [X] T030 [P] [US4] Test der Seite in FE/admin/SumReviewRulesPage.test.tsx
- [X] T031 [US4] `SumReviewRulesPage.tsx`, organisationApi.ts, AdminNav.tsx und Bezeichnung im Verlauf (OrganisationPage.tsx) in FE/admin/, Router.tsx, Adresse in BE/web/internal/FrontendRoutes.java

## Phase 7: Polish & Cross-Cutting

- [X] T032 E2E us60 mit einem Ablauf je Story in frontend/e2e/us60-erinnerung-ueberpruefung.spec.ts, Testkonten e2e.133, e2e.134 und e2eadmin.29 (Anzahl in .github/workflows/ci.yml: 139 und 31); neue Seiten in frontend/e2e/support/valueStates.ts und frontend/e2e/us51-erscheinungsbild-verwaltung.spec.ts (SC-001 bis SC-003)
- [X] T033 [P] README der Module mandate, organisation, reference, audit und export in BE/; docs/data-retention.md, docs/operations/security-inventory.md, docs/release-notes.md; „Geändert durch 040“ in specs/001-mandatsverwaltung/ (spec.md, data-model.md), specs/014-erntewert-berechnung/spec.md und specs/028-mandatsliste-filtern/spec.md
- [X] T034 security-review.md mit Nachweis je Bedrohung (plan.md T-U1 bis T-U11) in specs/040-erinnerung-ueberpruefung/
- [X] T035 `./gradlew -p backend check`, `cd frontend && npm run check`, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py

## Dependencies

- T001 vor allen Aufgaben an der Oberfläche. Phase 2 vor US1.
- US2 und US3 bauen auf US1 auf (T013, T014) und sind voneinander unabhängig.
- US4 braucht nur T004.

## Parallel

- T003, T005, T007 und T008; T010 bis T012; T016 und T017; T024 und T025 mit T019 und T020 nacheinander, weil sie
  SumReviewIT.java teilen.

## Strategie

MVP ist US1 mit US2: Erinnern und Erledigen mit den Startwerten. US3 wirkt erst mit eingeschaltetem Abruf der Preise, US4 macht die
Startwerte änderbar. Ausgeliefert wird alles in einem Pull Request.

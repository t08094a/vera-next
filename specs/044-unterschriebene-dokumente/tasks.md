# Tasks: Unterschriebene Dokumente am Mandat ablegen

**Input**: Design documents from `/specs/044-unterschriebene-dokumente/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#60](https://github.com/t08094a/vera-next/issues/60)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt**: `MandateVersions`, Kündigung und Beitrag (#94).

## Phase 1: Setup

- [x] T001 Zugänge `e2e.141` und `e2e.142` in .github/workflows/ci.yml: `VERA_SEED_EXTRA_ACCOUNTS` bis 147, `VERA_SEED_EXTRA_ADMINS` bis 34 (gemeinsame Endwerte mit #94 und #78).
- [x] T002 Schnittstelle nach contracts/api.md in API (1.47.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.

## Phase 2: Foundational

**Zweck**: Alle Stories brauchen Arten, Regeln, Ablage und Dateiprüfung.

- [x] T003 [P] Test BT/mandate/internal/SignedDocumentRulesTest.java (FR-001 bis FR-003, FR-021, FR-037, FR-040): Pflichten je Art, jede Prüfregel aus data-model.md mit Grenzwerten, Fristen am archivierten Mandat, Dateiname, `toString` ohne Bezeichnung.
- [x] T004 BM/mandate/internal/{SignedDocument,SignedDocumentKind,SignedDocumentRules}.java nach data-model.md `SignedDocument.kind`, `SignedDocument.versionNumber`, `SignedDocument.label`, `SignedDocument.mediaType`, `SignedDocument.bytes`, bis T003 grün ist.
- [x] T005 Test BT/mandate/internal/UploadedFileCheckTest.java (FR-004, FR-005, T-U3), danach BM/mandate/internal/UploadedFileCheck.java aus MandateLetters.java herauslösen (research R4); BT/mandate/MandateLettersIT.java bleibt unverändert grün.
- [x] T006 Test BT/mandate/internal/SignedDocumentStoreIT.java (FR-031, T-U1, T-U10): Inhalt und Bezeichnung nur verschlüsselt, an die Kennung gebunden, Liste ohne Inhalt, Löschen je Art und je Mandat, neuer Schlüssel.
- [x] T007 BM/mandate/internal/SignedDocumentStore.java nach data-model.md `SignedDocument.content`, `SignedDocument.label`, Sammlung und Index in MandateIndexes.java, bis T006 grün ist.
- [x] T008 Test in BT/web/RequestSizeLimitFilterTest.java (FR-004, FR-035, T-U5, T-U6), danach `RestrictedMultipartResolver` statt `LegacyMultipartResolver` und die Grenze in BM/web/internal/RequestSizeLimitFilter.java, Kommentar in backend/src/main/resources/application.yaml (research R3).
- [x] T009 Test in BT/audit/DatabaseRoleIT.java, danach Rechte für `signed_documents` in deploy/mongodb/app-role.js und deploy/mongodb/retention-role.js.

**Checkpoint**: Dateien lassen sich prüfen, verschlüsselt ablegen und löschen.

## Phase 3: User Story 1 - Unterschriebenes Dokument ablegen (Priority: P1) 🎯 MVP

**Goal**: Dokumente mit Art und Version am Mandat ablegen und sehen.

**Independent Test**: Eine Version abschließen, zu jeder Art eine Datei ablegen, Liste prüfen.

- [x] T010 [US1] Test BT/mandate/SignedDocumentsIT.java (FR-001 bis FR-008, FR-010, FR-033 bis FR-037, SC-003, T-U1, T-U6, T-U8, T-U10, contracts/api.md): jede Art, alle Feldfehler und abgewiesenen Dateien ohne Speicherung, offene Version, unbekanntes Feld 400, fehlender Teil 400, Dateiname nirgends, Version des Mandats unverändert, Protokoll ohne Bezeichnung, 200 je Mandat, alles oder nichts, fremdes Mandat, Lesezugriff der Liste.
- [x] T011 [US1] Test BT/mandate/{SignedDocumentsIT,SignedDocumentKeyMaintenanceIT}.java (FR-007, FR-041, T-U7): zwei Ablagen zugleich, Ablegen gegen Löschung, gegen Schlüsselwechsel und gegen Speichern des Mandats.
- [x] T012 [US1] BM/mandate/internal/{SignedDocuments,MandateRepository}.java, BM/mandate/internal/web/{SignedDocumentController,SignedDocumentResponse}.java nach data-model.md „Prüfregeln“, Aktionen in BM/audit/ChangeAction.java, Nutzungsart in BM/shared/UsageKind.java und BM/web/internal/MongoUsageLimiter.java (FR-036), Antworten auf fehlende Teile in BM/web/internal/ProblemResponses.java, Felder in BM/mandate/internal/RetentionFields.java, bis T010 und T011 grün sind; Ergänzung in BT/web/UsageLimiterIT.java.
- [x] T013 [P] [US1] Test FS/features/mandates/SignedDocumentsSection.test.tsx und signedDocumentsApi.test.ts (FR-002, FR-003, FR-006, FR-008, FR-010, FR-060, contracts/ui.md): leere Liste, Einträge, Dialog mit Vorauswahl, ohne abgeschlossene Version, Bezeichnung nur bei Sonstiges, alle Meldungen, Eingaben bleiben, neutraler Dateiname.
- [x] T014 [US1] FS/features/mandates/{SignedDocumentsSection,SignedDocumentDialog}.tsx, `ScanField` in LetterField.tsx, signedDocumentsApi.ts, Einbindung in MandateDetailPage.tsx, bis T013 grün ist.

**Checkpoint**: Ablegen und Liste funktionieren.

## Phase 4: User Story 2 - Ansehen und herunterladen (Priority: P1)

**Goal**: Berechtigte sehen und laden ein Dokument.

**Independent Test**: PDF und Bild ansehen und herunterladen; als andere Vertrauensperson versuchen; Protokoll prüfen.

- [x] T015 [US2] Test in BT/mandate/SignedDocumentsIT.java (FR-011, FR-030, FR-032, FR-033, SC-002, T-U1, T-U4, T-U8): PDF unverändert, Bild ohne Metadaten, Anhang, Dateinamen, `no-store`, Protokoll vor Ausgabe, fremde und geratene Kennung; Ergänzung in BT/security/{AuthorizationMatrixIT,ForeignMandateAccessIT,MarkerValueLeakIT}.java (T-U2, T-U10).
- [x] T016 [US2] Lesen in SignedDocuments.java und SignedDocumentController.java, bis T015 grün ist.
- [x] T017 [US2] Test und Umsetzung von Vorschau und Download in FS/features/mandates/SignedDocumentsSection.tsx (FR-011, contracts/ui.md „Vorschau“).

**Checkpoint**: US1 und US2 sind nutzbar.

## Phase 5: User Story 3 - Falsch abgelegtes Dokument entfernen (Priority: P1)

**Goal**: Falsche Dokumente sofort löschen.

**Independent Test**: Ablegen und entfernen; Datei und Eintrag sind weg, das Protokoll nennt beides.

- [x] T018 [US3] Test in BT/mandate/SignedDocumentsIT.java (FR-020, FR-034, FR-036, T-U9): entfernen, zweimal entfernen 404, Dokument eines anderen Mandats, Protokoll.
- [x] T019 [US3] Entfernen in SignedDocuments.java und SignedDocumentController.java, bis T018 grün ist.
- [x] T020 [US3] Test und Umsetzung der Nachfrage in FS/features/mandates/SignedDocumentsSection.tsx (US3, contracts/ui.md „Dokument entfernen“), auch bei schon entferntem Dokument.

**Checkpoint**: Der Kreislauf am aktiven Mandat ist vollständig.

## Phase 6: User Story 5 - Aufbewahrung je Dokumentart (Priority: P1)

**Goal**: VERA löscht Dokumente nach ihrer Frist und mit dem Mandat.

**Independent Test**: Löschlauf für X+4 und X+11 mit allen Arten.

- [x] T021 [US5] Test BT/retention/internal/run/SignedDocumentRetentionIT.java und SignedDocumentKeyMaintenanceIT.java in BT/mandate (FR-031, FR-040, FR-041, SC-005, T-U11): Kürzung, Löschung, Löschsperre, Fehlanlage, Widerspruch, Schlüsselwechsel; Ergänzung in BT/export/ExportContentIT.java (FR-042) und RetentionFieldsTest.
- [x] T022 [US5] BM/mandate/internal/{MandateRetentionService,MandateService,KeyMaintenance}.java, bis T021 grün ist.

**Checkpoint**: Kein Dokument überdauert seine Frist.

## Phase 7: User Story 4 - An einem archivierten Mandat nachreichen (Priority: P2)

**Goal**: Nachreichen bis X+3, Entfernen 24 Stunden lang.

**Independent Test**: Am archivierten Mandat ablegen, innerhalb und nach 24 Stunden entfernen, nach Fristende ablegen.

- [x] T023 [US4] Test in BT/mandate/SignedDocumentsIT.java (FR-021, FR-035, T-U9): Bestätigung, 24 Stunden, früher Abgelegtes, Fristende, Sicherheitsereignis; danach Umsetzung in SignedDocuments.java.
- [x] T024 [US4] Test und Umsetzung der Hinweise in FS/features/mandates/{SignedDocumentsSection,SignedDocumentDialog}.tsx.

## Phase 8: Schnittstelle für #78

- [x] T025 Test BT/mandate/SignedDocumentsIT.java (FR-050, T-U12), danach BM/mandate/SignedCertificates.java und BM/mandate/internal/SignedCertificateReader.java.

## Phase 9: Abschluss

- [x] T026 E2E frontend/e2e/us64-unterschriebene-dokumente.spec.ts (SC-001, SC-004, SC-006, FR-060): ablegen, ansehen, herunterladen, entfernen, archiviertes Mandat, axe, 320 Bildpunkte; Leistungstest backend/src/performanceTest/java/de/vera/next/mandate/internal/SignedDocumentPerformanceTest.java.
- [x] T027 [P] docs/adr/0039-unterschriebene-dokumente.md, docs/adr/0031, docs/risk-acceptance.md (R-26 bis R-28, R-34), BM/mandate/README.md, BM/web/README.md (FR-043).
- [x] T028 [P] docs/release-notes.md, docs/data-retention.md, docs/operations/security-inventory.md, docs/operations/atlas-rolle-veraapp.md, specs/001-mandatsverwaltung/{spec.md,contracts/modules.md}, specs/004 (FR-002, FR-003) (FR-043).
- [x] T029 specs/044-unterschriebene-dokumente/security-review.md: Threat Model gegen Umsetzung prüfen.
- [x] T030 `./gradlew -p backend check`, `npm run check` in frontend, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py, us64 und berührte E2E-Tests lokal nach quickstart.md.

## Dependencies

- T001, T002 vor allem anderen. Phase 2 vor Phase 3 bis 8.
- US2, US3, US4 und US5 brauchen das Ablegen aus US1, untereinander sind sie unabhängig.
- In jeder Story: Tests vor Umsetzung, Server vor Oberfläche. T030 zuletzt.

## Parallel Example

- Phase 2: T003 neben T005. US1: T013 neben T010. Abschluss: T027 und T028.

## Implementation Strategy

US1 bis US3 und US5 bilden den nutzbaren Kern, US4 folgt. Ausgeliefert wird alles in einem PR.

## Phase 10: Convergence

- [x] T031 Test in BT/mandate/{SignedDocumentsIT,SignedDocumentKeyMaintenanceIT}.java: Ablegen gleichzeitig mit dem Speichern des Mandats und mit dem Schlüsselwechsel per T-U7, FR-007 (partial)
- [x] T032 Verweise auf Anforderungen und Aufgaben in Doku-Kommentaren berichtigen (SignedCertificates.java, SignedCertificateReader.java, Testklassen) per FR-050, Constitution V (partial)

## Phase 11: Befunde des Code-Reviews

- [x] T033 Gesamtgrenze 200 MB je Mandat, damit der Schlüsselwechsel in eine Transaktion passt: Test in BT/mandate/SignedDocumentsIT.java (`limits`) und SignedDocumentKeyChangePerformanceTest.java, Umsetzung in BM/mandate/internal/{SignedDocuments,SignedDocumentStore}.java (FR-004, FR-031)
- [x] T034 Bestätigung im Dialog nachholen, wenn das Mandat inzwischen archiviert wurde: Test in SignedDocumentsSection.test.tsx, Umsetzung in SignedDocumentDialog.tsx und signedDocumentsApi.ts (FR-021)
- [x] T035 Sicherheitsereignis auch, wenn erst die Transaktion die Archivierung bemerkt: Test `SignedDocumentsIT.archivedMeanwhile`, Umsetzung in SignedDocuments.java (FR-035)
- [x] T036 Nach dem Zusammenführen mit 045: aufgehobene Versionen bleiben wählbar und sind gekennzeichnet: Test `ZeroVersionRevocationIT.signedCertificateOfLiftedVersion` und SignedDocumentsSection.test.tsx, Umsetzung in MandateVersionStore.java, SignedDocuments.java, signedDocumentsApi.ts und SignedDocumentDialog.tsx (FR-003)
- [x] T037 SonarQube (PR #200): `SignedCertificateFile` vergleicht über den Inhalt und zeigt ihn nie als Text (java:S6218): Test SignedCertificateFileTest.java, Umsetzung in SignedCertificates.java

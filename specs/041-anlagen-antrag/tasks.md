# Tasks: Anlagen zum Antrag

**Input**: Design documents from `/specs/041-anlagen-antrag/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#72](https://github.com/t08094a/vera-next/issues/72)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt**: `InsuranceDocument`, `MandateVersions`, `CollectionCalculator` (#82, #83).

## Phase 1: Setup

- [x] T001 Zugänge `e2e.135`, `e2e.136` und `e2eadmin.30` in .github/workflows/ci.yml: `VERA_SEED_EXTRA_ACCOUNTS` bis 139, `VERA_SEED_EXTRA_ADMINS` bis 31 (gemeinsame Endwerte mit #82 und #83).
- [x] T002 Schnittstelle nach contracts/api.md in API (1.42.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.

## Phase 2: Foundational

**Zweck**: Alle Stories brauchen Arten, Prüfung, Fassungen und das PDF.

- [x] T003 [P] Test BT/annex/internal/AnnexTextValidationTest.java (FR-012, T-A5, T-A10): jede Prüfregel aus data-model.md mit Grenzwerten, Rand, `\r`, unsichtbare Zeichen.
- [x] T004 [P] Test BT/annex/internal/document/AnnexMarkupTest.java (FR-003, T-A5): Absatz, Überschrift, Aufzählung, Schreiblinie, wörtliche Zeilen.
- [x] T005 [P] Test BT/annex/internal/document/AnnexDocumentTest.java (FR-002 bis FR-007, T-A5, T-A6): A4, Titel, Angaben, Fuß auf jeder Seite, Unterschriften zusammen, Liste der Unterlagen, SEPA-Angaben, keine aktiven Inhalte, Angabe mit `# ` wörtlich.
- [x] T006 (FR-001) Modul BM/annex mit package-info, {AnnexKind,Annexes,AnnexSubject,DebitAccount,AnnexCreditor}.java, internal/{AnnexText,AnnexTextValidation}.java, internal/document/{AnnexMarkup,AnnexDocument}.java, bis T003 bis T005 grün sind.
- [x] T007 Test in BT/audit/DatabaseRoleIT.java (FR-011, FR-033, T-A4), danach Recht `appendOnly` für `annex_texts` in deploy/mongodb/app-role.js.

**Checkpoint**: Aus Text und Angaben entsteht ein PDF.

## Phase 3: User Story 1 - Texte der Anlagen pflegen (Priority: P1) 🎯 MVP

**Goal**: Administratoren veröffentlichen Fassungen.

**Independent Test**: Text eingeben, Probedokument ansehen, zweimal veröffentlichen, beide Fassungen ansehen.

- [x] T008 [US1] Test BT/annex/AnnexTextsIT.java (FR-010 bis FR-014, FR-031, FR-032, T-A2, T-A3, T-A11, T-A12, contracts/api.md): leerer Stand, Veröffentlichen, unveränderter Text, alte Fassung lesen, erneute Anmeldung, `STALE_VERSION` auch gleichzeitig, Feldfehler, unbekannte Felder und Arten 400, Grenze 50, Ereignis ohne Text, alles oder nichts, Probedokument; Ergänzung in BT/security/AuthorizationMatrixIT.java und BT/web/UsageLimiterIT.java.
- [x] T009 [US1] BM/annex/internal/{AnnexTextStore,AnnexTexts,AnnexSamples}.java, internal/web/AdminAnnexController.java nach data-model.md „Prüfregeln“ (`version`, `text`); `ANNEX_TEXT_PUBLISHED` in BM/audit/SecurityEventType.java, `ANNEX_TEXT_PUBLISH` in BM/shared/UsageKind.java und BM/web/internal/MongoUsageLimiter.java, bis T008 grün ist.
- [x] T010 [P] [US1] Test FS/features/admin/AnnexesPage.test.tsx (FR-010, FR-014, FR-015, FR-040, contracts/ui.md): Stand je Anlage, Formular, Probedokument, Veröffentlichen mit erneuter Anmeldung, alle Meldungen, Fassungen ansehen, ungespeicherte Eingabe.
- [x] T011 [US1] FS/features/admin/{AnnexesPage,AnnexTextForm}.tsx, annexesApi.ts, je ein Eintrag in FS/app/Router.tsx, AdminNav.tsx und BM/web/internal/FrontendRoutes.java, bis T010 grün ist.
- [x] T012 [US1] E2E frontend/e2e/us61-anlagen-zum-antrag.spec.ts, Teil Pflege (SC-005); Seite in us49 und us51 ergänzen.

**Checkpoint**: Fassungen lassen sich pflegen.

## Phase 4: User Story 2 - Anlagen zu einem Mandat ausgeben (Priority: P1)

**Goal**: Anlagen einzeln und in Profilen.

**Independent Test**: Eine Anlage einzeln und ein Profil mit Versicherungsschein, Inhalt und Anlagen ausgeben.

- [x] T013 [P] [US2] Test BT/mandate/internal/document/{OutputSequenceTest,OutputComposerTest}.java (FR-023, FR-026, SC-004): mehrere Quellen, Leerseiten vor Anlagen, fehlendes Dokument übersprungen, unveränderte Bytes bei nur gespeichertem Dokument und bei einer einzelnen Anlage.
- [x] T014 [US2] Test BT/mandate/VersionAnnexesIT.java (FR-020, FR-023 bis FR-026, FR-030, FR-032, SC-002, SC-003, T-A1, T-A7, T-A9, T-A11): Anlage einzeln und im Profil, Fassung zum Abschluss, Fassung 1 bei früherem Abschluss, Angaben aus der Version, `ANNEX_TEXT_MISSING`, genau ein Lesezugriff, fremdes Mandat, Dateinamen, unbekanntes Dokument 400; Ergänzung in ForeignMandateAccessIT und AuthorizationMatrixIT.
- [x] T015 [US2] BM/trustedperson/OutputDocument.java, BM/annex/internal/AnnexService.java, BM/mandate/internal/{VersionOutputs,OutputAnnexes}.java, BM/mandate/internal/document/{OutputSequence,OutputComposer}.java, BM/mandate/internal/web/VersionOutputController.java, bis T013 und T014 grün sind.
- [x] T016 [P] [US2] Test FS/features/mandates/OutputDialog.test.tsx und FS/features/settings/OutputProfilesSection.test.tsx (FR-022, FR-023, contracts/ui.md): Gruppen der Auswahl, einzelnes Dokument, Meldungen, neue Dokumente im Profil, Hinweis zu SEPA.
- [x] T017 [US2] FS/features/mandates/{OutputDialog,produceOutput,useOutput,versionsApi}, FS/features/settings/{outputProfilesApi,OutputProfileRows,OutputProfileForm}, bis T016 grün ist.
- [x] T018 [US2] E2E us61, Teil Ausgabe (SC-001, SC-005).

**Checkpoint**: US1 und US2 sind nutzbar.

## Phase 5: User Story 3 - SEPA-Lastschriftmandat ausgeben (Priority: P2)

**Goal**: Ausgefülltes Formular nur bei Einzugsermächtigung.

**Independent Test**: Dasselbe Profil für ein Mandat mit und eines ohne Einzugsermächtigung.

- [x] T019 [US3] Test BT/contribution/SepaMandateIT.java (FR-007, FR-021, FR-022, FR-024, T-A8): Angaben, heutige IBAN und heutige Fassung, entfällt im Profil, `NO_DIRECT_DEBIT`, `CREDITOR_MISSING`.
- [x] T020 [US3] BM/contribution/internal/CreditorDirectory.java, `directDebitMandate` in AnnexService, SEPA in OutputAnnexes, bis T019 grün ist.
- [x] T021 [US3] E2E us61, Teil SEPA.

**Checkpoint**: Alle Stories sind nutzbar.

## Phase 6: Abschluss

- [x] T022 [P] docs/adr/0036-anlagen-zum-antrag.md; README in BM/annex, BM/mandate, BM/trustedperson, BM/contribution; specs/036 (Klärungen bestätigt, FR-006 verweist auf 041).
- [x] T023 [P] docs/release-notes.md, docs/data-retention.md, docs/operations/security-inventory.md, docs/operations/atlas-rolle-veraapp.md (FR-033).
- [x] T024 specs/041-anlagen-antrag/security-review.md: Threat Model gegen Umsetzung prüfen.
- [x] T025 `./gradlew -p backend check`, `npm run check` in frontend, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py, us61 und berührte E2E-Tests lokal nach quickstart.md.

## Dependencies

- T001, T002 vor allem anderen. Phase 2 vor Phase 3 bis 5.
- US2 braucht Fassungen aus US1 (Tests legen sie über die Schnittstelle an). US3 braucht US2.
- In jeder Story: Tests vor Umsetzung, Server vor Oberfläche. T025 zuletzt.

## Parallel Example

- Phase 2: T003 bis T005. US1: T010 neben T008. US2: T013 und T016. Abschluss: T022 und T023.

## Implementation Strategy

US1 und US2 bilden zusammen den nutzbaren Kern, US3 folgt. Ausgeliefert wird alles in einem PR.

# Tasks: Informationsblatt im EU-Layout

**Input**: Design documents from `/specs/043-informationsblatt-eu/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt**: `mandate`.

## Phase 1: Setup

- [X] T001 Zugänge `e2e.140` und `e2eadmin.32` in .github/workflows/ci.yml (`VERA_SEED_EXTRA_ACCOUNTS` bis 140, `VERA_SEED_EXTRA_ADMINS` bis 32).
- [X] T002 Schnittstelle nach contracts/api.md in API (1.44.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.
- [X] T003 [P] Zeichen und Bildzeichen als SVG mit Herkunft und Lizenz in backend/src/main/resources/annex/icons (FR-004, FR-005, research R5).

## Phase 2: Foundational

**Zweck**: Inhalt, Prüfung und Satz des Blattes brauchen alle Stories.

- [X] T004 [P] Test BT/annex/internal/ProductSheetValidationTest.java (FR-010 bis FR-012, T-S3, T-S4): jede Prüfregel aus data-model.md mit Grenzwerten.
- [X] T005 [P] Test BT/annex/internal/document/AnnexMarkupTest.java ergänzen (FR-011): `+ ` nur in Blättern, keine Schreiblinie in Blättern.
- [X] T006 [P] Test BT/annex/internal/document/SheetDocumentTest.java (FR-001 bis FR-008, SC-002, SC-004, T-S3, T-S5, Edge Cases): Reihenfolge, Spalten, Farben der Zeichen, Zusatzleistung neutral, x-Höhe, Fuß, Nummer, Logo, lange Wörter, Umbruch, Überschrift nie allein, zwei Seiten bei einem Text in der Länge des Entwurfs, keine aktiven Inhalte.
- [X] T007 BM/annex/internal/document/{SheetField,ProductSheet,SheetSign,SheetContent,SvgForms,SheetDocument}.java, AnnexMarkup.java, BM/annex/internal/{AnnexBody,ProductSheetValidation}.java nach data-model.md: `sheet.company`, `sheet.status`, `sheet.product`, `sheet.notice`, `sheet.type`, `sheet.insured`, `sheet.notInsured`, `sheet.restrictions`, `sheet.area`, `sheet.obligations`, `sheet.payment`, `sheet.term`, `sheet.cancellation`, bis T004 bis T006 grün sind.

**Checkpoint**: Aus den Feldern entsteht das Blatt als PDF.

## Phase 3: User Story 1 - Blatt pflegen (Priority: P1) 🎯 MVP

**Goal**: Administratoren veröffentlichen Fassungen im EU-Layout.

**Independent Test**: Alle Felder ausfüllen, Probedokument ansehen, zweimal veröffentlichen.

- [X] T008 [US1] Test BT/annex/ProductSheetIT.java (FR-012 bis FR-015, T-S1, T-S2, T-S4, T-S6, T-S7): Veröffentlichen und Lesen, unverändert, Text abgewiesen, Blatt bei anderer Anlage abgewiesen, unbekanntes Feld 400, vier Seiten abgewiesen und als Probedokument erlaubt, Ereignis und Log ohne Inhalt, alte Textfassung lesbar; BT/annex/AnnexTextsIT.java anpassen.
- [X] T009 [US1] BM/annex/internal/{AnnexText,AnnexTextStore,AnnexTexts,AnnexSamples}.java, internal/web/AdminAnnexController.java nach data-model.md (`annex_texts.sheet`), bis T008 grün ist.
- [X] T010 [P] [US1] Test FS/features/admin/ProductSheetForm.test.tsx (FR-010 bis FR-013, FR-040, contracts/ui.md): Felder und Hinweise, Fehler am Feld und am Blatt, Probedokument, Veröffentlichen, Hinweis auf Textfassung, Fassung ansehen, ungespeicherte Eingabe.
- [X] T011 [US1] FS/features/admin/{ProductSheetForm,AnnexFormFrame,AnnexTextForm,AnnexesPage}.tsx, productSheet.ts, annexesApi.ts, bis T010 grün ist; Meldungen in specs/041-anlagen-antrag/contracts/ui.md angleichen.
- [X] T012 [US1] E2E frontend/e2e/us63-informationsblatt.spec.ts, Teil Pflege (FR-040, SC-003, SC-005).

**Checkpoint**: Blätter lassen sich pflegen.

## Phase 4: User Story 2 - Blatt ausgeben (Priority: P1)

**Goal**: Das Blatt erscheint zu einer Version, einzeln und in Profilen.

**Independent Test**: Blatt veröffentlichen, Version abschließen, einzeln ausgeben.

- [X] T013 [US2] Test BT/mandate/VersionAnnexesIT.java ergänzen (FR-007, FR-013, FR-021, FR-030): Blatt zur Version ohne Angaben zum Mitglied, frühere Version mit Textfassung, Titel in der Empfangsbestätigung.
- [X] T014 [US2] BM/annex/internal/AnnexService.java, bis T013 grün ist.
- [X] T015 [US2] E2E us63, Teil Ausgabe.

## Phase 5: User Story 3 - Zulassungsnummer eintragen (Priority: P2)

**Goal**: Die Nummer steht im Kopf, sobald sie bekannt ist.

**Independent Test**: Nummer speichern, Probedokument ansehen, Nummer entfernen.

- [X] T016 [US3] Test BT/organisation/LicenceNumberIT.java (FR-020 bis FR-022, T-S1, T-S2, T-S3, T-S7) und BT/security/AuthorizationMatrixIT.java: Stand ohne Nummer, speichern, entfernen, unverändert, erneute Anmeldung, `STALE_VERSION`, ungültige Zeichen, Länge, Verlauf, Ereignis ohne Wert; Nummer im Probedokument in ProductSheetIT.
- [X] T017 [US3] BM/organisation/InsurerLicence.java, internal/{LicenceNumberService,OrganisationCollections}.java, internal/web/{LicenceNumberController,ReauthenticationAdvice}.java nach data-model.md (`licence.number`, `licence.version`), bis T016 grün ist.
- [X] T018 [P] [US3] Test FS/features/admin/LicenceSection.test.tsx (FR-020, FR-040, contracts/ui.md), danach LicenceSection.tsx, organisationApi.ts, OrganisationPage.tsx.
- [X] T019 [US3] E2E us63, Teil Zulassungsnummer (FR-020, FR-021, FR-040).

**Checkpoint**: Alle Stories sind nutzbar.

## Phase 6: Abschluss

- [X] T020 [P] docs/adr/0038-informationsblatt-im-eu-layout.md; README in BM/annex und BM/organisation; Verweis in docs/adr/0036-anlagen-zum-antrag.md und specs/041-anlagen-antrag/spec.md (Annahme zum EU-Format).
- [X] T021 [P] docs/release-notes.md, docs/data-retention.md, docs/operations/security-inventory.md.
- [X] T022 specs/043-informationsblatt-eu/security-review.md: Threat Model gegen Umsetzung prüfen; keine Vereinstexte im Repository (FR-015).
- [X] T023 Abgleich mit Art. 1 bis 7 der VO (SC-001) und Sichtprüfung des Drucks mit dem Entwurf des Vereins, der nicht in das Repository kommt (SC-002).
- [X] T024 `./gradlew -p backend check`, `npm run check` in frontend, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py, us63 und berührte E2E-Tests nach quickstart.md.

## Phase 7: Rückmeldung aus dem Review (PR 197)

**Goal**: Der Kopf nennt die Aufsichtsbehörde.

- [X] T025 Tests BT/annex/internal/ProductSheetValidationTest.java, BT/annex/internal/document/SheetDocumentTest.java und FS/features/admin/ProductSheetForm.test.tsx um das Pflichtfeld „Aufsichtsbehörde“ ergänzen (FR-003, FR-010, FR-012).
- [X] T026 Feld `sheet.authority` nach data-model.md in SheetField.java, SheetDocument.java, API, productSheet.ts, bis T025 grün ist; Dokumentation angleichen.
- [X] T027 Entwurf des Vereins erneut setzen, zwei Seiten (SC-002); us63 und Prüfungen nach T024.

## Dependencies & Execution Order

- Setup → Foundational → US1 → US2; US3 hängt nur von Foundational ab.
- Parallel: T004, T005, T006; T010 neben T008 und T009; T018 neben T016 und T017; T020 und T021.

## Implementation Strategy

MVP ist US1 mit US2: Ein Blatt ohne Zulassungsnummer erfüllt die VO, solange der Verein keine kennt. US3 folgt im selben PR.

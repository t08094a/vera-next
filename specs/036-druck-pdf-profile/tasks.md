# Tasks: Druck- und PDF-Profile

**Input**: Design documents from `/specs/036-druck-pdf-profile/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#71](https://github.com/t08094a/vera-next/issues/71)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt**: `VersionController`, `Router`, `AdminNav`, `PositionForm`, `AccountContacts`, `DetailsKeyMaintenance` (#173, #175).

## Phase 1: Setup

- [x] T001 Zugänge `e2e.127` und `e2e.128` in .github/workflows/ci.yml: `VERA_SEED_EXTRA_ACCOUNTS` bis 131, `VERA_SEED_EXTRA_ADMINS` bis 28 (gemeinsame Endwerte mit #89 und #67).
- [x] T002 Schnittstelle nach contracts/api.md in API (1.37.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.

## Phase 2: Foundational (Profile lesen)

**Zweck**: Druck (US1), PDF (US2) und Pflege (US3) brauchen die Profile.

- [x] T003 [P] Test BT/trustedperson/internal/PredefinedProfilesTest.java (FR-002): Namen, Reihenfolge, Abfolge, ohne Leerseiten.
- [x] T004 [P] Test BT/trustedperson/OutputProfilesIT.java (FR-005, FR-030, contracts/api.md): `GET` ohne gespeicherte Profile liefert Stand 0 und die vorgegebenen; ohne Rolle 403, ohne Anmeldung 401; der Port `require` liefert ein vorgegebenes Profil und meldet `PROFILE_NOT_AVAILABLE` für unbekannte Kennungen und Kennungen der anderen Liste.
- [x] T005 (FR-001, FR-006: getrennte Listen; Dokumente als Aufzählung, gespeichert mit Namen, damit weitere hinzukommen können) Port und Werte in BM/trustedperson/{OutputProfiles,OutputProfile,OutputPart,OutputDocument,OutputKind}.java; BM/trustedperson/internal/{OutputProfileSettings,PredefinedProfiles,OutputProfilesStore,OutputProfilesService}.java; `GET` in BM/trustedperson/internal/web/OutputProfilesController.java, bis T003 und T004 grün sind.
- [x] T006 Test in BT/audit/DatabaseRoleIT.java und BT/security/AuthorizationMatrixIT.java (FR-030, T-P2), danach Recht `noRemove` für `trusted_person_output_profiles` in deploy/mongodb/app-role.js.

**Checkpoint**: Vorgegebene Profile sind abrufbar.

## Phase 3: User Story 1 - Versicherungsschein nach Profil drucken (Priority: P1) 🎯 MVP

**Goal**: Drucken fragt nach dem Druckprofil, und der Ausdruck enthält Abfolge und Anzahl.

**Independent Test**: Version abschließen, „Drucken …“ wählen: „Gesamtausdruck“ ist gewählt, der Ausdruck hat drei
Versicherungsscheine und zwei Inhalte.

- [x] T007 [P] [US1] Test BT/mandate/internal/document/OutputSequenceTest.java (FR-010, FR-012, SC-002): Abfolge und Anzahl ohne Leerseiten, Erkennen der unveränderten Folge 1 bis n.
- [x] T008 [P] [US1] Test BT/mandate/internal/document/OutputComposerTest.java (FR-010, FR-012, FR-013, SC-003, SC-004, T-P4, T-P6): Text und Maße jeder Seite wie im Original, unveränderte Bytes, keine aktiven Inhalte, Größe und Dauer mit 20 Exemplaren.
- [x] T009 [US1] Test BT/mandate/VersionOutputIT.java (FR-013, FR-031, SC-005, T-P1, T-P3): Ausgabe nach Profil, Kopfzeilen, genau ein Lesezugriff, kein Lesezugriff bei `PROFILE_NOT_AVAILABLE`, beschädigtes Dokument, unbekannte Version, eingeschränktes Mandat, falsche Parameter; Ergänzung in BT/security/ForeignMandateAccessIT.java und BT/security/AuthorizationMatrixIT.java.
- [x] T010 [US1] BM/mandate/internal/document/{OutputSequence,OutputComposer}.java, Konstante für die Seite des Versicherungsscheins in BM/mandate/internal/document/InsuranceDocument.java, BM/mandate/internal/web/VersionOutputController.java, bis T007 bis T009 grün sind.
- [x] T011 [P] [US1] Test FS/features/mandates/OutputDialog.test.tsx und FS/features/mandates/DocumentDownload.test.tsx (FR-005, FR-020 bis FR-022, FR-041, contracts/ui.md): Vorauswahl, Zusammenstellung, Wahl gilt einmal, Fortschritt, Abbruch, Meldungen, doppeltes Antippen.
- [x] T012 [US1] FS/features/settings/outputProfilesApi.ts (Abruf und Text der Zusammenstellung), FS/features/mandates/OutputDialog.tsx und „Drucken …“ in FS/features/mandates/DocumentDownload.tsx, bis T011 für Druck grün ist.
- [x] T013 [US1] Test in FS/shared/preview/DocumentPreview.test.tsx, danach eigene Aktionen in FS/shared/preview/{previewRequest,DocumentPreview} (FR-020, FR-023): Die Vorschau des Versicherungsscheins öffnet den Dialog, andere Vorschauen drucken wie bisher.
- [x] T014 [US1] E2E frontend/e2e/us56-druck-pdf-profile.spec.ts, Teil Druck (SC-001, SC-006); frontend/e2e/us52-vorschau-versicherungsschein.spec.ts und weitere betroffene Abläufe an den Dialog anpassen.

**Checkpoint**: US1 ist mit den vorgegebenen Profilen nutzbar.

## Phase 4: User Story 2 - PDF nach Profil herunterladen (Priority: P1)

**Goal**: Herunterladen fragt nach dem PDF-Profil.

**Independent Test**: Mit dem Standardprofil ist die Datei Byte für Byte die gespeicherte.

- [x] T015 [US2] Test in BT/mandate/VersionOutputIT.java (FR-012, SC-003): Standardprofil liefert die gespeicherten Bytes; ein Druckprofil ist unter `kind=PDF` nicht verfügbar.
- [x] T016 [US2] Test und Umsetzung „Herunterladen“ in FS/features/mandates/OutputDialog.tsx und DocumentDownload.tsx samt Vorschau (FR-020): nur PDF-Profile, Dateiname, Schließen nach Erfolg.
- [x] T017 [US2] E2E frontend/e2e/us56-druck-pdf-profile.spec.ts, Teil PDF.

**Checkpoint**: US1 und US2 sind nutzbar.

## Phase 5: User Story 3 - Eigene Profile pflegen (Priority: P2)

**Goal**: Eigene Profile anlegen, ändern, kopieren, löschen und als Favorit bzw. Standard setzen.

**Independent Test**: Eigenes Profil anlegen, zum Favoriten machen, beim Drucken vorfinden, löschen.

- [x] T018 [P] [US3] Test BT/trustedperson/internal/OutputProfilesValidationTest.java (FR-004, FR-032, T-P4, T-P7): jede Regel aus data-model.md „Prüfregeln“ mit Grenzwerten.
- [x] T019 [P] [US3] Test in BT/trustedperson/OutputProfilesIT.java (FR-003 bis FR-005, FR-030, FR-032 bis FR-034, T-P2, T-P5, T-P7): Speichern und Lesen, zwei Personen getrennt, `STALE_VERSION`, 429 ab dem 61. Speichern, unbekannte Felder 400, Name nicht im Log.
- [x] T020 [US3] BM/trustedperson/internal/{OutputProfilesInput,OutputProfilesValidation}.java nach data-model.md „Prüfregeln“ (`version`, `print`, `pdf`, `<liste>.favouriteId`, `<liste>.blankPages`, `<liste>.own`, `<liste>.own[i].id`, `.name`, `.parts`, `.parts[j].document`, `.parts[j].copies`), Speichern in OutputProfilesService, OutputProfilesStore und `PUT` im Controller; `OUTPUT_PROFILES_SAVE` in BM/shared/UsageKind.java und BM/web/internal/MongoUsageLimiter.java, bis T018 und T019 grün sind.
- [x] T021 [P] [US3] Test FS/features/settings/OutputProfilesSection.test.tsx (FR-003 bis FR-005, FR-034, FR-041, T-P8, contracts/ui.md): Listen getrennt, anlegen, bearbeiten, Reihenfolge, kopieren, Favorit, löschen mit Rückfrage, Feldfehler, Meldungen.
- [x] T022 [US3] FS/features/settings/{OutputProfilesSection,OutputProfileForm}.tsx, outputProfilesApi.ts und Einbau in SettingsPage.tsx, bis T021 grün ist.
- [x] T023 [US3] E2E frontend/e2e/us56-druck-pdf-profile.spec.ts, Teil Einstellungen: axe, Tastatur, 320 Bildpunkte (SC-006).

**Checkpoint**: US3 ist nutzbar.

## Phase 6: User Story 4 - Leerseiten für beidseitigen Druck (Priority: P2)

**Goal**: Jedes Exemplar beginnt auf einer Vorderseite.

**Independent Test**: Leerseiten bei „Gesamtausdruck“ einschalten; die Seitenfolge entspricht dem Beispiel in data-model.md.

- [x] T024 [US4] Test in BT/mandate/internal/document/{OutputSequenceTest,OutputComposerTest}.java (FR-011, SC-002): Versicherungsschein mit 1 bis 3 und Inhalt mit 1 bis 4 Seiten, keine Leerseite nach dem letzten Exemplar, Leerseite A4 und leer; danach Umsetzung in OutputSequence und OutputComposer.
- [x] T025 [US4] Test in BT/trustedperson/OutputProfilesIT.java und BT/mandate/VersionOutputIT.java (FR-003, FR-011): Leerseiten am vorgegebenen Profil speichern und in Druck und PDF anwenden.
- [x] T026 [US4] Test und Umsetzung des Hinweises zum beidseitigen Druck in FS/features/mandates/OutputDialog.tsx (FR-022) und der Leerseiten in FS/features/settings/OutputProfileForm.tsx; E2E in us56.

**Checkpoint**: Alle Stories sind nutzbar.

## Phase 7: Abschluss

- [x] T027 [P] docs/adr/0033-druck-und-pdf-profile.md; BM/trustedperson/README.md und BM/mandate/README.md; specs/021 FR-013; specs/032 FR-010, FR-011, FR-013 (FR-040).
- [x] T028 [P] docs/release-notes.md, docs/data-retention.md, docs/operations/security-inventory.md, docs/operations/atlas-rolle-veraapp.md (FR-035, FR-040).
- [x] T029 `./gradlew -p backend check`, `npm run check` in frontend, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py, us56 und angepasste E2E-Tests lokal nach quickstart.md.

## Dependencies

- T001, T002 vor allem anderen. Phase 2 vor Phase 3 bis 6.
- US1 vor US2 (derselbe Dialog und derselbe Endpunkt). US3 braucht nur Phase 2. US4 braucht US1 und das Speichern aus US3.
- In jeder Story: Tests vor Umsetzung, Server vor Oberfläche. T029 zuletzt.

## Parallel Example

- Phase 2: T003 und T004. US1: T007, T008 und T011. US3: T018, T019 und T021. Abschluss: T027 und T028.

## Implementation Strategy

MVP ist US1 mit den vorgegebenen Profilen. Danach US2, US3 und US4 einzeln prüfbar. Ausgeliefert wird alles in einem PR.

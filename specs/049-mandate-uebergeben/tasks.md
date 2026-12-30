# Tasks: Mandate an eine andere Vertrauensperson übergeben

**Input**: Design documents from `/specs/049-mandate-uebergeben/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#75](https://github.com/t08094a/vera-next/issues/75)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt**: Dokumente (#73) und Positionen (#90).

## Phase 1: Setup

- [X] T001 Zugänge `e2e.152` bis `e2e.155` und `e2eadmin.37` in .github/workflows/ci.yml: `VERA_SEED_EXTRA_ACCOUNTS` bis 155, `VERA_SEED_EXTRA_ADMINS` bis 37 (gemeinsame Endwerte mit #73 und #90).
- [X] T002 Schnittstelle nach contracts/api.md in API (1.51.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.

## Phase 2: Foundational

**Zweck**: Rechte, Sammlung, Ereignisse, Grenzen und Kontenverzeichnis, auf denen alle Stories stehen.

- [X] T003 Test in BT/audit/DatabaseRoleIT.java (data-model.md „Sammlung `mandate_transfers`“), danach Rechte in deploy/mongodb/app-role.js.
- [X] T004 Test in BT/security/{AuthorizationMatrixIT,HttpSurfaceIT}.java (alle Pfade aus contracts/api.md je Rolle, Seiten erreichbar) und BT/retention/RestoreIT.java, danach Regel für `/api/absence-transfers/**` und Seiten in BM/identity/internal/SecurityConfiguration.java und BM/web/internal/FrontendRoutes.java, Pfad in BM/retention/internal/web/RestoreFilter.java (FR-013, FR-014, T-H1, T-H14).
- [X] T005 [P] `MANDATE_TRANSFERS_READ`, `MANDATE_TRANSFER_CHANGED` in BM/audit/SecurityEventType.java mit BT/audit/SecurityEventLogIT.java; `TRANSFERRED` in BM/audit/ChangeAction.java und BM/export/internal/ExportFormat.java mit dessen Test; Felder des Eintrags in BM/mandate/internal/RetentionFields.java (data-model.md „Änderungsprotokoll“); `TRANSFER_CHANGE`, `TRANSFER_READ` in BM/shared/UsageKind.java und BM/web/internal/MongoUsageLimiter.java mit BT/web/UsageLimiterIT.java (FR-018, FR-020, FR-021).
- [X] T006 [P] Test BT/identity/AccountDirectoryIT.java: wählbare und gesperrte Vertrauenspersonen, Drosselung nach Fehlversuchen zählt nicht als Sperre; danach BM/identity/AccountDirectory.java und BM/identity/internal/MongoAccountDirectory.java (FR-002, FR-013, research R6, R7).

**Checkpoint**: Rechte und Grundlagen stehen.

## Phase 3: User Story 1 - Mandate anbieten und annehmen (Priority: P1) 🎯 MVP

**Goal**: Eine Vertrauensperson bietet Mandate an, eine andere nimmt sie an und ist danach allein zuständig.

**Independent Test**: Zwei von drei Mandaten anbieten und annehmen; Zugriff beider Personen vergleichen.

- [X] T007 [US1] Test BT/mandate/TransferIT.java, Teil Anbieten (FR-001 bis FR-003, FR-005, FR-006, FR-012, FR-020 bis FR-022, SC-006, T-H1 bis T-H3, T-H6, T-H10, T-H11): Auswahl, Empfänger, erneute Anmeldung, Eingaberegeln, fremde Mandate, zweimal angeboten (auch gleichzeitig), Angebot ohne Inhalte, Protokoll vor Ausgabe.
- [X] T008 [US1] BM/mandate/TransferReason.java, BM/mandate/internal/transfer/{Transfer,TransferStatus,Obstacle,TransferStore,TransferPeople,TransferViews,MandateTransfers}.java nach data-model.md `mandate_transfers._id`, `.from`, `.to`, `.offeredBy`, `.byStaff`, `.reason`, `.mandates`, `.status`, `.offeredAt`, `.decidedAt`, `.decidedBy`, `.keptBack` und `.expiresAt`, BM/mandate/internal/TransferableMandates.java, Indizes in BM/mandate/internal/MandateIndexes.java, BM/mandate/internal/transfer/web/MandateTransferController.java, bis T007 grün ist.
- [X] T009 [US1] Test BT/mandate/TransferIT.java, Teil Annehmen (FR-007 bis FR-010, FR-018, SC-003, SC-004, T-H5, T-H10): Zuständigkeit, Nummer und Inhalt unverändert, archivierte und gekündigte, Eintrag je Mandat, Export, Abbruch ohne Wirkung; und BT/mandate/TransferAccessIT.java (FR-010, SC-002, T-H4): Lesen und Ändern aller Pfade am Mandat durch die bisherige und die neue Person, offenes Formular, Rückfrage der Geschäftsstelle.
- [X] T010 [US1] BM/mandate/internal/transfer/TransferAcceptance.java, bedingte Änderung in BM/mandate/internal/MandateRepository.java (data-model.md `mandates.ownerId`), Dokumentation von `ownerId` in BM/mandate/internal/MandateDocument.java, bis T009 grün ist.
- [X] T011 [P] [US1] Test BT/mandate/TransferLoadIT.java (SC-005, T-H13): 1.000 Mandate in höchstens 10 s.
- [X] T012 [P] [US1] Tests FS/features/transfers/{TransfersPage,TransferFormPage,TransferNotice}.test.tsx, FS/features/mandates/{MandateListPage,MandateDetailPage}.test.tsx, FS/app/Router.test.tsx (contracts/ui.md): Hinweis, Auswahl, alle wählen, Vorwahl ohne Adresse, erneute Anmeldung, Annehmen, Fehlertexte.
- [X] T013 [US1] FS/features/transfers/{TransfersPage,TransferFormPage,TransferForm,TransferNotice}.tsx, transferApi.ts, transferTexts.ts, Verweise in FS/features/mandates/{MandateListPage,MandateDetailPage}.tsx, Seiten in FS/app/Router.tsx, bis T012 grün ist.

**Checkpoint**: Mandate wechseln die Vertrauensperson.

## Phase 4: User Story 2 - Ungeklärte Mandate zurückhalten (Priority: P1)

**Goal**: Offene Versionen und Entwürfe halten ein Mandat zurück, beim Anbieten und bei der Annahme.

**Independent Test**: Offene Version, Entwurf und ein drittes Mandat; nur das dritte lässt sich anbieten.

- [X] T014 [US2] Test BT/mandate/TransferIT.java, Teil Hinderungsgründe (FR-004, FR-009, data-model.md „Hinderungsgründe“): Auswahl nennt sie, Anbieten 409, nach dem Angebot geöffnete Version oder gespeicherter Entwurf, gelöschtes und eingeschränktes Mandat, keines übertragbar; danach Einteilung in BM/mandate/internal/transfer/TransferAcceptance.java und Abfrage in BM/mandate/internal/draft/DraftStore.java.
- [X] T015 [US2] Gesperrte Zeilen mit Grund und Verweis, Zahl der zurückgehaltenen und nicht übergegangene Nummern in FS/features/transfers/{TransferForm,TransfersPage}.tsx, zuerst mit Tests.

## Phase 5: User Story 3 - Angebot ablehnen oder zurückziehen (Priority: P1)

**Goal**: Ein falsches Angebot verschwindet, die Mandate bleiben frei.

**Independent Test**: Ablehnen, zurückziehen, neu anbieten.

- [X] T016 [US3] Test BT/mandate/TransferIT.java, Teil Entscheiden (FR-011, T-H1, T-H5, data-model.md „Übergänge“): Ablehnen, Zurückziehen, falsche Person 404, schon entschieden 409, gleichzeitig Annehmen und Zurückziehen, danach neu anbieten, Ablauf nach 731 Tagen (FR-023); danach BM/mandate/internal/transfer/MandateTransfers.java.
- [X] T017 [US3] Ablehnen, Zurückziehen und abgeschlossene Übergaben in FS/features/transfers/TransfersPage.tsx, zuerst mit Tests.

**Checkpoint**: Der Weg zwischen zwei Vertrauenspersonen ist vollständig.

## Phase 6: User Story 4 - Mandate einer ausgefallenen Vertrauensperson übergeben (Priority: P2)

**Goal**: Geschäftsführer und Administrator übergeben die Mandate eines gesperrten Kontos.

**Independent Test**: Konto sperren, als jede der beiden Rollen ein Mandat übergeben.

- [X] T018 [US4] Test BT/mandate/AbsenceTransferIT.java (FR-013 bis FR-017, T-H7 bis T-H9): je Rolle, Namen nur für den Geschäftsführer, Schreibkraft und Vertrauensperson abgewiesen, nicht gesperrt, gedrosselt, nicht an sich selbst, offene Version geht mit, Entwürfe gelöscht, vor der Annahme entsperrt, eigenes Angebot der ausgefallenen Person zurückziehen, Stand danach sichtbar.
- [X] T019 [US4] BM/mandate/internal/transfer/{TransferStaff,AbsenceTransfers}.java, BM/mandate/internal/transfer/web/AbsenceTransferController.java, bis T018 grün ist.
- [X] T020 [US4] Tests, danach FS/features/transfers/AbsenceTransfersPage.tsx, Menü in FS/app/Layout.tsx und FS/features/admin/AdminNav.tsx, Seiten in FS/app/Router.tsx (contracts/ui.md „Mandate bei Ausfall übergeben“).

## Phase 7: User Story 5 - Die Geschäftsstelle erfährt von der Übergabe (Priority: P2)

**Goal**: Eine Meldung je angenommener Übergabe.

**Independent Test**: Drei Mandate annehmen; eine Meldung mit drei Nummern, erledigen.

- [X] T021 [US5] Test BT/office/OfficeTransferIT.java (FR-019, SC-003): eine Meldung je Annahme, keine sonst, Abbruch in beiden Richtungen, Liste, Öffnen, Erledigen, Rückfrage und Versicherungsschein abgewiesen, Ereignisse nennen die Mandate, Rückfragen älterer Meldungen gehen an die neue Person.
- [X] T022 [US5] BM/mandate/MandatesTransferred.java, Veröffentlichung in TransferAcceptance, BM/office/internal/{Notice,NoticeKind,NoticeRecorder,NoticeViews,NoticeView,OfficeNotices}.java nach data-model.md `office_notices.mandateId` und `office_notices.transfer`, bis T021 grün ist.
- [X] T023 [US5] Tests, danach FS/features/office/{NoticeListPage,NoticePage}.tsx und noticeTexts.ts (contracts/ui.md „Meldung ‚Übergabe‘“).

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T024 E2E frontend/e2e/us69-mandate-uebergeben.spec.ts mit `e2e.152` bis `e2e.155` und `e2eadmin.37`: alle Stories, axe, 320 Bildpunkte, keine Mandatsdaten in Adresse und Speicher (FR-022, SC-001 mit den Schritten aus quickstart.md, T-H12).
- [X] T025 [P] Markerwerte für Übergaben in BT/security/MarkerValueLeakIT.java (FR-022, T-H12).
- [X] T026 [P] docs/adr/0044-mandate-uebergeben.md; Verweise in specs/001-mandatsverwaltung/spec.md (FR-012) und specs/003 (FR-003); README von BM/mandate, BM/identity und BM/office.
- [X] T027 [P] docs/release-notes.md, docs/data-retention.md, docs/operations/{atlas-rolle-veraapp,security-inventory}.md.
- [X] T028 docs/risk-acceptance.md: R-39 neu, R-26 und R-28 neu bewertet, ADR 0031 ergänzt; Stand nach Jochens Entscheidung.
- [X] T029 security-review.md: Prüfung gegen T-H1 bis T-H14 und ASVS.
- [ ] T030 `./gradlew -p backend check`, `npm run check`, Abdeckung neuer Zeilen mindestens 80 %, quickstart.md.

## Dependencies & Execution Order

- Phase 1 und 2 zuerst. US1 trägt US2 bis US5; diese sind danach voneinander unabhängig.
- In jeder Story: Tests, Dienst, Endpunkt, Oberfläche.
- Parallel: T005 mit T006; T011 mit T012; T025 bis T027.

### Parallel Example

```text
T005 Ereignisse und Grenzen   |  T006 Kontenverzeichnis
T011 Leistung (Backend)       |  T012 Tests der Oberfläche
```

## Implementation Strategy

MVP ist US1 mit US2: Ohne die Hinderungsgründe ginge Halbfertiges über. US3 folgt vor dem Pull Request, weil ein falsches Angebot sonst die
Mandate sperrt. US4 und US5 gehören zum selben Pull Request.

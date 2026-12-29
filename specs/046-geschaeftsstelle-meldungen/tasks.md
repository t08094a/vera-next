# Tasks: Meldungen an die Geschäftsstelle

**Input**: Design documents from `/specs/046-geschaeftsstelle-meldungen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issues**: [#78](https://github.com/t08094a/vera-next/issues/78), [#62](https://github.com/t08094a/vera-next/issues/62)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt**: `MandateVersions`, `MandateTerminations` (#94), `MandateLetters` (#60).

## Phase 1: Setup

- [X] T001 Zugänge `e2e.146`, `e2e.147`, `e2eadmin.33` und `e2eadmin.34` in .github/workflows/ci.yml: `VERA_SEED_EXTRA_ACCOUNTS` bis 147, `VERA_SEED_EXTRA_ADMINS` bis 34 (gemeinsame Endwerte mit #60 und #94).
- [X] T002 Schnittstelle nach contracts/api.md in API (1.48.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.

## Phase 2: Foundational

**Zweck**: Rollen, Rechte, Ereignisse und Lese-Schnittstelle, auf denen alle Stories stehen.

- [X] T003 Test in BT/audit/DatabaseRoleIT.java und dem Test des Löschlaufs (data-model.md „Sammlung“), danach Rechte für `office_notices` und `mandate_queries` in deploy/mongodb/{app-role,retention-role}.js; die Wartung erbt die Rechte der Anwendung.
- [X] T004 Test in BT/security/{AuthorizationMatrixIT,HttpSurfaceIT}.java (nur diese Rollen, Schreibkraft nur lesend, Seiten erreichbar), danach Rollen `OFFICE_MANAGER` und `OFFICE_CLERK` in BM/identity/AccountRole.java, BM/shared/Authorities.java und den Stellen, die Rollen aufzählen; `/api/office` in BM/retention/internal/web/RestoreFilter.java mit BT/retention/RestoreIT.java; Regel für `/api/office/**` und Seiten in BM/identity/internal/SecurityConfiguration.java und BM/web/internal/FrontendRoutes.java (FR-001, FR-002, T-G1).
- [X] T005 [P] `OFFICE_NOTICES_READ`, `OFFICE_NOTICE_READ`, `OFFICE_CERTIFICATE_READ`, `OFFICE_NOTICE_CHANGED`, `OFFICE_QUERIES_READ`, `OFFICE_QUERY_ANSWERED` in BM/audit/SecurityEventType.java mit BT/audit/SecurityEventLogIT.java; `OFFICE_READ`, `OFFICE_CHANGE`, `QUERY_ANSWER` in BM/shared/UsageKind.java und BM/web/internal/MongoUsageLimiter.java mit BT/web/UsageLimiterIT.java (FR-016, FR-017, research R9).

**Checkpoint**: Rollen und Rechte stehen.

## Phase 3: User Story 2 - Rollen der Geschäftsstelle vergeben (Priority: P1)

**Goal**: Administratoren vergeben die Rollen. Steht vor US1, weil US1 Konten mit den Rollen braucht.

**Independent Test**: Rolle vergeben, `/api/office/notices/count` aufrufen, Rolle entziehen, nächster Aufruf 403.

- [X] T006 [US2] Test BT/identity/RoleManagementIT.java (FR-003, FR-004, T-G3): vergeben, entziehen, Verbindung mit Administrator durch einen zweiten, nicht am eigenen Konto, gleichzeitige Änderung; bis er mit T004 grün ist.
- [X] T007 [P] [US2] Test FS/features/admin/AccountsPage.test.tsx (contracts/ui.md „Konten und Rollen“), danach FS/features/admin/AccountsPage.tsx: Rollen mit Hinweis, am eigenen Konto nicht wählbar.

**Checkpoint**: Konten können die Rollen haben.

## Phase 4: User Story 1 - Neue und aktualisierte Mandate sehen und erledigen (Priority: P1) 🎯 MVP

**Goal**: Abgeschlossene Versionen werden gemeldet, gelesen und erledigt.

**Independent Test**: Version 1 und 2 abschließen, beide Meldungen sehen, eine mit Versicherungsschein öffnen und erledigen.

- [X] T008 [US1] Test BT/office/OfficeNoticeCreationIT.java (FR-005, FR-008, SC-001, T-G5): je Art eine Meldung, Übernahme aus dem Altsystem, keine Inhalte in der Datenbank, Abbruch in beiden Richtungen, Startlauf der Versionen ohne Meldung.
- [X] T009 [US1] BM/mandate/VersionClosed.java, Veröffentlichung in BM/mandate/internal/MandateService.java `storeStep`; Modul BM/office mit package-info, internal/{Notice,NoticeKind,NoticeStatus,NoticeStore,NoticeIndexes,NoticeRecorder}.java nach data-model.md „Sammlung `office_notices`“; Eintrag in BT/architecture/ModuleStructureTest.java und BT/office/OfficeModuleTest.java, bis T008 grün ist.
- [X] T010 [US1] Test BT/office/OfficeNoticesIT.java (FR-009, FR-010, FR-012, FR-013, FR-016 bis FR-018, SC-004, SC-006, T-G1, T-G7 bis T-G9): Liste, Blättern, Zahl, Meldung ohne Positionen und Bemerkungen, Öffnen je Rolle, Erledigen, Wiederöffnen, gleichzeitig, `NOTICE_UNREAD`, falsche Eingaben, gleiche 404, Protokoll vor Ausgabe, Grenzen; Ergänzung in BT/security/AuthorizationMatrixIT.java.
- [X] T011 [US1] BM/mandate/{ReportedMandates,ReportedVersion}.java, BM/mandate/internal/ReportedMandatesService.java nach data-model.md „`ReportedVersion`“; BM/office/internal/{OfficeMembers,OfficeNotices}.java, BM/office/internal/{NoticeViews,NoticeView}.java, BM/office/internal/web/OfficeNoticeController.java, bis T010 grün ist.
- [X] T012 [US1] Test BT/office/OfficeCertificateIT.java (FR-011, T-G2, T-G11): genau eine Seite, kein Text des Inhalts in den Bytes, Dateiname, `no-store`, beschädigtes Dokument 409 mit Ereignis, 404 ohne Version; danach `certificate` in ReportedMandatesService und OfficeNoticeController.
- [X] T013 [P] [US1] Test BT/office/OfficeNoticesLoadIT.java (SC-005): Liste bei 5.000 Meldungen in höchstens 2 s.
- [X] T014 [P] [US1] Test FS/features/office/{NoticeListPage,NoticePage,OfficeMenuLink}.test.tsx und FS/app/{Router,Layout}.test.tsx (FR-009 bis FR-015, contracts/ui.md): Texte, Auswahl des Stands, Blättern, Zahl im Menü, Schreibkraft ohne Aktionen, Startseite je Rolle.
- [X] T015 [US1] FS/features/office/{NoticeListPage,NoticePage,OfficeMenuLink}.tsx, officeApi.ts, noticeTexts.ts, Einträge in FS/app/{Router,Layout}.tsx, bis T014 grün ist.

**Checkpoint**: Die Geschäftsstelle arbeitet ohne Papier.

## Phase 5: User Story 3 - Von Kündigung und Löschung erfahren (Priority: P2)

**Goal**: Kündigung, Aufhebung und Löschung melden.

**Independent Test**: Kündigung erfassen und zurücknehmen; ein anderes gemeldetes Mandat löschen.

- [X] T016 [US3] Test BT/office/OfficeRemovalIT.java (FR-006, FR-007, FR-019, T-G6): Kündigung, Ausschluss, Änderung, Rücknahme, irrtümlich erfasst, nur Schreiben abgelegt, ohne Version; Widerspruch und Fehlanlage mit und ohne Meldung; eingeschränktes und gelöschtes Mandat „nicht mehr verfügbar“ und erledigbar; Ablauf nach 731 Tagen.
- [X] T017 [US3] BM/mandate/{TerminationChanged,MandateRemoved}.java, Veröffentlichung in MandateService `storeTerminations` und `delete`, Zuhörer in NoticeRecorder, bis T016 grün ist.
- [X] T018 [US3] Texte für `TERMINATED`, `TERMINATION_LIFTED`, `MANDATE_REMOVED` in FS/features/office/NoticePage.tsx mit Tests (contracts/ui.md).

**Checkpoint**: Das Ende eines Mandats kommt an.

## Phase 6: User Story 4 - Rückfrage stellen und beantworten (Priority: P2)

**Goal**: Rückfrage an der Meldung, Antwort am Mandat.

**Independent Test**: Fragen, antworten, Antwort an der Meldung lesen.

- [X] T019 [US4] Test BT/office/OfficeQueriesIT.java, Teil Vertrauensperson (FR-020 bis FR-025, T-G12, T-G13): Hinweisliste, Rückfragen am Mandat, Antwort, zweite Antwort, fremdes Mandat, Zeichen und Längen, Protokoll, Verschlüsselung in der Datenbank, archiviertes Mandat; Ergänzung in BT/security/AuthorizationMatrixIT.java.
- [X] T020 [US4] Test BT/office/OfficeQueriesIT.java (FR-020, FR-022, FR-023, SC-007, T-G15): nur Geschäftsführer, je `409` aus contracts/api.md, Antwort setzt auf „neu“, Erledigen schließt, Wiederöffnen, gelöschte Texte nach Kürzung, `simultaneousAnswer`.
- [X] T021 [US4] Test BT/office/{OfficeQueriesIT,QueryKeyMaintenanceIT}.java und BT/retention/internal/run/ReduceIT.java (FR-024, T-G14): Kürzung, Löschung, Widerspruch, Schlüsselwechsel, Ablauf mit der Meldung.
- [X] T022 [US4] BM/mandate/{OfficeQueries,OfficeQuery,QueryAnswered}.java, BM/mandate/internal/MandateQueryStore.java nach data-model.md „Sammlung `mandate_queries`“ (`question`, `answer`), BM/mandate/internal/{OfficeQueriesService,MandateQueries,QueryTexts}.java, BM/mandate/internal/web/MandateQueryController.java, Ergänzung in MandateService `delete`, MandateRetentionService, KeyMaintenance, MandateIndexes, OfficeNotices, OfficeNoticeController, bis T019 bis T021 grün sind.
- [X] T023 [P] [US4] Test FS/features/office/NoticeQueries.test.tsx und FS/features/mandates/{OfficeQueryNotice,OfficeQuerySection}.test.tsx (contracts/ui.md), danach die Komponenten, officeQueryApi.ts und je eine Zeile in MandateListPage.tsx und MandateDetailPage.tsx.

**Checkpoint**: Alle Stories sind nutzbar.

## Phase 7: Abschluss

- [X] T024 E2E frontend/e2e/us66-geschaeftsstelle.spec.ts (SC-002, SC-003, T-G10): Rolle vergeben, zwei Meldungen, Versicherungsschein, erledigen, Schreibkraft, Rückfrage und Antwort, axe und 320 Bildpunkte; berührte Zählungen in us49.
- [X] T025 [P] docs/adr/0041-meldungen-an-die-geschaeftsstelle.md, Nachtrag in docs/adr/0007-read-access-log.md; README in BM/office, BM/mandate, BM/identity; specs/001 (FR-015), specs/030 und specs/042 (Verweise auf #78).
- [X] T026 [P] docs/release-notes.md, docs/data-retention.md, docs/risk-acceptance.md (R-36), docs/operations/security-inventory.md, docs/operations/atlas-rolle-veraapp.md; Häufige Fragen, falls eine Antwort berührt ist.
- [X] T027 BT/security/MarkerValueLeakIT.java um Meldung und Rückfrage ergänzen (FR-018, T-G10); specs/046-geschaeftsstelle-meldungen/security-review.md: Threat Model gegen Umsetzung prüfen.
- [X] T028 Nach dem Merge von #60: main übernehmen, unterschriebenen Versicherungsschein an der Meldung zeigen (spec.md, Assumptions), mit Test.
- [X] T029 Nach dem Merge von #94: main übernehmen, Version auf 0,00 € und ihre Aufhebung melden (spec.md, Assumptions), mit Test in OfficeRemovalIT.
- [X] T030 `./gradlew -p backend check`, `npm run check` in frontend, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py, us66 und berührte E2E-Tests lokal nach quickstart.md.

## Dependencies

- T001 bis T005 vor allem anderen. US2 vor US1, US1 vor US3 und US4.
- US3 und US4 sind voneinander unabhängig; T022 berührt die Löschung aus T017.
- T028 und T029 brauchten #60 und #94, beide sind gemergt; T030 zuletzt.

## Parallel Example

- Phase 2: T005 neben T003. US1: T013 und T014 neben T012. US4: T023 neben T022. Abschluss: T025 und T026.

## Implementation Strategy

US2 und US1 sind der nutzbare Kern. US3 und US4 folgen. Ausgeliefert wird alles in einem PR.

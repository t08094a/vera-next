# Tasks: Fragen an die Geschäftsstelle

**Input**: Design documents from `/specs/050-fragen-geschaeftsstelle/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#68](https://github.com/t08094a/vera-next/issues/68)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt** (#81): BM/office/internal, BM/mandate/internal, BM/contribution, FS/features/mandates/MandateDetailPage.tsx.

## Phase 1: Setup

- [X] T001 Zugänge `e2e.156`, `e2e.157` und `e2eadmin.38` in .github/workflows/ci.yml: `VERA_SEED_EXTRA_ACCOUNTS` 161, `VERA_SEED_EXTRA_ADMINS` 40 (gemeinsame Endwerte mit #81).
- [X] T002 Schnittstelle nach contracts/api.md in API (1.52.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.

## Phase 2: Foundational

**Zweck**: Modul, Rechte, Sammlung, Ereignisse, Grenzen und gemeinsame Bausteine, auf denen alle Stories stehen.

- [X] T003 Test in BT/audit/DatabaseRoleIT.java (data-model.md „Sammlung `office_questions`“), danach Rechte in deploy/mongodb/app-role.js.
- [X] T004 Test in BT/security/{AuthorizationMatrixIT,HttpSurfaceIT}.java (alle Pfade aus contracts/api.md je Rolle, Seiten erreichbar) und BT/retention/RestoreIT.java, danach Seiten in BM/identity/internal/SecurityConfiguration.java und BM/web/internal/FrontendRoutes.java, Pfad in BM/retention/internal/web/RestoreFilter.java (FR-010, T-Q1, T-Q2, T-Q10, research R10).
- [X] T005 [P] `QUESTIONS_READ`, `QUESTION_CHANGED` in BM/audit/SecurityEventType.java mit BT/audit/SecurityEventLogIT.java; `QUESTION_ASK`, `QUESTION_REPLY`, `QUESTION_READ` in BM/shared/UsageKind.java und BM/web/internal/MongoUsageLimiter.java mit BT/web/UsageLimiterIT.java (FR-018, FR-021, T-Q9).
- [X] T006 [P] Tests BT/shared/{RandomIdsTest,TextCharactersTest}.java, danach BM/shared/{RandomIds,TextCharacters}.java; BM/catalog/internal und BM/trustedperson/internal nutzen sie statt eigener Kopien (research R8).
- [X] T007 Test BT/question/QuestionModuleTest.java und Eintrag in BT/architecture/ModuleStructureTest.java, danach BM/question/package-info.java (Konstitution III).

**Checkpoint**: Rechte und Grundlagen stehen.

## Phase 3: User Story 1 - Eine Frage stellen und die Antwort lesen (Priority: P1) 🎯 MVP

**Goal**: Eine Vertrauensperson fragt, die Geschäftsstelle antwortet, die Vertrauensperson liest die Antwort.

**Independent Test**: Als Vertrauensperson fragen, als Geschäftsführer antworten, als Vertrauensperson die Antwort lesen.

- [X] T008 [US1] Test BT/question/QuestionIT.java, Teil Fragen (FR-001 bis FR-004, FR-012, FR-014, FR-017, FR-021, T-Q1, T-Q5, T-Q6): Eingaberegeln, eigene Liste, fremde und falsch geformte Kennung, ungelesen, verschlüsselt gespeichert, nicht lesbar.
- [X] T009 [US1] Test BT/question/OfficeQuestionIT.java, Teil Lesen und Antworten (FR-006 bis FR-010, FR-016, FR-018, SC-002, SC-003, T-Q1, T-Q2, T-Q8): Rollen, Listen und Reihenfolge, Zahl, Name und Telefon, Protokoll vor der Ausgabe.
- [X] T010 [US1] BM/question/internal/{Question,QuestionStatus,QuestionStore,QuestionIndexes,QuestionTexts,QuestionInput,Participants,QuestionEvents,QuestionChanges,QuestionView,OwnQuestions,OfficeQuestions}.java und internal/web/{OwnQuestionController,OfficeQuestionController,QuestionBodies}.java nach data-model.md: `office_questions._id`, `.askedBy`, `.status`, `.dataKey`, `.subject`, `.entries`, `.entries.by`, `.entries.office`, `.entries.at`, `.entries.text`, `.askedAt`, `.changedAt`, `.since`, `.unread`, `.expiresAt` und Eingaben `subject`, `text`, `seenEntries`, bis T008 und T009 grün sind.
- [X] T011 [P] [US1] Test BT/question/QuestionLoadIT.java (SC-005, T-Q9): 5.000 Fragen in höchstens 2 s.
- [X] T012 [P] [US1] `useLoaded` und `LoadState` von FS/features/transfers nach FS/shared/ui, Fehlertext als Parameter (research R8); vorhandene Tests bleiben grün.
- [X] T013 [US1] Tests FS/features/questions/{QuestionListPage,QuestionFormPage,QuestionPage,QuestionNotice,OfficeQuestionListPage,OfficeQuestionPage}.test.tsx, FS/features/faq/FaqPage.test.tsx, FS/features/mandates/MandateListPage.test.tsx, FS/app/{Layout,Router}.test.tsx (contracts/ui.md): Formular, Bestätigung, Listen, Verlauf je Rolle, Hinweis, Menüzahl, Verweise.
- [X] T014 [US1] FS/features/questions/{QuestionListPage,QuestionFormPage,QuestionPage,QuestionThread,QuestionNotice,OfficeQuestionListPage,OfficeQuestionPage,QuestionsMenuLink}.tsx, questionApi.ts, questionTexts.ts, Verweise in FS/features/faq/FaqPage.tsx und FS/features/mandates/MandateListPage.tsx, Menü in FS/app/Layout.tsx und FS/features/office/OfficeMenuLink.tsx, Seiten in FS/app/Router.tsx, bis T013 grün ist.

**Checkpoint**: Frage und Antwort gehen in VERA hin und zurück.

## Phase 4: User Story 2 - Nachfragen und abschließen (Priority: P2)

**Goal**: Beide Seiten schreiben unter derselben Frage weiter, bis eine sie abschließt.

**Independent Test**: Auf eine Antwort hin zweimal hin und her schreiben, dann abschließen.

- [X] T015 [US2] Test BT/question/QuestionIT.java, Teil Verlauf (FR-011 bis FR-013, FR-015, FR-019, T-Q7, data-model.md „Übergänge“): Nachfragen, 50 Beiträge, abschließen, endgültig, `seenEntries` veraltet, gleichzeitige Beiträge, Ablauf je Stand; BT/question/OfficeQuestionIT.java: Abschluss erst nach einer Antwort.
- [X] T016 [US2] Nachfragen und Abschließen in BM/question/internal/{QuestionChanges,QuestionStore,OwnQuestions,OfficeQuestions}.java, bis T015 grün ist.
- [X] T017 [US2] Formular und Abschluss in FS/features/questions/{QuestionThread,QuestionPage,OfficeQuestionPage}.tsx samt Fehlertexten, die Eingabe bleibt nach einer Abweisung; zuerst mit Tests.

## Phase 5: User Story 3 - Eine Frage zu einem Mandat stellen (Priority: P2)

**Goal**: Die Geschäftsstelle sieht, um welches Mandat es geht.

**Independent Test**: Frage mit Bezug stellen; danach das Mandat als Fehlanlage löschen; die Frage ist weg.

- [X] T018 [US3] Test BT/question/QuestionIT.java, Teil Bezug (FR-005, SC-004, T-Q3): eigenes, fremdes, unbekanntes, nie abgeschlossenes, eingeschränktes Mandat, falsch geformte Kennung; BT/question/OfficeQuestionIT.java: nur die Nummer (T-Q4); BT/question/QuestionRemovalIT.java (FR-020, T-Q10): Fehlanlage und Widerspruch löschen die Fragen mit, eine Übergabe ändert nichts.
- [X] T019 [US3] BM/question/internal/{MandateReferences,QuestionRemoval}.java nach data-model.md `office_questions.mandateId`, `.mandateNumber` und Eingabe `mandateId`, Dokumentation in BM/mandate/ReportedMandates.java, bis T018 grün ist.
- [X] T020 [US3] FS/features/questions/MandatePicker.tsx im Formular mit Suche über die vorhandene Mandatsliste, zuerst mit Test.

**Checkpoint**: Alle Stories sind umgesetzt.

## Phase 6: Polish & Cross-Cutting

- [X] T021 Test BT/question/QuestionKeyMaintenanceIT.java und BT/maintenance/MaintenanceIT.java (FR-017, T-Q11), danach BM/question/QuestionKeyMaintenance.java, BM/question/internal/ReencryptQuestions.java und BM/maintenance/{MaintenanceOperations,package-info}.java.
- [X] T022 [P] Test `questionMarkersNowhere` in BT/security/MarkerValueLeakIT.java (FR-017, SC-006, T-Q6).
- [X] T023 E2E frontend/e2e/us70-fragen.spec.ts (quickstart.md, SC-001, SC-002): alle Stories, axe, 320 Bildpunkte, Browser-Speicher leer; Tab-Zahlen in frontend/e2e/us49-*.spec.ts.
- [X] T024 [P] docs/adr/0045-fragen-an-die-geschaeftsstelle.md, BM/question/README.md, README von shared, audit, maintenance, retention und mandate, specs/001-mandatsverwaltung/contracts/modules.md, docs/data-retention.md, docs/risk-acceptance.md (R-40), docs/operations/{atlas-rolle-veraapp,security-inventory,maintenance}.md, docs/release-notes.md, specs/038-faq/spec.md (FR-004).
- [X] T025 security-review.md: Bedrohungen T-Q1 bis T-Q11 mit Nachweis; `/speckit-converge`; volle Prüfung und Abdeckung neuer Zeilen mindestens 80 %.

## Dependencies & Execution Order

- Setup → Foundational → US1. US2 und US3 bauen auf US1 auf, voneinander sind sie unabhängig. Polish zuletzt.
- Innerhalb einer Story: Test vor Umsetzung, Backend vor Oberfläche.

## Parallel Opportunities

- T005 und T006; T011 und T012; T022 und T024.

## Implementation Strategy

MVP ist US1. Danach US2, US3 und Polish; alles in einem Pull Request.

---
description: "Aufgaben für 009 SEPA-Einzugsdatei"
---

# Tasks: SEPA-Einzugsdatei für den Jahresbeitrag

**Input**: Design documents from `/specs/009-sepa-einzug/`

**Prerequisites**: plan.md, spec.md, research.md

**Tests**: Pflicht (Constitution VI): jede Umsetzungsaufgabe beginnt mit dem fehlschlagenden Test.

## Format: `[ID] [P?] [Story] Beschreibung`

## Phase 1: Setup

- [X] T001 Feature-Verzeichnis, spec, research, plan, tasks, Checkliste; XSD in `backend/src/test/resources/sepa`

## Phase 2: Foundational (Rechenbausteine, ohne Datenbank)

- [ ] T002 [P] `ContributionAmountTest` + `ContributionAmount` (R4, FR-015, SC-002)
- [ ] T003 [P] `SepaTextTest` + `SepaText` (R3, FR-022)
- [ ] T004 [P] `CollectionDatesTest` + `CollectionDates` (TARGET2, R5, FR-019)
- [ ] T005 [P] `CreditorIdTest` + `CreditorId` (FR-002)
- [ ] T006 [P] `FiscalYearTest` + `FiscalYear` (FR-003, FR-013)
- [ ] T007 [P] `PremiumRatesTest` + `PremiumRate`, `PremiumRatePeriod` (FR-004)
- [ ] T008 [P] `FormatVersionTest` + `FormatVersion` (FR-010 bis FR-012, höchstens zwei)
- [ ] T009 `Pain008WriterTest` (beide Versionen gegen XSD, Summen, Zeichensatz, ohne BIC) + `Pain008Writer` (R2, FR-022, SC-001)

## Phase 3: Rolle und Mandate

- [ ] T010 Rolle `DIRECT_DEBIT` in `Authorities`, `AccountRole`, Rollenverwaltung (wie EXPORT, auch für sich selbst), `SecurityConfiguration`; Tests `RoleManagementIT`, `AuthorizationMatrixIT` (US4, FR-001)
- [ ] T011 `ContributionMandates`/`RunningMandate` in `mandate` + `ContributionMandatesIT` (laufend am Tag, eingeschränkt/archiviert/gelöscht nie, FR-014)

## Phase 4: US3 Einstellungen

- [ ] T012 `ContributionSettingsValidationTest` + Eingabe, Validierung (FR-002 bis FR-005, FR-011)
- [ ] T013 `ContributionSettingsIT` + Store, Verlauf, Ereignis, erneute Anmeldung, Version (FR-006)
- [ ] T014 `CreditorNoticeIT` + `CreditorReviews` (FR-007, R7)
- [ ] T015 Admin-Endpunkte und Seite `/verwaltung/beitragseinzug` mit Komponententest

## Phase 5: US1/US2/US5 Vorschau und Datei

- [ ] T016 `ContributionPreviewIT` + Vorschau mit Liste (FR-012 bis FR-017)
- [ ] T017 `ContributionFileIT` + Datei, erneute Anmeldung, keine Speicherung, Ereignis (FR-018 bis FR-021)
- [ ] T018 `ContributionRunsIT` + Warnung und Bestätigung bei Wiederholung (US5)
- [ ] T019 Seite `/beitragseinzug` mit Vorschau, Liste, Druck, Download; Komponententests
- [ ] T020 E2E `us31-beitragseinzug.spec.ts` (US1 bis US4)

## Phase 6: Querschnitt

- [ ] T021 Datenbankrolle `app-role.js`, `DatabaseRoleIT`, Atlas-Anleitung, Indizes
- [ ] T022 OpenAPI 1.11.0, README des Moduls, ADR 0014, Release Notes, `FrontendRoutes`
- [ ] T023 asvs-level2.md, security-review.md
- [ ] T024 Gesamter Build mit Tests, Lint, Formatierung

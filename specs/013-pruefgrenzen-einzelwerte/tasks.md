---
description: "Aufgaben für 013 Prüfgrenzen der Einzelwerte"
---

# Tasks: Prüfgrenzen der Einzelwerte

**Input**: Design documents from `/specs/013-pruefgrenzen-einzelwerte/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/api.md, contracts/ui.md

**Tests**: Pflicht (Constitution VI): jede Umsetzungsaufgabe beginnt mit dem fehlschlagenden Test
davor.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel möglich (andere Dateien, keine Abhängigkeit)
- **[Story]**: US1, US2, US3

## Path Conventions

Backend `backend/src/main/java/de/vera/next/`, Tests `backend/src/test/java/de/vera/next/`,
Frontend `frontend/src/`, E2E `frontend/e2e/`.

## Phase 1: Setup

- [X] T001 Feature-Verzeichnis, spec, plan, research, data-model, contracts, quickstart, asvs-level2, Checkliste in `specs/013-pruefgrenzen-einzelwerte/`
- [X] T002 OpenAPI auf 1.16.0: Pfade `/api/organisation/sum-limits`, `/api/admin/organisation/sum-limits` (GET/PUT), Schemas `LimitPercent`, `SumLimits`, `AdminSumLimits`, `SumLimitsChange`, Code `ABOVE_LIMIT` an POST/PUT Mandat, Verlaufsfeld `CLEARANCE_LIMIT` in `specs/001-mandatsverwaltung/contracts/openapi.yaml` (contracts/api.md); danach `npm run generate:api` in `frontend/`

## Phase 2: Foundational (Rechnung, blockiert alle Stories)

- [X] T003 [P] Tests der Rechnung in `frontend/src/features/mandates/sumLimits.test.ts`: Grundlage, Vorsorge > 20 % an der Grenze und 1 ct daneben, Feuerwehr < 5.000 € inkl. 0, Aufräumung < 7,5 %, Höchstbetrag (850.000 € / 15 % → 150.000,00 €; abgerundet), Grundlage 0, Prozentanzeige eine Nachkommastelle, Vorschlag (850.000 → 150.000; 850.100 → 150.900) (FR-001 bis FR-005, FR-008, FR-009, research R2, R8)
- [X] T004 Rechenmodul `frontend/src/features/mandates/sumLimits.ts` (`BigInt` in Cent, Anteil in Zehntelprozent, Konstanten der festen Grenzen aus data-model.md „Feste Grenzen“; Funktionen `limitHints`, `clearanceCap`, `precautionarySuggestion`)
- [X] T005 [P] Test `backend/src/test/java/de/vera/next/mandate/internal/ClearanceCapTest.java` mit denselben Fällen wie T003 für den Höchstbetrag
- [X] T006 `backend/src/main/java/de/vera/next/mandate/internal/ClearanceCap.java` (BigDecimal, abgerundet auf Cent; data-model.md „Mandat“)

## Phase 3: User Story 3 – Höchstanteil einstellen (P2, vorgezogen: liefert den Wert für US1)

**Goal**: Administratoren pflegen den Höchstanteil; Vertrauenspersonen lesen ihn.

**Independent Test**: 12 % speichern, Verlauf prüfen; 0, 51, 12,55, Text werden abgewiesen; Vertrauensperson darf nicht ändern.

- [X] T007 [P] [US3] Test `backend/src/test/java/de/vera/next/organisation/internal/ClearanceLimitValidationTest.java`: Muster und Bereich von data-model.md `Höchstanteil.clearanceMaxPercent` (INVALID_FORMAT, OUT_OF_RANGE wie bei den Steuersätzen, Normalisierung „15.0“ → „15“)
- [X] T008 [US3] `organisation/internal/ClearanceLimitValidation.java` (research R10)
- [X] T009 [US3] Test `backend/src/test/java/de/vera/next/organisation/SumLimitsIT.java`: Vorgabe 15 % mit Version 0; Speichern 12 % mit erneuter Anmeldung legt Dokument an (data-model.md `Höchstanteil.version`, `lastChangedAt`, `lastChangedBy`, `lastChangedByName`); Verlauf `CLEARANCE_LIMIT` 15 → 12; Ereignis `ORGANISATION_CHANGED`; ohne erneute Anmeldung 403; alte Version 409; ungültig 422; unveränderter Wert ohne neue Version; Lesen als Vertrauensperson
- [X] T010 [US3] Speichern und Lesen: `organisation/internal/StoredSumLimits.java`, `OrganisationCollections.SUM_LIMITS_ID` (data-model.md `Höchstanteil._id`), `OrganisationStore.sumLimits()`, `OrganisationService.changeSumLimits(...)` nach dem Muster `changeVatRates`
- [X] T011 [US3] Veröffentlichte Schnittstelle `organisation/ClearanceCostLimit.java` und `organisation/internal/ClearanceCostLimitService.java`; Modul-README `organisation/README.md`
- [X] T012 [US3] Endpunkte in `organisation/internal/web/OrganisationController.java` (GET `/api/organisation/sum-limits`) und `AdminOrganisationController.java` (GET/PUT), Ansichten in `OrganisationViews.java`
- [X] T013 [US3] Rollen in `backend/src/test/java/de/vera/next/AuthorizationMatrixIT.java` (bzw. bestehende Matrix) um die drei Endpunkte ergänzen
- [X] T014 [P] [US3] Test `frontend/src/features/admin/SumLimitsPage.test.tsx`: Laden, Speichern mit Komma, FORMAT/RANGE am Feld, STALE_VERSION, erneute Anmeldung, feste Grenzen als Text (contracts/ui.md)
- [X] T015 [US3] `frontend/src/features/admin/SumLimitsPage.tsx`, Endpunkte in `organisationApi.ts`, Link „Prüfgrenzen“ in `AdminNav.tsx`, Route in `frontend/src/app/Router.tsx`, `backend/src/main/java/de/vera/next/web/internal/FrontendRoutes.java`
- [X] T016 [US3] Verlauf „Höchstanteil Aufräumungskosten“ in `frontend/src/features/admin/OrganisationPage.tsx` (+ Test)

## Phase 4: User Story 1 – Hinweise und Deckel (P1) 🎯 MVP

**Goal**: Hinweise in Formular und Detailseite; Deckel im Formular und am Server.

**Independent Test**: Szenarien 1–4 von US1 im Formular; direkte Anfrage über dem Höchstbetrag → 422.

- [X] T017 [US1] Test `backend/src/test/java/de/vera/next/mandate/MandateClearanceLimitIT.java`: Anlegen und Ändern über dem Höchstbetrag → 422 `insuredSums.clearanceAndSalvageCosts` `ABOVE_LIMIT`; genau am Höchstbetrag gespeichert; mit geändertem Anteil (12 %); Positionsänderung ohne Prüfung (research R5); Umrechnung `positionsVatRate` rechnet mit den umgerechneten Summen (Prüfung liegt im Code nach der Umrechnung; kein eigener Test)
- [X] T018 [US1] Prüfung in `mandate/internal/MandateService.java` beim Anlegen und Ändern mit `ClearanceCostLimit` und `ClearanceCap` (FR-012)
- [X] T019 [P] [US1] `frontend/src/features/mandates/sumLimitsApi.ts` (Anteil laden; nicht ladbar → `undefined`) und Meldung `ABOVE_LIMIT` in `fieldMessages.ts` (+ Test)
- [X] T020 [US1] Tests in `frontend/src/features/mandates/MandateForm.test.tsx`: Hinweise sofort bei Eingabe, Deckel beim Verlassen des Feldes, nach Änderung anderer Summen, beim Öffnen über dem Höchstbetrag, vor dem Absenden; Anteil nicht ladbar → Hinweis ohne Deckel; nach Übernahme der Umrechnung (008) gelten die Hinweise für die umgerechneten Beträge (contracts/ui.md, research R7, R9, Edge Cases)
- [X] T021 [US1] `frontend/src/features/mandates/SumLimitHints.tsx` und Einbindung in `MandateForm.tsx` (Anteil über `sumLimitsApi`, in Erstellen- und Bearbeiten-Seite)
- [X] T022 [US1] Test und Umsetzung Hinweise bei den Einzelwerten in `frontend/src/features/mandates/MandateDetailPage.tsx` / `.test.tsx`, inkl. „über dem Höchstbetrag“; auch bei archivierten und reduzierten Mandaten nur lesend (FR-007, Edge Cases)

## Phase 5: User Story 2 – Vorsorge-Vorschlag (P2)

**Goal**: Knopf schlägt die Vorsorge vor; Übernehmen setzt nur das Feld.

**Independent Test**: übrige 850.100 € → Vorschlag 150.900,00 €, Gesamtsumme 1.001.000,00 €.

- [X] T023 [US2] Tests Vorschlag in `MandateForm.test.tsx`: Anzeige, Übernehmen, inaktiv bei übrigen 0 €, nichts gespeichert ohne „Speichern“ (FR-009)
- [X] T024 [US2] Knopf „Vorsorge vorschlagen“ mit Übernehmen in `frontend/src/features/mandates/MandateForm.tsx` (contracts/ui.md)

## Phase 6: Polish & Cross-Cutting

- [X] T025 E2E `frontend/e2e/us32-pruefgrenzen.spec.ts` (US1 Deckel und Hinweise, US2 Vorschlag, US3 Anteil 12 %; Konten `e2e.86` und `e2eadmin.18`, in `.github/workflows/ci.yml` angelegt)
- [X] T026 [P] `specs/013-pruefgrenzen-einzelwerte/security-review.md` (Threat Model T-P1 bis T-P7 mit Nachweisen)
- [X] T027 [P] `docs/release-notes.md`: Prüfgrenzen, Verwaltungsseite, OpenAPI 1.16.0, keine Atlas-Änderung
- [X] T028 Prüfungen: `../gradlew spotlessApply check` in `backend/`, `npm run check` und `npx vitest run` in `frontend/`; quickstart.md durchgehen

## Dependencies & Execution Order

- Phase 1 → Phase 2 → US3 (liefert Anteil und Schnittstelle) → US1 → US2 → Phase 6.
- US2 braucht nur Phase 2 und das Formular; kann nach T004 parallel zu US3 laufen.
- Innerhalb jeder Story: Test vor Umsetzung.

## Parallel Example

```text
T003 (Frontend-Rechnung) ‖ T005 (Backend-Höchstbetrag)
T007 (Validierungstest) ‖ T014 (Seitentest)
T026 ‖ T027
```

## Implementation Strategy

MVP = Phase 1–4 (Deckel braucht den Anteil aus US3, daher US3 vor US1). Danach US2, dann Polish.
Ein PR für das ganze Feature (Projektregel), Commits mit Präfix „013:“.

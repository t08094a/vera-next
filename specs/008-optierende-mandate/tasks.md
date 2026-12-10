---
description: "Aufgaben für 008 Optierende Mandate"
---

# Tasks: Optierende Mandate

**Input**: Design documents from `/specs/008-optierende-mandate/`

**Prerequisites**: plan.md, spec.md, research.md, contracts/ui.md

**Tests**: Pflicht (Constitution VI): jede Umsetzungsaufgabe beginnt mit dem fehlschlagenden Test
davor.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel möglich (andere Dateien, keine Abhängigkeit)
- **[Story]**: US1, US2, US3

## Path Conventions

Frontend `frontend/src/`, E2E `frontend/e2e/`; Backend unverändert.

## Phase 1: Setup

- [X] T001 Feature-Verzeichnis, spec, research, plan, contracts/ui.md, Checkliste

## Phase 2: Foundational

- [X] T002 [P] Tests der Umrechnung in `frontend/src/features/mandates/vatConversion.test.ts`: 19 % und 7 %, Rundung, 0, Höchstbetrag, ungültige Eingabe, Häusliches Inventar nie umgerechnet, Satzliste (FR-005, FR-006, SC-001)
- [X] T003 Umrechnung `frontend/src/features/mandates/vatConversion.ts` (`VAT_RATE_CHOICES`, `netAmount`, `convertSums`, `sumOf`; `BigInt`, research R5)

## Phase 3: User Story 1 – „Optierend“ bei der Anlage verstehen (P1) 🎯 MVP

- [X] T004 [US1] Tests Erklärung und Netto-Hinweis bei der Anlage in `frontend/src/features/mandates/VatConversionPreview.test.tsx` (FR-002, FR-003)
- [X] T005 [US1] `VatExplanation.tsx`; Einbindung und Hinweis in `MandateForm.tsx`
- [X] T006 [US1] E2E `frontend/e2e/us29-optierend-anlegen.spec.ts` (Konto `e2e.82`)

## Phase 4: User Story 2 – Nachträglich umstellen mit Vorschau (P1)

- [X] T007 [US2] Tests Vorschau, Satzwahl, Übernahme, Rücknahme, Speichern, Widerrufshinweis, nicht lesbare Beträge in `VatConversionPreview.test.tsx` (FR-004 bis FR-008, FR-011)
- [X] T008 [US2] `VatConversionPreview.tsx`; Zustand der Übernahme in `MandateForm.tsx`; `MandateEditPage.tsx` übergibt Nummer und Name
- [X] T009 [US2] E2E `frontend/e2e/us30-optierend-umstellen.spec.ts` Test US2 (Konto `e2e.83`, Anfragen aufgezeichnet, SC-004)

## Phase 5: User Story 3 – Drucken und PDF (P2)

- [X] T010 [US3] Test Druckblatt (Inhalt, keine IBAN/Anschrift, Text statt Markup, `window.print`) in `VatConversionPreview.test.tsx` (FR-009, T-O3, T-O5, T-O6)
- [X] T011 [US3] Portal `PrintSheet` und `frontend/src/print.css`, Import in `main.tsx` (research R7)
- [X] T012 [US3] E2E Druckbild und PDF mit einer Seite A4 in `us30-optierend-umstellen.spec.ts` (Konto `e2e.84`, SC-003)

## Phase 6: Polish

- [X] T013 [P] `docs/release-notes.md`
- [X] T014 [P] `asvs-level2.md`, `security-review.md`
- [X] T015 `npm run check` (Typen, Lint, Format, Unit mit Abdeckung) grün; E2E 008 grün
- [ ] T016 Abnahme der Erklärtexte durch Jochen (T-O7)

## Dependencies & Execution Order

T002–T003 vor allen Stories; US1 und US2 unabhängig; US3 baut auf US2 auf.

## Notes

- Backend unverändert; Speichern über die bestehende Änderung mit Prüfung und Protokoll.

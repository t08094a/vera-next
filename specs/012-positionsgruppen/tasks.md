# Tasks: Gliederung der Versicherungspositionen in Gruppen

**Input**: [spec.md](spec.md), [plan.md](plan.md)

## Phase 1: Backend

- [X] T001 [US2] `InsuredSums.SINGLE_VALUES` (Vorsorge, Feuerwehrkosten, Aufräumungs- und Rettungskosten)
- [X] T002 [US2] `MandatePositions`: Anlegen und Ändern unter Einzelwert mit `SINGLE_VALUE` abweisen (FR-005); Löschen und Umhängen bleiben möglich (FR-006)
- [X] T003 [US2] Foto-Upload für Positionen unter Einzelwert abweisen (`MandatePhotos`, `setPhoto`)
- [X] T004 [US2] Test `MandatePositionsIT.singleValuesTakeNoPositions` je Einzelwert (SC-002)

## Phase 2: Schnittstelle und Oberfläche

- [X] T005 OpenAPI 1.15.0: Beschreibung von `PositionInput.insuredSum`; `schema.d.ts` erzeugt
- [X] T006 [US1] `sumGroups.ts`: Nummern, Gruppe 2, Einzelwerte, Zwischensumme; Bezeichnung „Erntewerte“ (FR-003)
- [X] T007 [US1] Detailseite, Formular „Anlegen“/„Bearbeiten“, Umrechnungsvorschau: Gliederung und Zwischensumme (FR-001, FR-002)
- [X] T008 [US1, US2] Positionsliste: Gliederung, Zwischensumme, Hinweis bei älteren Positionen unter Einzelwert, kein Foto-Upload dort (FR-004, FR-006)
- [X] T009 [US2] Positionsdialog: Einzelwerte nicht wählbar, 2a bis 2c unter „2. Totes Inventar“; Meldung `SINGLE_VALUE`
- [X] T010 Tests der Oberfläche (`sumGroups.test.ts`, `MandateDetailPage.test.tsx`, `PositionsSection.test.tsx`); bestehende Tests und E2E-Feldsuche an die Nummern angepasst (SC-001)

## Phase 3: Abschluss

- [X] T011 Release-Hinweise

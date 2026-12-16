# Tasks: Positionsarten Maschine und Menge mit Einheit

**Input**: [spec.md](spec.md), [plan.md](plan.md), [data-model.md](data-model.md)

## Phase 1: Backend

- [X] T001 [US1] `PositionKind.MACHINE`, `MachineDetails`, `MachineType` im Modul `mandate`
- [X] T002 [US2] `Measure`, `MeasureUnit`; Regeln in `Position` (machine genau bei MACHINE, keine Menge bei VEHICLE)
- [X] T003 [US1, US2] `PositionValidator`: Maschinenangaben (FR-002) und Menge (FR-021, FR-022); Tests in `PositionValidationTest`
- [X] T004 [US1] Nachfrage beim Artwechsel (FR-030) in `MandatePositions`; Test in `MandatePositionsIT`
- [X] T005 [P] Änderungsprotokoll und Aufbewahrung (FR-031, FR-032): `putValues`, `RetentionFields`, `MandateRetentionService`
- [X] T006 [P] Export (FR-033): `ExportPositions` mit Gruppen `maschine` und `menge`; Test in `ExportFormatContractTest`; export-format.md

## Phase 2: Schnittstelle und Oberfläche

- [X] T007 OpenAPI 1.14.0: `MachineInput`, `MeasureInput`, Art `MACHINE`; `schema.d.ts` erzeugt
- [X] T008 [US1, US2] Positionsdialog: Felder Maschine und Menge, Nachfrage beim Artwechsel
- [X] T009 [US1, US2] Positionsliste: Maschinenangaben, Menge „3.000 l“, Hinweis bei doppelter Seriennummer (FR-004)
- [X] T010 Tests der Oberfläche (`PositionsSection.test.tsx`, `positionsApi.test.ts`)

## Phase 3: Abschluss

- [X] T011 Release-Hinweise
- [ ] T012 E2E: Maschine mit Menge anlegen (wie 010 T015/T021 offen)
- [ ] T013 SC-001: Zuordnung der 445 Vorlagen des Altsystems prüfen (manuell)

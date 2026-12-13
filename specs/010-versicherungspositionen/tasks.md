---
description: "Aufgaben für 010 Versicherungspositionen"
---

# Tasks: Versicherungspositionen

**Input**: Design documents from `/specs/010-versicherungspositionen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md

**Tests**: Pflicht (Constitution VI): jede Umsetzungsaufgabe beginnt mit dem fehlschlagenden Test.

## Format: `[ID] [P?] [Story] Beschreibung`

## Phase 1: Setup

- [X] T001 Feature-Verzeichnis, spec, research, data-model, plan, tasks, Checkliste

## Phase 2: Foundational (Modell, ohne Datenbank)

- [X] T002 [P] `PositionValidationTest` + `Position`, `PositionKind`, `PositionValidator` (FR-002, FR-007)
- [X] T003 [P] `VehicleDetailsTest` + `VehicleDetails`, `VehicleType` (FR-011, R9, R10)
- [X] T004 [P] `PositionSumsTest` + `PositionSums` (FR-005, R6, SC-002; Grenzen, 0 €, Höchstbetrag)
- [X] T005 `MandateContent` um `positions` erweitern, `values()` mit Positionsfeldern; `RetentionFieldsTest` + Klassen (FR-008, FR-031)

## Phase 3: US1 + US2 Server

- [X] T006 `MandatePositionsIT` + Endpunkte anlegen/ändern/entfernen mit Version, Summen, Protokoll (FR-001, FR-004 bis FR-008, R3)
- [X] T007 Mandatsänderung: abweichende Summe mit Positionen → 422 + Ereignis (FR-005, T-P5)
- [X] T008 Artwechsel entfernt `vehicle` nur mit Bestätigungsfeld in der Anfrage (FR-012)
- [X] T009 `AuthorizationMatrixIT` um Positions-Endpunkte (T-P1)
- [X] T010 Export 005 mit Positionen ohne Fotos und ohne Bemerkung intern; `MandateExportIT` (FR-032)
- [X] T011 OpenAPI 1.12.0

## Phase 4: US1 + US2 Oberfläche

- [X] T012 [P] `PositionList` + Test (Reihenfolge FR-006, Betrag × Anzahl, Kfz-Kurzangaben)
- [X] T013 [P] `PositionForm` + Test (Felder, Art, Kfz-Teil, Nachfrage beim Wechsel)
- [X] T014 `MandateForm`/`MandateDetailPage`: Summen mit Positionen nur lesbar, Positionen je Summe; archiviert nur lesen
- [ ] T015 E2E `us32-positionen.spec.ts` (US1, US2) – offen: Komponententests decken die Abläufe ab; E2E braucht eine laufende Umgebung

## Phase 5: US3 Foto

- [X] T016 `PhotoProcessingTest` (JPEG, PNG, falsche Signatur, Polyglot, > 40 MP, EXIF/GPS entfernt, Ausrichtung) + `PhotoProcessing` (FR-020, R4, SC-004)
- [X] T017 `MandatePhotosIT` + `PhotoStore` (Sammlung `mandate_photos`, verschlüsselt), Endpunkte hochladen/ersetzen/entfernen/abrufen, `no-store`, Ereignisse (FR-021 bis FR-023)
- [X] T018 `RequestSizeLimitFilter`: 10 MB nur für den Foto-Pfad; Nutzungslimit `PHOTO_UPLOAD` (R5)
- [X] T019 Löschung: Fotos bei Fehlanlage, Widerspruch, X+4 und X+11 entfernen; Lauf für Waisen (FR-031, T-P7)
- [X] T020 `PositionPhoto` + Test (Kamera/Datei, Verkleinern im Browser, Anzeige; CSP-Entscheidung Blob/Data-URL)
- [ ] T021 E2E `us33-kfz-foto.spec.ts` (Mobilansicht, Upload, Ersetzen, Entfernen) – offen wie T015

## Phase 6: Zusammenspiel 008

Zwischenstand: Die Umrechnung lässt Summen mit Positionen unverändert und weist darauf hin
(`convertSums` mit `computed`); T022/T023 folgen in einem eigenen PR.

- [ ] T022 `VatConversionTest` (Java, gleiche Fälle wie `vatConversion.test.ts`) + Endpunkt Umrechnung (R7, FR-030)
- [ ] T023 `VatConversionPreview`: Positionen anzeigen und über den Endpunkt übernehmen

## Phase 7: Abschluss

- [X] T024 Rollen: `deploy/mongodb/app-role.js`, `retention-role.js`, `docs/operations/atlas-rolle-veraapp.md` um `mandate_photos`
- [X] T025 ADR 0015, `docs/release-notes.md`, Modul-README
- [X] T026 `asvs-level2.md`, `security-review.md`

---
description: "Aufgaben für 014 Erntewert-Berechnung"
---

# Tasks: Erntewert-Berechnung

**Input**: Design documents from `/specs/014-erntewert-berechnung/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/api.md, contracts/ui.md

**Tests**: Pflicht (Constitution VI): Jede Umsetzungsaufgabe beginnt mit dem fehlschlagenden
Test davor.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel möglich (andere Dateien, keine Abhängigkeit)
- **[Story]**: US1, US2, US3

## Path Conventions

Backend `backend/src/main/java/de/vera/next/`, Tests `backend/src/test/java/de/vera/next/`,
Frontend `frontend/src/`, E2E `frontend/e2e/`.

## Phase 1: Setup

- [X] T001 OpenAPI auf 1.17.0 nach contracts/api.md: `kind` `HARVEST`, Schemas `HarvestCropType`, `HarvestDecimal`, `HarvestInput`, `Harvest` (Felder aus data-model.md `HarvestDetails`), Codes `KIND_NOT_ALLOWED`, `NOT_ALLOWED`, `TOO_LARGE`; `SumLimits`/`AdminSumLimits`/`SumLimitsChange` um `harvestClearanceMinPercent`, `harvestClearanceMaxPercent` (data-model.md `sum_limits.harvestClearanceMinPercent`, `sum_limits.harvestClearanceMaxPercent`); Verlaufsfeld `HARVEST_CLEARANCE_RANGE`; Pfade `/api/reference-values`, `/api/admin/reference-values` mit `ReferenceValues`, `AdminReferenceValues` in `specs/001-mandatsverwaltung/contracts/openapi.yaml`; danach `npm run generate:api` in `frontend/`
- [X] T002 [P] PDFBox 3.0.8 in `backend/gradle/libs.versions.toml` und `backend/build.gradle.kts`, Prüfsummen in `backend/gradle/verification-metadata.xml` (research R13)
- [X] T003 [P] ADR `docs/adr/0016-referenzwerte-und-pdf-auswertung.md` (Fremdquellen, PDFBox, Limits, Abschaltbarkeit, Einwilligung LfL; research R6–R8, R13)

## Phase 2: Foundational (Rechnung und Prüfung, blockiert US1 und US2)

- [X] T004 [P] Test `backend/src/test/java/de/vera/next/mandate/internal/HarvestCalculationTest.java`: alle Beispiele aus US1-1 bis US1-6 und US1-8 (18,40 € → 17,20 €, 14.082,50 €, 14.100,00 €), Werte 0, Rundung auf Cent `HALF_UP`, 50-€-Aufrundung nur optierend, Grenze 999.999.999,99 € (research R2)
- [X] T005 `mandate/internal/HarvestCalculation.java`, `CropType.java` (Werte aus data-model.md `HarvestDetails.cropType`), `HarvestYieldUnit.java` (data-model.md `HarvestDetails.yieldUnit`), `HarvestDetails.java` mit `area`, `yieldPerHectare`, `quantity`, `price` (data-model.md `HarvestDetails.area`, `HarvestDetails.yieldPerHectare`, `HarvestDetails.quantity`, `HarvestDetails.price`)
- [X] T006 [P] Test `frontend/src/features/mandates/harvest.test.ts` mit denselben Fällen wie T004 sowie Anteil der Aufräumarbeiten an Summe 1 (Grenzen einschließlich, 1 ct daneben, Summe 1 = 0, keine Aufräumarbeiten; research R5, SC-003)
- [X] T007 `frontend/src/features/mandates/harvest.ts` (`BigInt` in Hundertsteln; Betrag, Nettopreis, ungerundeter Wert, Anteil, Texte der Rechnung wie contracts/ui.md)

## Phase 3: User Story 1 – Erntewert berechnen (P1) 🎯 MVP

**Goal**: Positionsart „Erntewert“ unter Summe 1 mit Rechnung am Server, auch optierend.

**Independent Test**: Szenarien US1-1 bis US1-8 über die Oberfläche und als direkte Anfrage.

- [X] T008 [P] [US1] Test `backend/src/test/java/de/vera/next/mandate/HarvestValidationTest.java`: Pflicht- und Verbotsfelder je Fruchtart, Format und Bereich (data-model.md `HarvestDetails.area`, `.yieldPerHectare`, `.quantity`, `.price`), `yieldUnit` nur bei `SPECIAL_CROP`, negative Werte, Exponent, Komma, Markup, `amount` ignoriert, `quantity` ≠ 1 (research R3)
- [X] T009 [US1] Prüfung `HarvestInput` in `mandate/internal/validation/` und Abbildung in `PositionDraft.java`; Titel aus der Fruchtart, Pflicht bei Sonderkultur (research R4)
- [X] T010 [US1] Test `backend/src/test/java/de/vera/next/mandate/internal/MandateHarvestIT.java` (im Paket `internal`, um Altbestände verschlüsselt anzulegen): Anlegen, Ändern, Summe 1; `KIND_NOT_ALLOWED` für `GENERAL` unter `harvestValue` und für `HARVEST` unter anderer Summe; bestehende `GENERAL`- und `MACHINE`-Positionen unter `harvestValue` bleiben änderbar, verschiebbar und löschbar; optierendes Mandat rundet auf 50 € und liefert `unroundedAmount`; Änderungsprotokoll `positions.<id>.harvest.*`; zu großer Betrag `TOO_LARGE` (research R1, R2)
- [X] T011 [US1] `PositionKind.HARVEST`, Regeln in `Position.java` und `MandatePositions.java` (Art je Summe, Anzahl 1, Betrag vom Server), Werte für das Änderungsprotokoll in `Position.putValues`
- [X] T012 [US1] Antwort und Eingabe in `mandate/internal/web/` (Views mit `harvest`, `unroundedAmount` nur bei optierend)
- [X] T013 [US1] Test und Umsetzung Umrechnung in `backend/src/test/java/de/vera/next/mandate/internal/PositionVatConversionTest.java` und `PositionVatConversion.java`: berechnete Erntewerte Preis netto auf Cent, Betrag neu und auf 50 € aufgerundet; Vorräte und Aufräumarbeiten wie bisher (FR-010)
- [X] T014 [P] [US1] Export und Aufbewahrung: Gruppe `erntewert` in `export/internal/ExportPositions.java` und `specs/005-export-finanzbehoerde/contracts/export-format.md`; `positions.*.harvest.*` als MANDATORY in `mandate/internal/RetentionFields.java` (data-model.md „Aufbewahrung“, „Export“), Tests in den bestehenden Export- und Aufbewahrungstests
- [X] T015 [P] [US1] Test `frontend/src/features/mandates/PositionsSection.test.tsx`: unter Summe 1 nur „Erntewert“, Felder je Fruchtart, Betrag als Text, Titel vorbelegt, Sonderkultur mit Einheit, optierend mit Hinweis und ungerundetem Wert, Rechnungstext in der Liste (contracts/ui.md)
- [X] T016 [US1] `frontend/src/features/mandates/PositionForm.tsx`, `PositionsSection.tsx`, `positionsApi.ts`, `fieldMessages.ts` (`KIND_NOT_ALLOWED`, `NOT_ALLOWED`, `TOO_LARGE`)
- [X] T017 [US1] Vorschau der Umrechnung: `frontend/src/features/mandates/vatConversion.ts`, `VatConversionPreview.tsx` (+ Tests) mit altem/neuem Preis, ungerundetem Wert, Hinweis (FR-011)

## Phase 4: User Story 2 – Vorräte, Aufräumarbeiten, Spanne (P1)

**Goal**: Hinweis bei auffälligen Aufräumarbeiten nach einstellbarer Spanne; „darunter“-Zeilen.

**Independent Test**: Summe 1 = 100.000 €, Aufräumarbeiten 5.000 / 10.000 / 35.000 €; Spanne auf 10–25 % setzen.

- [X] T018 [P] [US2] Test-Erweiterung `backend/src/test/java/de/vera/next/organisation/SumLimitsIT.java` und `organisation/internal/ClearanceLimitValidationTest.java`: Vorgaben 7,5/30 ohne gespeicherte Felder, Speichern mit Verlauf `HARVEST_CLEARANCE_RANGE`, Format und Bereich (data-model.md `sum_limits.harvestClearanceMinPercent`, `sum_limits.harvestClearanceMaxPercent`), Untergrenze ≥ Obergrenze → `OUT_OF_RANGE`
- [X] T019 [US2] Spanne in `organisation/internal/` (`StoredSumLimits`, `SumLimitsInput`, Validierung, `OrganisationService.changeSumLimits`, Views; data-model.md `sum_limits.harvestClearanceMinPercent`, `sum_limits.harvestClearanceMaxPercent`) und Verlaufslabel in `frontend/src/features/admin/OrganisationPage.tsx` (research R5)
- [X] T020 [US2] Spanne auf `frontend/src/features/admin/SumLimitsPage.tsx` (+ Test), ein Knopf „Prüfgrenzen speichern“ (contracts/ui.md)
- [X] T021 [P] [US2] Test `frontend/src/features/mandates/MandateDetailPage.test.tsx`: „darunter“-Zeilen und Hinweis bei Summe 1 mit eingestellter Spanne (FR-007, FR-008)
- [X] T022 [US2] Hinweis und „darunter“ in `MandateDetailPage.tsx`, `PositionsSection.tsx`, `sumLimits.ts`/`sumLimitsApi.ts` (Spanne lesen)

## Phase 5: User Story 3 – Referenzwerte (P2)

**Goal**: Monatlicher Abruf von Erträgen und Preisen, Anzeige im Formular, Stand und Verlauf für Administratoren.

**Independent Test**: Abruf gegen lokalen Testserver mit synthetischem Telegramm und GENESIS-Fixture; Ablehnung einer kaputten Ausgabe.

- [X] T023 [US3] Modul `reference` anlegen: `reference/package-info.java`, `reference/README.md`, Prüfung in `backend/src/test/java/de/vera/next/ModuleTests.java` (keine Abhängigkeit zu `mandate`; research R10)
- [X] T024 [P] [US3] Test `backend/src/test/java/de/vera/next/reference/internal/lfl/LfLOverviewPageTest.java`: neueste Ausgabe aus Linktext, Pfad-Positivliste, fremder Origin, `bilder/` und `dateien/`, Unterstrich-Variante, keine Links → `PAGE_CHANGED` (research R7)
- [X] T025 [US3] `reference/internal/lfl/LfLOverviewPage.java`
- [X] T026 [P] [US3] Test `backend/src/test/java/de/vera/next/reference/internal/lfl/PriceTelegramTest.java` mit in Test erzeugtem PDF gleichen Aufbaus wie Ausgabe 11/2026 (Fremdtext zwischen Zahlen, KW46–48): sechs Preise, KW, Ausgabemonat, Bearbeitungsstand; fehlende Zeile `ROW_MISSING`; unplausibel `IMPLAUSIBLE` (data-model.md `ReferencePriceIssue.prices`, `.calendarWeek`, `.issueMonth`, `.editedOn`); kein PDF `NOT_PDF`; zu groß `TOO_LARGE`; mehr als 10 Seiten
- [X] T027 [US3] `reference/internal/lfl/PriceTelegram.java` (PDFBox mit Speicher- und Seitenlimit, nur Text)
- [X] T028 [P] [US3] Test `backend/src/test/java/de/vera/next/reference/internal/genesis/GenesisYieldsTest.java` mit Fixture `ffcsv`: Zuordnung je Kultur, neuestes Erntejahr, Plausibilität (data-model.md `ReferenceYield.harvestYear`, `ReferenceYield.yieldPerHectare`), Token nur im Header und nie in Meldungen
- [X] T029 [US3] `reference/internal/genesis/GenesisClient.java`, `GenesisYields.java` (research R6)
- [X] T030 [US3] Test `backend/src/test/java/de/vera/next/reference/ReferenceUpdateIT.java`: lokaler HTTPS-/HTTP-Testserver, Übernahme, unveränderte Ausgabe, Ablehnung mit Status (data-model.md `ReferenceStatus.lastOutcome`, `ReferenceStatus.lastRejection`), ältere Ausgabe `OLDER_THAN_CURRENT`, Schalter aus, ohne Token `NOT_CONFIGURED`, Sicherheitsereignisse `REFERENCE_VALUES_ADOPTED`/`REFERENCE_VALUES_REJECTED`
- [X] T031 [US3] `reference/internal/ReferenceUpdate.java` (Zeitplan `0 15 6 3-10 * *`, research R9), `ReferenceStore.java` (Sammlungen nach data-model.md: `ReferenceYield._id`, `ReferenceYield.table`, `ReferenceYield.adoptedAt`; `ReferencePriceIssue._id` eindeutig, `ReferencePriceIssue.sourceUrl`, `ReferencePriceIssue.sha256`, `ReferencePriceIssue.adoptedAt`; `ReferenceStatus._id`, `ReferenceStatus.lastAttemptAt`, `ReferenceStatus.lastAdoptedAt`), Konfiguration `VERA_GENESIS_TOKEN`, `VERA_REFERENCE_YIELDS_DOWNLOAD`, `VERA_REFERENCE_PRICES_DOWNLOAD` in `backend/src/main/resources/application.yaml`
- [X] T032 [US3] Endpunkte `reference/internal/web/ReferenceController.java` (GET `/api/reference-values`) und `AdminReferenceController.java` (GET `/api/admin/reference-values`, `stale` nach FR-021); Rollen in `backend/src/test/java/de/vera/next/AuthorizationMatrixIT.java`
- [X] T033 [P] [US3] Test und Anzeige im Formular: `frontend/src/features/mandates/referenceApi.ts`, Hinweise in `PositionForm.tsx` (+ `PositionsSection.test.tsx`): Getreide sechs Preise, Futterzukauf Futtergerste, Erträge mit Quelle und Lizenz, nichts ohne Werte, nie eingesetzt (contracts/ui.md)
- [X] T034 [US3] Abschnitt „Referenzwerte“ mit Stand, Ablehnung, Hervorhebung nach zwei Monaten und Verlauf in `frontend/src/features/admin/SumLimitsPage.tsx` (+ Test)
- [ ] T035 [US3] Prüfung gegen echte Quellen (manuell, nicht im CI): aktuelles Telegramm mit `PriceTelegram` auslesen und mit dem PDF vergleichen; GENESIS-Tabelle `41241-0001` mit Token abrufen, Kennung, Spalten und Zuordnung bestätigen und die Fixture aus T028 danach angleichen (research R6, R11) — LfL am 2026-12-17 geprüft (research R7); GENESIS offen, bis der Token als Geheimnis in der Umgebung liegt

## Phase 6: Polish & Cross-Cutting

- [X] T036 [P] E2E `frontend/e2e/us33-erntewert.spec.ts` (US1-1, US1-7, US2-1 mit neuem Konto `e2e.87`), Konten in `.github/workflows/ci.yml` auf 87 erhöhen
- [X] T037 [P] Betrieb: Hosts, Schalter und Token in `docs/operations/maintenance.md`; Sammlungen in `docs/operations/atlas-rolle-veraapp.md`; R-21 (Einwilligung LfL, offen) in `docs/risk-acceptance.md`; `docs/release-notes.md` „Feature 014“
- [X] T038 [P] `specs/014-erntewert-berechnung/security-review.md` (T-E1 bis T-E11)
- [X] T039 SC-001: Erntewerte der Sicherung (10 Mandate) auf dem Rechner „buero“ nachrechnen und Ergebnis in `specs/014-erntewert-berechnung/security-review.md` bzw. Abnahme festhalten
- [X] T040 Gesamtprüfung: `../gradlew check` in `backend/`, `npm run check` und `npx vitest run` in `frontend/`

## Dependencies & Execution Order

- Phase 1 → Phase 2 → US1 → US2; US3 hängt nur von Phase 1 (T001–T003) ab und kann parallel zu US1/US2 laufen, T033 braucht T016.
- Innerhalb jeder Story: Test vor Umsetzung; Backend vor Frontend.
- Polish nach allen Stories.

## Parallel Example

- US1: T008, T014, T015 parallel nach T005.
- US3: T024, T026, T028 parallel; danach T025, T027, T029.

## Implementation Strategy

MVP = Phase 1–3 (US1): berechnete Erntewerte inklusive optierend. Danach US2 (Spanne, Hinweis),
dann US3 (Referenzwerte, Preisabruf bleibt bis zur Einwilligung der LfL ausgeschaltet). Ein PR
für das ganze Feature (Projektkonvention).

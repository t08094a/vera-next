# Tasks: Einzelstücke über 50.000 € mit jährlicher Abschreibung

**Input**: Design documents from `/specs/019-einzelstuecke-abschreibung/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#92](https://github.com/t08094a/vera-next/issues/92)

**Tests**: Pflicht nach Konstitution VI/VII (Test-First, alle Testschichten). Jede Aufgabe mit
„Test“ wird vor der zugehörigen Umsetzung geschrieben und muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Einzelstück erfassen, US2 Abschreibungsplan sehen, US3 Regeln in den
  Einstellungen pflegen (spec.md)

## Phase 1: Setup

- [X] T001 E2E-Seeds `e2e.%02g` bis 92 und `e2eadmin.%02g` bis 19 in .github/workflows/ci.yml
- [X] T002 OpenAPI 1.21.0 nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml, Frontend-Typen mit `cd frontend && npm run generate:api` erzeugen (die Typen in frontend/src/features/mandates/mandateFormValues.ts und positionsApi.ts kommen daraus)

## Phase 2: Foundational

**Purpose**: Regeln mit Voreinstellung lesbar (ohne Admin-Änderung) und die eine Rechenstelle des
Plans; beide brauchen US1 und US2 (research R3, R4).

- [X] T003 [P] Test `SingleItemRulesPeriod` und Auswahl der Fassung an einem Tag (Voreinstellung ab 01.01.1900 offen) in backend/src/test/java/de/vera/next/organisation/internal/SingleItemRulesPeriodTest.java (data-model.md: `SingleItemRulesPeriod.validFrom`, `SingleItemRulesPeriod.validUntil`, `SingleItemRulesPeriod.valueLimit`, `SingleItemRulesPeriod.outsideSharePercent`, `SingleItemRulesPeriod.depreciationPercent`, `SingleItemRulesPeriod.floor`)
- [X] T004 Veröffentlichte Schnittstelle `SingleItemRules` (`validOn(LocalDate)`, `today()`) in backend/src/main/java/de/vera/next/organisation/SingleItemRules.java; `SingleItemRulesPeriod` (data-model.md: alle Felder von `SingleItemRulesPeriod`) und `SingleItemRulesService` (liest Dokument `single_item_rules`, ohne Dokument Voreinstellung, Version 0) in backend/src/main/java/de/vera/next/organisation/internal/
- [X] T005 [P] Test `DepreciationPlanTest` in backend/src/test/java/de/vera/next/mandate/internal/DepreciationPlanTest.java: Beispiel 1 (140.000 €, erste Abschreibung 01.01.2022: sieben Zeilen, letzte 01.01.2028 6.000 € gekappt, 50.000 €, kumuliert 90.000 €) und Beispiel 2 (60.000 €: 54.000 €, dann 4.000 € gekappt auf 50.000 €) exakt; Betrag ≤ Untergrenze → keine Zeilen; Rundung HALF_UP auf Cent (z. B. 123.456,78 € × 10 %); Satz 100 %; Werte zum Stichtag vor, an und nach einem 1. Januar (data-model.md: Abschreibungsplan, Werte zum Stichtag)
- [X] T006 `DepreciationPlan` (Record mit Zeilen `from`, `amount`, `capped`, `insuredSum`, `precautionaryTotal`; `of(amount, firstDepreciationOn, rules)`; `cumulatedOn(LocalDate)`) mit Javadoc in backend/src/main/java/de/vera/next/mandate/internal/DepreciationPlan.java (research R4, FR-008, FR-010)

**Checkpoint**: `SingleItemRulesTest` und `DepreciationPlanTest` grün.

## Phase 3: User Story 1 – Einzelstück über der Wertgrenze erfassen (Priority: P1)

**Goal**: Einzelstück-Angaben an Positionen des Toten Inventars, „gewerblich“ am Mandat, Hinweis
„gehört nach 2c“.

**Independent Test**: In 2c eine Maschine mit 140.000 € anlegen: Abschnitt „Einzelstück“ mit
Bedingungen, „Erste Abschreibung zum“ und Zusatzangaben; bei 50.000 € keiner; in 2a mit
Bedingung Ja der Hinweis.

- [X] T007 [P] [US1] Test `SingleItemDetailsTest` (Werte für das Änderungsprotokoll unter `singleItem.*`, Zusatzfelder nur bei Art `GENERAL`) in backend/src/test/java/de/vera/next/mandate/internal/SingleItemDetailsTest.java (data-model.md: `SingleItemDetails.model`, `SingleItemDetails.yearOfManufacture`, `SingleItemDetails.registrationPlate`, `SingleItemDetails.serialNumber`)
- [X] T008 [US1] `SingleItemDetails` (data-model.md: alle Felder von `SingleItemDetails`) in backend/src/main/java/de/vera/next/mandate/internal/SingleItemDetails.java; Feld `singleItem` zuletzt in `Position` und `PositionDraft` mit `values()` (data-model.md: `Position.singleItem`) in backend/src/main/java/de/vera/next/mandate/internal/Position.java und PositionDraft.java; Feld `commercialOperation` zuletzt in `MandateContent` mit `values()` (data-model.md: `MandateContent.commercialOperation`) in backend/src/main/java/de/vera/next/mandate/internal/MandateContent.java; alle Konstruktoraufrufe in Code, Tests, Seedern nachziehen
- [X] T009 [P] [US1] Test Validierung in backend/src/test/java/de/vera/next/mandate/SingleItemValidationTest.java: `singleItem` außerhalb des Toten Inventars oder bei Betrag ≤ Wertgrenze → `NOT_ALLOWED`; fehlt über der Wertgrenze → `REQUIRED`; 2c mit Anzahl 2 → `SINGLE_ITEM_QUANTITY`; `firstDepreciationOn` fehlt in 2c → `REQUIRED`, 02.01. → `INVALID_DATE`, in 2a → `NOT_ALLOWED`; Zusatzfeld bei Kfz → `NOT_ALLOWED`; Anschaffung in der Zukunft → `INVALID_DATE`; Preis 0 → `OUT_OF_RANGE`; Kennzeichen/Nummer/Baujahr ungültig; böswillige Eingaben (Steuerzeichen, überlange Texte) (data-model.md: `Position.singleItem`, `Position.quantity`, `SingleItemDetails.firstDepreciationOn`, `SingleItemDetails.acquiredOn`, `SingleItemDetails.price`, `SingleItemDetails.model`, `SingleItemDetails.yearOfManufacture`, `SingleItemDetails.registrationPlate`, `SingleItemDetails.serialNumber`)
- [X] T010 [US1] Prüfregeln aus T009 mit `SingleItemRules.today()` in backend/src/main/java/de/vera/next/mandate/internal/validation/PositionValidator.java; `commercialOperation` (fehlt = Nein, nur boolean) in backend/src/main/java/de/vera/next/mandate/internal/validation/MandateInputValidator.java (research R7)
- [X] T011 [US1] API: `singleItem` in backend/src/main/java/de/vera/next/mandate/internal/web/PositionInput.java und PositionResponse.java, `commercialOperation` in MandateInput.java und MandateResponse.java; GET `/api/organisation/single-item-rules` (heute gültige Fassung, Rolle VERTRAUENSPERSON) in backend/src/main/java/de/vera/next/organisation/internal/web/OrganisationController.java (contracts/api.md)
- [X] T012 [US1] Integrationstest `MandateSingleItemIT` (Anlegen und Ändern mit `singleItem` und `commercialOperation`, Feldfehler über die API, Änderungsprotokoll mit `singleItem.*`, fremdes Mandat 404) in backend/src/test/java/de/vera/next/mandate/MandateSingleItemIT.java; GET der Regeln in `AuthorizationMatrixIT` (backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java)
- [X] T013 [P] [US1] Test in frontend/src/features/mandates/SingleItemFields.test.tsx und PositionForm.test.tsx: Abschnitt nur im Toten Inventar über der Wertgrenze (aus den Regeln), Bedingungen mit Anteil im Text, Nein vorausgewählt; in 2c „Erste Abschreibung zum“ vorbelegt (01.01. nach „gültig ab“ bzw. nach heute), Anzahl 1; Zusatzfelder nur bei „Allgemein“; Preis mit Hinweis netto bei optierend (018); Abschnitt verschwindet unter der Wertgrenze und es wird kein `singleItem` gesendet; Hinweis „gehört nach 2c“ in 2a/2b mit Bedingung Ja oder „gewerblich“; Feldfehler am Feld (contracts/ui.md)
- [X] T014 [US1] `SingleItemFields.tsx` neu und Einbindung in frontend/src/features/mandates/PositionForm.tsx; Typen und Regel-Abruf in frontend/src/features/mandates/positionsApi.ts und frontend/src/features/mandates/singleItemRulesApi.ts (neu) (data-model.md: `SingleItemDetails`-Felder; research R6)
- [X] T015 [P] [US1] Test und Umsetzung „Versicherungsbetrieb ist gewerblich“ (Ja/Nein, Nein vorausgewählt, bei Anlage und Bearbeitung) in frontend/src/features/mandates/MandateForm.test.tsx, MandateForm.tsx und mandateFormValues.ts (data-model.md: `MandateContent.commercialOperation`)
- [X] T016 [US1] Hinweis „gehört nach 2c“ im Abschnitt Positionen: Test und Umsetzung in frontend/src/features/mandates/PositionsSection.test.tsx und PositionsSection.tsx (FR-018)

**Checkpoint**: US1 vollständig; Einzelstücke werden gespeichert und geprüft.

## Phase 4: User Story 2 – Abschreibungsplan sehen (Priority: P1)

**Goal**: Plan je Einzelstück und Werte heute auf der Mandatsseite, aus dem Server berechnet.

**Independent Test**: Mandat mit Aufnahme 01.01.2021 und 140.000 € (gewerblich): Plan wie
Beispiel 1; 60.000 €: wie Beispiel 2; „gewerblich“ Nein → kein Plan.

- [X] T017 [US2] Test in backend/src/test/java/de/vera/next/mandate/MandateSingleItemIT.java: `depreciation` in der Antwort mit fester `Clock` (Beispiel 1 und 2, `today`-Werte, Gesamtsumme gleich); kein Plan bei Bedingung Nein, in 2a, nach Entfernen, Betrag ≤ Untergrenze; Fassung zum Datum der ersten Abschreibung trotz späterer Fassung (FR-011); gespeicherter Inhalt, Version und Änderungsprotokoll unverändert nach Stichtag (FR-012); Mandat mit Plan, dessen Vorsorge heute über 20 % liegt, liefert keinen anderen Hinweis als ohne Plan (US2 Szenario 5)
- [X] T018 [US2] Plan und Werte heute: `MandateDepreciation` (sammelt Pläne der Positionen, Fassung über `SingleItemRules.validOn`, Stichtag Europe/Berlin) in backend/src/main/java/de/vera/next/mandate/internal/MandateDepreciation.java; Feld `depreciation` in backend/src/main/java/de/vera/next/mandate/internal/web/MandateResponse.java (contracts/api.md: `Depreciation`; research R5; FR-006, FR-010, FR-013, FR-019)
- [X] T019 [P] [US2] Test in frontend/src/features/mandates/DepreciationPlan.test.tsx und MandateDetailPage.test.tsx: Tabelle je Plan mit „ab“, „Abschreibung“, „Versicherungssumme“, „in die Vorsorge (kumuliert)“, „(gekappt)“, heutige Zeile mit `aria-current="date"`; „heute: …“ bei 2c und 5; netto bei optierend; ohne `depreciation` kein Abschnitt; archiviertes Mandat zeigt den Plan nur lesbar; Hinweise 013 nur mit erfassten Werten (contracts/ui.md)
- [X] T020 [US2] `DepreciationPlan.tsx` neu und Einbindung in frontend/src/features/mandates/MandateDetailPage.tsx; Typ `depreciation` aus den erzeugten Typen (T002) über frontend/src/features/mandates/mandateFormValues.ts; Druck prüfen (frontend/src/print.css nur falls nötig)

**Checkpoint**: US1 und US2 vollständig; Beispiele 1 und 2 sichtbar.

## Phase 5: User Story 3 – Regeln in den Einstellungen pflegen (Priority: P2)

**Goal**: Administrator pflegt Wertgrenze, Anteil, Satz und Untergrenze mit Zeiträumen.

**Independent Test**: Als Administrator Satz ab einem künftigen 1. Januar auf 5 %: Verlauf zeigt
alten und neuen Stand; laufende Pläne unverändert.

- [X] T021 [P] [US3] Test `SingleItemRulesValidationTest` in backend/src/test/java/de/vera/next/organisation/SingleItemRulesValidationTest.java: Bereiche, eine Nachkommastelle, Untergrenze ≤ Wertgrenze (`FLOOR_ABOVE_LIMIT`), Überschneidung (`OVERLAP`), Lücke (`GAP`), letzter Zeitraum offen (`OPEN_END`), höchstens 50 Zeiträume, ungültige Formate (data-model.md: alle Felder von `SingleItemRulesPeriod`)
- [X] T022 [US3] `SingleItemRulesInput` und `SingleItemRulesValidation` in backend/src/main/java/de/vera/next/organisation/internal/; Ändern in `SingleItemRulesService` (Transaktion aus Dokument, Verlauf `SINGLE_ITEM_RULES` mit altem und neuem Stand, Ereignis `ORGANISATION_CHANGED` mit Feldgruppe, Version, unveränderter Stand schreibt nichts)
- [X] T023 [US3] GET und PUT `/api/admin/organisation/single-item-rules` (erneute Anmeldung ≤ 5 min, `STALE_VERSION`) in backend/src/main/java/de/vera/next/organisation/internal/web/AdminOrganisationController.java (contracts/api.md)
- [X] T024 [US3] Test `SingleItemRulesIT` in backend/src/test/java/de/vera/next/organisation/SingleItemRulesIT.java (Rolle, erneute Anmeldung, Version, Verlauf, Ereignis ohne Werte, Feldfehler); Admin-Endpunkte in `AuthorizationMatrixIT` (backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java)
- [X] T025 [P] [US3] Test in frontend/src/features/admin/SingleItemRulesPage.test.tsx: Zeiträume anzeigen, hinzufügen, ändern, entfernen, Speichern mit erneuter Anmeldung, Feldfehler je Zeile, „inzwischen geändert“ (contracts/ui.md)
- [X] T026 [US3] `SingleItemRulesPage.tsx` neu nach dem Muster von VatRatesPage.tsx, Navigation in frontend/src/features/admin/AdminNav.tsx, API in frontend/src/features/admin/adminApi.ts, Route in frontend/src/app/Router.tsx

**Checkpoint**: alle Stories vollständig.

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T027 [P] Aufbewahrung: `commercialOperation` und `positions.*.singleItem.*` pflichtig in backend/src/main/java/de/vera/next/mandate/internal/RetentionFields.java, beibehalten in MandateRetentionService.java; Tests in RetentionFieldsTest.java und ReduceIT.java (data-model.md: `MandateContent.commercialOperation`, `Position.singleItem`; research R8)
- [X] T028 [P] Export: `gewerblich` in backend/src/main/java/de/vera/next/export/internal/ExportFormat.java, `einzelstueck` in ExportPositions.java; Tests in ExportFormatContractTest.java und MandateExportIT.java (contracts/api.md: Export; FR-016)
- [X] T029 E2E `us38-einzelstueck-abschreibung.spec.ts` (Konto `e2e.92`: Mandat anlegen, Maschine 140.000 € in 2c mit „gewerblich“ Ja und erster Abschreibung in der Vergangenheit, Plan und Werte heute sichtbar, Druck; Position in 2a mit Bedingung → Hinweis; Administrator `e2eadmin.19`: Seite „Einzelstücke“ mit der Voreinstellung; das Ändern prüfen `SingleItemRulesIT` und `SingleItemRulesPage.test.tsx`); Route `/verwaltung/einzelstuecke` in backend/src/main/java/de/vera/next/web/internal/FrontendRoutes.java; Helfer `addWholeSumPositions` mit Anzahl, us30 mit 4 × 29.750 € in frontend/e2e/us38-einzelstueck-abschreibung.spec.ts
- [X] T030 [P] OpenAPI mit der Umsetzung abgleichen (Beschreibungen, Fehlercodes) in specs/001-mandatsverwaltung/contracts/openapi.yaml; `npm run check:api`
- [X] T031 [P] Doku: ADR docs/adr/0019-abschreibung-berechnet.md; Modul-READMEs backend/src/main/java/de/vera/next/mandate/README.md und organisation/README.md; Hinweise „ergänzt durch 019“ in specs/011-positionsarten-maschine-menge/spec.md (Out of Scope Einzelstück) und specs/013-pruefgrenzen-einzelwerte/spec.md (Hinweise nur erfasste Werte); docs/data-retention.md; Abschnitt „Feature 019“ in docs/release-notes.md
- [X] T032 Sicherheitsprüfung gegen T-A1 bis T-A8 aus plan.md in specs/019-einzelstuecke-abschreibung/security-review.md
- [X] T033 Volle Prüfung: `cd frontend && npm run check`, `cd backend && ../gradlew check`, ganze E2E-Suite auf frischem Stack (Konten bis `e2e.92`, Admins bis `e2eadmin.19`), Abläufe 4–8 aus specs/019-einzelstuecke-abschreibung/quickstart.md

## Dependencies & Execution Order

- T002 (OpenAPI und erzeugte Typen) vor allen Frontend-Aufgaben.
- Phase 1 → Phase 2 (T003 → T004; T005 → T006) → US1 → US2 → US3 → Polish.
- Test vor Umsetzung: T003→T004, T005→T006, T007→T008, T009→T010, T013→T014, T017→T018,
  T019→T020, T021→T022, T025→T026.
- T008 (Konstruktoren) vor allen weiteren Backend-Aufgaben von US1/US2 und vor T027, T028.
- US2 braucht US1 (gespeicherte Einzelstücke) und T006. US3 braucht nur T004; kann nach Phase 2
  parallel zu US1/US2 laufen, berührt aber `organisation`-Dateien aus T004.
- T029 braucht US1–US3.

## Parallel Examples

```text
Phase 2: T003 SingleItemRulesTest | T005 DepreciationPlanTest
US1:     T007 SingleItemDetailsTest | T009 PositionValidationTest | T013 SingleItemFields.test | T015 MandateForm
US2:     T019 DepreciationPlan.test (nach T018 nur für Typen)
US3:     T021 SingleItemRulesValidationTest | T025 SingleItemRulesPage.test
Polish:  T027 Aufbewahrung | T028 Export | T030 OpenAPI | T031 Doku
```

## Implementation Strategy

MVP = Phase 2 + US1 + US2: Einzelstücke erfassen und den Plan mit Voreinstellung sehen
(Beispiele 1 und 2). Danach US3 (Regeln pflegen), dann Aufbewahrung, Export, E2E und Doku. Ein
PR für das ganze Feature; keine Bestandsdaten, daher kein Schritt vor dem Einspielen.

# Tasks: Auswahllisten für Versicherungspositionen

**Input**: Design documents from `/specs/037-auswahllisten-positionen/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md),
[contracts/](contracts/)

**Tests**: Pflicht (Constitution VI): In jeder Phase zuerst der fehlschlagende Test.

Pfade: `BE` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FE` = `frontend/src`.

## Phase 1: Setup

- [X] T001 Modul `catalog` anlegen (`BE/catalog/package-info.java`, `BE/catalog/README.md`) und in `BT/ModuleStructureTest.java` sowie `specs/001-mandatsverwaltung/contracts/modules.md` eintragen
- [X] T002 [P] ADR `docs/adr/0034-katalog-der-positionsvorlagen.md` schreiben (R1, R3, R6)

## Phase 2: Foundational (Regeln und gemeinsame Bausteine)

- [X] T003 Test `BT/mandate/internal/validation/PositionTemplateRulesTest.java`: jedes Feld und jede Regel über Felder hinweg aus contracts/api.md, mitgelieferte Liste mit 378 Einträgen ohne „Sonstiges“, Kopfzeilen und Doppel, jede davon besteht `check`; kein Titel hat mehr als 20 Treffer in der Liste (SC-002)
- [X] T004 `BE/mandate/TemplateProperties.java`, `TemplateRules.java`, `LegacyTemplate.java` veröffentlichen und in `BE/mandate/internal/PositionTemplateRules.java` umsetzen (Regeln: data-model.md `position_templates.insuredSum`, `.group`, `.title`, `.kind`, `.machineType`, `.vehicleType`, `.cropType`, `.measureUnit`); Liste aus `BE/mandate/internal/legacy/LegacyArticleMapping.java`
- [X] T005 [P] `UsageKind.TEMPLATE_CHANGE` (`BE/shared/UsageKind.java`, `BE/web/internal/MongoUsageLimiter.java`, 500 je Tag; data-model.md `usage_limits.TEMPLATE_CHANGE`) mit Test in `BT/web/internal/`
- [X] T006 [P] `SecurityEventType.POSITION_TEMPLATES_CHANGED` (`BE/audit/SecurityEventType.java`, README `audit`) mit Test
- [X] T007 Rechte der Rolle `veraApp` für beide Sammlungen in `deploy/mongodb/app-role.js` und `docs/operations/atlas-rolle-veraapp.md` (lesen, einfügen; `position_templates` auch ändern; kein Löschen), vorhandene Rollenprüfung in `BT` erweitern

## Phase 3: User Story 2 - Katalog pflegen (P1)

**Ziel**: Administratoren legen Vorlagen an, ändern, ziehen zurück und nehmen wieder auf; alle Vertrauenspersonen lesen sie.

**Unabhängiger Test**: Vorlage über die Schnittstelle anlegen, ändern, zurückziehen, aufnehmen; Liste nach jedem Schritt lesen.

US2 kommt vor US1, weil die Auswahl einen Katalog braucht.

- [X] T008 [US2] Test `BT/catalog/TemplateAdministrationIT.java`: Anlegen, Ändern ohne und mit Unterschied, Zurückziehen, Aufnehmen, `DUPLICATE` (auch gleichzeitig), `STALE_VERSION`, `NOT_ACTIVE`, 404, `TOO_MANY`, Verlauf, Ereignis ohne Titel, Mengengrenze, keine Spuren bei Fehlern, 403 für Vertrauenspersonen; `AuthorizationMatrixIT` um die neuen Adressen ergänzen
- [X] T009 [US2] Ablage `BE/catalog/internal/StoredTemplate.java`, `TemplateStore.java`, `TemplateIndexes.java` (data-model.md `position_templates._id`, `.activeKey`, `.active`, `.version`, `.updatedAt`, `.legacyArticleId`)
- [X] T010 [US2] Verlauf `BE/catalog/internal/TemplateHistory.java` (data-model.md `position_template_history.occurredAt`, `.userId`, `.userName`, `.action`, `.title`, `.count`, `.changes`, `.expiresAt`)
- [X] T011 [US2] Dienst `BE/catalog/internal/TemplateAdministration.java`: Rolle, Mengengrenze, Prüfung, Änderung, Verlauf und Ereignis in einer Transaktion
- [X] T012 [US2] `BE/catalog/internal/web/AdminTemplateController.java`, `TemplateController.java`, `TemplateRequests.java`, `TemplateViews.java` nach contracts/api.md
- [X] T013 [US2] `specs/001-mandatsverwaltung/contracts/openapi.yaml` 1.38.0 (Katalog, Position, Ereignistyp), `FE/shared/api/schema.d.ts` mit `npm run generate:api` erzeugen, Vertragstests anpassen
- [X] T014 [US2] Test `FE/features/admin/PositionTemplatesPage.test.tsx` nach contracts/ui.md
- [X] T015 [US2] `FE/features/admin/PositionTemplatesPage.tsx`, `positionTemplatesApi.ts`, gemeinsame Beschriftungen in `FE/features/mandates/positionTemplates.ts`, je ein Eintrag in `FE/app/Router.tsx`, `FE/features/admin/AdminNav.tsx`, `BE/web/internal/FrontendRoutes.java`

## Phase 4: User Story 1 - Position aus der Liste anlegen (P1) 🎯 MVP mit Phase 3

**Ziel**: Vorlage suchen, wählen, ergänzen, speichern; die Position merkt sich die Vorlage.

**Unabhängiger Test**: Mit einem Katalog aus wenigen Vorlagen eine Position anlegen und `templateId` prüfen.

- [X] T016 [US1] Test `BT/mandate/PositionTemplateIT.java`: gültige, zurückgezogene, erfundene und falsch geformte ID beim Anlegen; Ändern behält die Herkunft, abweichende ID `NOT_ALLOWED`; Änderung am Katalog lässt Mandat und Version gleich; Protokoll; Unit-Tests für Kürzung, Versionsvergleich und Export
- [X] T017 [US1] Port `BE/mandate/PositionTemplates.java`, `BE/catalog/internal/TemplateDirectory.java`; `templateId` (data-model.md `Position.templateId`) in `BE/mandate/internal/Position.java`, `PositionDraft.java`, `MandatePositions.java`, `validation/PositionValidator.java`, `web/PositionInput.java`, `web/PositionResponse.java`
- [X] T018 [US1] Folgen der Herkunft: `BE/mandate/internal/RetentionFields.java`, `VersionChanges.java`, `MandateRetentionService.java`, Vollexport `BE/mandate/internal/MandateExportService.java`, `BE/export/internal/ExportPositions.java`, `specs/005-export-finanzbehoerde/contracts/export-format.md`
- [X] T019 [P] [US1] Tests `FE/features/mandates/positionTemplates.test.ts` (Suche, Bereich, Ausfüllen, Gruppe; genaue Titel zuerst) und `PositionTemplatePicker.test.tsx` (Bedienung, Ansage, leer, Ladefehler)
- [X] T020 [US1] `FE/features/mandates/positionTemplates.ts`, `PositionTemplatePicker.tsx`, Einbau in `PositionForm.tsx` und `PositionsSection.tsx` mit Tests nach contracts/ui.md
- [ ] T021 [US1] Nach dem Merge von PR 175: `templateId` in `FE/features/drafts/draftFields.ts` und `draft-fields.json` mit Test, damit ein fortgesetzter Entwurf die Vorlage behält

## Phase 5: User Story 3 - Liste des Altsystems übernehmen (P2)

**Ziel**: Der Katalog lässt sich in einem Schritt mit 378 Vorlagen füllen.

**Unabhängiger Test**: Übernahme zweimal ausführen und Anzahl vergleichen.

- [X] T022 [US3] Test `BT/catalog/LegacyListIT.java`: 378 neue, zweiter Aufruf 0, geänderte und zurückgezogene bleiben, gleichnamige eigene Vorlage wird nicht verdoppelt, ein Verlaufseintrag mit Anzahl, `TOO_MANY` ohne Teilübernahme
- [X] T023 [US3] Übernahme in `BE/catalog/internal/TemplateAdministration.java` (`adoptLegacyList`) mit `LegacyList.java` und Endpunkt; Schaltfläche mit Rückfrage in `FE/features/admin/PositionTemplatesPage.tsx` mit Test

## Phase 6: User Story 4 - Übernommene Mandate verknüpfen (P3, nach PR 175)

**Ziel**: Positionen übernommener Mandate kennen ihre Vorlage.

**Unabhängiger Test**: Liste übernehmen, künstliche Datei importieren, `templateId` prüfen.

- [ ] T024 [US4] Tests in `BT/mandate/internal/legacy/LegacyMandateMapperTest.java` und `BT/mandate/LegacyImportIT.java`: mit und ohne passende Vorlage
- [ ] T025 [US4] `BE/mandate/internal/legacy/LegacyMandateMapper.java` setzt `templateId` über `PositionTemplates.idsByLegacyArticle` (R8)

## Phase 7: Polish

- [X] T026 E2E `frontend/e2e/us57-auswahllisten.spec.ts` (Konten e2e.129, e2e.130, e2eadmin.27) mit Prüfung der Barrierefreiheit und 320 Bildpunkten; Endwerte 131 und 28 in `.github/workflows/ci.yml`
- [X] T027 [P] READMEs `BE/catalog`, `BE/mandate`, `BE/audit`, `BE/shared`; `docs/data-retention.md`, `docs/operations/security-inventory.md`, `docs/release-notes.md`; Hinweise in Spec 010, 015, 016, 024
- [X] T028 SC-004 mit 2.000 Vorlagen messen: `FE/features/mandates/positionTemplates.test.ts`
- [X] T029 Sicherheitsprüfung nach T-V1 bis T-V8 in `specs/037-auswahllisten-positionen/security-review.md`
- [ ] T030 `./gradlew -p backend check`, `npm run check`, Abdeckung neuer Zeilen mit `.github/scripts/new-coverage.py`, [quickstart.md](quickstart.md)

## Abdeckung der Anforderungen

| Anforderung | Aufgaben | Anforderung | Aufgaben |
|-------------|----------|-------------|----------|
| FR-001, FR-002 | T003, T004 | FR-012 | T008, T011, T012 |
| FR-003, FR-004 | T008, T009, T011 | FR-013 | T008, T016, T026 |
| FR-005, FR-006, FR-007 | T019, T020, T026 | FR-014, FR-015 | T006, T008, T010, T011 |
| FR-008 | T019, T020, T026 | FR-016 | T003, T004, T022, T023 |
| FR-009 | T016, T017 | FR-017 | T024, T025 |
| FR-010 | T018, T020 | FR-018 | T003, T004, T015 |
| FR-011 | T016, T018 | FR-019 | T005, T008 |
| SC-001, SC-003 | T016, T026 | SC-002, SC-004, SC-005 | T003, T028, T008 |

## Dependencies & Execution Order

- Phase 1 und 2 vor allem anderen. US2 (Phase 3) vor US1 und US3; US1 und US3 sind danach unabhängig; US4 braucht US3 und PR 175.
- T021, T024 und T025 warten auf den Merge von PR 175. Alles andere hängt nicht daran.
- Innerhalb einer Phase: Test, Ablage, Dienst, Schnittstelle, Oberfläche.

## Parallel Example

T002, T005 und T006 berühren verschiedene Dateien. T019 kann neben T017 und T018 laufen.

## Implementation Strategy

MVP: Phasen 1 bis 4 (Katalog von Hand gepflegt, Auswahl im Formular). Danach Übernahme der Liste (US3), zuletzt die Verknüpfung alter
Mandate (US4) und der Entwurf (T021) nach PR 175.

## Phase 8: Convergence

- [X] T031 Verweise auf die Anforderung in `BE/catalog/internal/TemplateDirectory.java`, `BE/mandate/internal/MandatePositions.java` und `BE/mandate/internal/PositionDraft.java` berichtigen (FR-009 statt FR-008) per FR-009 (partial)

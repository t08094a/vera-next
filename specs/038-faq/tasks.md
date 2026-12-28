# Tasks: Häufige Fragen (FAQ) in VERA

**Input**: Design documents from `/specs/038-faq/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/

**Tests**: Pflicht (Prinzip VI): Der Test entsteht vor der Umsetzung und schlägt zuerst fehl.

**Kurzformen**: BE = `backend/src/main/java/de/vera/next`, BT = `backend/src/test/java/de/vera/next`, FE = `frontend/src/features`

## Phase 1: Setup

- [X] T001 OpenAPI 1.39.0 nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml, danach `npm run generate:api` in frontend/

## Phase 2: Foundational

**Zweck**: Einträge, ihre Prüfung und die mitgelieferten Fragen; beide Stories brauchen sie.

- [X] T002 [P] Test der Prüfung in BT/organisation/internal/FaqValidationTest.java: jede Grenze und jeder Fehlercode aus data-model.md
- [X] T003 `FaqEntry`, `FaqInput` und `FaqValidation` in BE/organisation/internal/ nach data-model.md `Häufige Fragen.entries`, `entries.topic`, `entries.question`, `entries.answer`, `version`
- [X] T004 Test der mitgelieferten Fragen in BT/organisation/internal/FaqDefaultsTest.java: Themen und Fragen aus FR-012, gültig nach T003, keine einstellbaren Werte (FR-013), Hinweis auf Steuerberatung (FR-014)
- [X] T005 Texte in backend/src/main/resources/organisation/faq.json und `FaqDefaults` in BE/organisation/internal/ (research R3, R8)

**Checkpoint**: Prüfung und mitgelieferte Fragen stehen.

## Phase 3: User Story 1 – Antwort auf eine häufige Frage finden (P1)

**Goal**: Vertrauenspersonen lesen die Fragen nach Themen geordnet.

**Independent Test**: Ohne jede Einstellung „Häufige Fragen“ öffnen und jede Frage aufklappen.

- [X] T006 [P] [US1] Test des Lesens in BT/organisation/FaqIT.java (mitgelieferte Fragen, 401, 403) und Operation `getFaq` in BT/security/AuthorizationMatrixIT.java
- [X] T007 [US1] `FaqService.current`, `FaqController` mit `GET /api/organisation/faq`, `OrganisationCollections.FAQ_ID` in BE/organisation/internal/
- [X] T008 [P] [US1] Test der Seite in FE/faq/FaqPage.test.tsx: Themen, zugeklappt, Text mit `<b>`, leer, Fehler, Verweis auf die Geschäftsstelle; Menüpunkt je Rolle in frontend/src/app/Layout.test.tsx
- [X] T009 [US1] `FaqPage` und `faqApi` in FE/faq/, Menüpunkt und Route in frontend/src/app/, Adresse in BE/web/internal/FrontendRoutes.java und in den offenen Seiten von BE/identity/internal/SecurityConfiguration.java, Test in BT/security/HttpSurfaceIT.java

**Checkpoint**: Die mitgelieferten Fragen sind lesbar.

## Phase 4: User Story 2 – Fragen und Antworten pflegen (P1)

**Goal**: Administratoren pflegen die Liste mit Verlauf.

**Independent Test**: Hinzufügen, ändern, verschieben, entfernen, speichern; Ergebnis als Vertrauensperson und Verlauf ansehen.

- [X] T010 [P] [US2] Test des Änderns in BT/organisation/FaqIT.java: gespeichert und sofort lesbar, Verlauf nach data-model.md (hinzugefügt, geändert, entfernt, nur Reihenfolge), Ereignis ohne Text, bei fehlgeschlagenem Ereignis bleibt alles beim Alten, ohne Unterschied, leere Liste, ohne erneute Anmeldung, veraltet, ungültig, unbekanntes Feld, größte erlaubte Liste unter 64 KB; `getAdminFaq` und `changeFaq` in BT/security/AuthorizationMatrixIT.java
- [X] T011 [US2] `FaqService.change` mit `OrganisationService.replaceSetting`, `GET` und `PUT /api/admin/organisation/faq` in BE/organisation/internal/, `ReauthenticationAdvice` erweitert
- [X] T012 [P] [US2] Test der Verwaltungsseite in FE/admin/FaqAdminPage.test.tsx: hinzufügen, ändern, verschieben, entfernen, Fokus, Fehler am Feld, veraltet, erneute Anmeldung, Hinweis zu Namen, Nachfrage beim Verlassen
- [X] T013 [US2] `FaqAdminPage` und `organisationApi` in FE/admin/, Meldungen in `useRuleSetting`, Verlaufstext in `OrganisationPage`, Eintrag in `AdminNav`, Route in frontend/src/app/ und BE/web/internal/FrontendRoutes.java

**Checkpoint**: Pflege wirkt auf die Seite der Vertrauenspersonen.

## Phase 5: Polish & Cross-Cutting

- [X] T014 E2E frontend/e2e/us58-haeufige-fragen.spec.ts (US1, US2, Darstellung und Barrieren beider Seiten ab 320 Bildpunkten), Verwaltungsseite in us51-erscheinungsbild-verwaltung.spec.ts, Konten in .github/workflows/ci.yml
- [X] T015 [P] BE/organisation/README.md, docs/data-retention.md, docs/release-notes.md
- [X] T016 security-review.md mit Nachweis je Bedrohung (plan.md T-F1 bis T-F7) in specs/038-faq/
- [X] T017 `./gradlew -p backend check`, `cd frontend && npm run check`, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py

## Dependencies

- T001 vor allen Aufgaben der Oberfläche. T002 bis T005 vor beiden Stories.
- US2 baut auf Service und Controller aus T007 auf. Die Oberflächen T009 und T013 sind unabhängig.
- T014 bis T017 zuletzt.

## Parallel Example

T006 und T008 (US1), T010 und T012 (US2) betreffen verschiedene Dateien.

## Implementation Strategy

MVP ist US1 mit den mitgelieferten Fragen; US2 folgt im selben PR, weil Jochen die Pflege in VERA entschieden hat.

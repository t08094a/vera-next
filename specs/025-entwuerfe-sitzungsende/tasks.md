# Tasks: Eingaben als Entwurf auf dem Server sichern

**Input**: Design documents from `/specs/025-entwuerfe-sitzungsende/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#64](https://github.com/t08094a/vera-next/issues/64)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen
Umsetzung geschrieben und muss zuerst fehlschlagen. Jede Prüfregel braucht Negativ- und
Angriffsfälle (Konstitution II).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Eingaben überstehen das Sitzungsende (P1)
  - US2: Meine Entwürfe sehen und löschen (P1)
  - US5: Kein Zugriff anderer, Aufbewahrung wie das Mandat (P2)
  - US3: Warnung vor dem Sitzungsende (P2)
  - US4: Ungespeicherte Änderungen kenntlich machen (P3)

## Phase 1: Setup

- [X] T001 [P] OpenAPI 1.28.0 nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml:
  - Endpunkte unter `/api/drafts`.
  - Schemas `DraftForm`, `DraftValues`, `DraftInput`, `DraftState`, `DraftSummary`, `Draft` mit `unchangedDays`.
  - `count` mit `newMandates`; Körper von `POST /api/drafts/{id}/saved`.
  - Codes `DRAFT_TOO_LARGE`, `TOO_MANY_DRAFTS`.
  - `AuthState` um `sessionEndsAt` und `previousSessionExpired`.
  - Danach die Typen mit `cd frontend && npm run generate:api` erzeugen.
- [X] T002 [P] Rechte der Datenbankrollen für die Sammlung `mandate_drafts` nach data-model.md (Rechte der Datenbankrollen) in deploy/mongodb/app-role.js, deploy/mongodb/retention-role.js und deploy/mongodb/maintenance-role.js; Test in backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java (App darf alles Nötige, Aufbewahrung nur `find`/`remove`, Wartung nur `find`/`update`)
- [X] T003 [P] Neue Typen:
  - `UsageKind.DRAFT_SAVE` (1.200 je Stunde und Konto, fest; spec FR-010) in backend/src/main/java/de/vera/next/shared/UsageKind.java und backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java.
  - `SecurityEventType.DRAFT_NOT_ACCESSIBLE` (Details nur Kennung des Entwurfs, keine Werte; spec FR-016) in backend/src/main/java/de/vera/next/audit/.
  - Liste in backend/src/test/java/de/vera/next/audit/SecurityEventLogIT.java ergänzen.

## Phase 2: Foundational

**Purpose**: Positivliste, Formularziel, Speicherung und Verschlüsselung, die alle Stories brauchen.

- [X] T004 [P] Positivliste der Formularwerte als gemeinsame Quelle `backend/src/main/resources/mandate/draft-fields.json`:
  - Inhalt: Formular → Feld → Typ (`text`/`multiline`/`bool`) → Höchstlänge.
  - Höchstlängen wie beim Speichern, sonst 40 Zeichen.
  - Grundlage: data-model.md (Formularwerte, `mandate_drafts.form`) und research R3.
  - Test `DraftFormTest` und Umsetzung `DraftForm` in backend/src/main/java/de/vera/next/mandate/internal/draft/, Prüfregeln:
    - unbekanntes Feld wird abgewiesen
    - zu lang wird abgewiesen
    - Steuerzeichen werden abgewiesen
    - Zeilenumbruch nur in `multiline`-Feldern
    - Pfadschlüssel `sums.<Summe>` nur mit bekannten Summen
    - Wahrheitswerte nur bei `bool`
    - höchstens 80 Felder
    - Klartext höchstens 32 KB (`DRAFT_TOO_LARGE`)
    - fachliche Regeln werden nicht angewendet (spec FR-010)
- [X] T005 [P] Test `DraftTargetTest` und Umsetzung `DraftTarget` in backend/src/main/java/de/vera/next/mandate/internal/draft/ (data-model.md: `mandate_drafts.targetKey`, `mandate_drafts.mandateId`, `mandate_drafts.objectId`):
  - `targetKey` je Formular, mit `new` für neue Objekte und neue Mandate.
  - `mandateId` ist Pflicht außer bei `MANDATE_CREATE`; `objectId` ist bei `MANDATE_*` verboten.
  - Bindung nach dem Speichern: aus `new` wird das Ziel wie beim Bearbeiten (spec FR-003).
- [X] T006 `DraftDocument`, `DraftStore` und `DraftProtection` in backend/src/main/java/de/vera/next/mandate/internal/draft/:
  - Felder nach data-model.md: `mandate_drafts._id`, `.accountId`, `.form`, `.mandateId`, `.objectId`, `.targetKey`, `.baseVersion`, `.state`, `.dataKey`, `.values`, `.label`, `.createdAt`, `.savedAt`, `.boundAt`.
  - Indizes: eindeutig (`accountId`, `targetKey`), (`accountId`, `savedAt` absteigend), (`mandateId`); angelegt in backend/src/main/java/de/vera/next/mandate/internal/MandateIndexes.java.
  - Store-Methoden: Ersetzen mit Wiederholung bei Schlüsselkonflikt, `countOf(accountId)`, `removeAllOf(mandateId)`.
  - `DraftProtection`: eigener Datenschlüssel je Entwurf, Kontext `("mandate_drafts", id)`, `values` und `label` verschlüsselt (research R2, spec FR-015).
  - Unit-Test `DraftProtectionTest`: Chiffretext lässt sich nicht in einen anderen Entwurf verschieben.

**Checkpoint**: Positivliste, Ziel und Verschlüsselung grün, auch mit Angriffsfällen.

## Phase 3: User Story 1 – Eingaben überstehen das Sitzungsende (Priority: P1) 🎯 MVP

**Goal**: Formulare sichern laufend; nach erneuter Anmeldung geht es mit „Entwurf fortsetzen“
weiter, auch auf einem anderen Gerät.

**Independent Test**: Mandatsformular ausfüllen, ohne zu speichern; Sitzung beenden; im privaten
Fenster anmelden; VERA öffnet das Formular mit „Entwurf fortsetzen“, alle Werte sind wieder da.

- [X] T007 [P] [US1] Tests in backend/src/test/java/de/vera/next/mandate/DraftServiceIT.java:
  - Sichern und Ersetzen: ein Entwurf je Ziel, zwei Tabs (zuletzt gesichert gilt), Lesen mit entschlüsselten Werten.
  - Stand des Mandats: `baseVersion` bleibt bis `saved`; `mandateChanged` nach Speichern am Mandat.
  - `saved`: setzt `SAVED`; die nächste Sicherung setzt wieder `OPEN`.
  - Bindung nach dem Speichern eines neuen Mandats, Gebäudes, einer neuen Position und Gruppe: neues `targetKey`, `boundAt`, Platz für ein weiteres neues Objekt frei (spec FR-003).
  - Grenzen: 32 KB, 500 Entwürfe (`TOO_MANY_DRAFTS`), Nutzungsgrenze `DRAFT_SAVE` mit `429` und `USAGE_LIMIT_EXCEEDED`.
  - Archiviertes Mandat → `409 ARCHIVED`.
  - Abgewiesene Prüfung → `422`; das Ereignis `INPUT_REJECTED` höchstens einmal je Konto, Ziel und Stunde (spec FR-010).
  - Kein Eintrag im Änderungsprotokoll; das Mandat bleibt unverändert (spec FR-017).
- [X] T008 [US1] `DraftService` (Sichern, Lesen, `saved` mit Bindung, abgeleitete Zustände, `mandateChanged`) in backend/src/main/java/de/vera/next/mandate/internal/draft/DraftService.java:
  - Zugriff: Mandat über das Repository mit Zuständigkeitsfilter, Objekt muss zum Mandat gehören.
  - Zustände nach data-model.md: abgeleiteter Zustand und `mandate_drafts.state`.
  - Grenzen nach data-model.md (Grenzen).
  - research R4, R9; spec FR-002, FR-003, FR-007, FR-008, FR-010.
  - Neue Abhängigkeiten in backend/src/test/java/de/vera/next/mandate/MandateModuleTest.java berücksichtigen (Mocks), ebenso backend/src/test/java/de/vera/next/identity/IdentityModuleTest.java für T010.
- [X] T009 [US1] `DraftController` für `PUT /api/drafts`, `GET /api/drafts/{id}` und `POST /api/drafts/{id}/saved` in backend/src/main/java/de/vera/next/mandate/internal/draft/web/:
  - nur Rolle Vertrauensperson mit vollständiger Anmeldung
  - Antworten nach contracts/api.md
  - Einträge in backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java und HttpSurfaceIT.java
- [X] T010 [P] [US1] Sitzungsangaben in `identity` (research R5, R6; data-model.md: Konto `lastLogoutAt`, Sitzung `vera.login.previousExpired`):
  - Abmelden speichert `lastLogoutAt`.
  - Die Anmeldung setzt `previousExpired`, wenn es eine vorige Anmeldung gibt und danach keine Abmeldung.
  - `AuthState` in `AUTHENTICATED` liefert `sessionEndsAt` (Anmeldung + 8 h) und `previousSessionExpired`.
  - Betroffene Dateien: backend/src/main/java/de/vera/next/identity/internal/AuthFlow.java, LoginSession.java, Account.java, AccountRepository.java.
  - Tests in backend/src/test/java/de/vera/next/identity/SessionLifetimeIT.java: nach Abmelden `false`, ohne Abmelden `true`, `sessionEndsAt` korrekt.
- [X] T011 [P] [US1] `draftsApi.ts` (Sichern, Lesen, `saved`, Liste, Anzahl, Löschen) in frontend/src/features/drafts/ mit Test `draftsApi.test.ts`
- [X] T012 [US1] Hook `useDraft(target, values, baseVersion)` in frontend/src/features/drafts/useDraft.ts (research R7; spec FR-002):
  - Sichern nach 2 s Pause; höchstens eine Anfrage zugleich, danach mit dem neuesten Stand.
  - Wiederholung bei der nächsten Änderung, spätestens nach 30 s.
  - `flush()`, `markSaved(bound?)`, `discard()`.
  - Keine Sicherung ohne Änderung.
  - `beforeunload` nur, solange eine Sicherung aussteht (spec FR-014).
  - Antwort auf das Ereignis „harte Grenze“: sofort sichern.
  - Test `useDraft.test.ts` mit gefälschter Uhr.
- [X] T013 [P] [US1] Komponenten in frontend/src/features/drafts/ nach contracts/ui.md, jeweils mit Test:
  - `DraftStatus`: Statuszeile.
  - `DraftOffer`: Fortsetzen oder Verwerfen, Fokus, Hinweis bei `mandateChanged`.
  - `DraftDifference`: Rahmen und „Gespeichert: …“ über `aria-describedby`, verschwindet bei Änderung (spec FR-004, FR-008).
- [X] T014 [P] [US1] Abbildung `toDraftValues` und `fromDraftValues` je Formular in frontend/src/features/drafts/draftFields.ts:
  - Rundlauf-Test je Formular (Werte → Entwurf → Werte gleich).
  - Abgleich mit backend/src/main/resources/mandate/draft-fields.json: gleiche Feldnamen, Längen im Frontend nicht größer (research R3).
  - Test `draftFields.test.ts`.
- [X] T015 [US1] Einbau in `MandateForm` für Anlegen und Bearbeiten:
  - Betroffene Dateien: frontend/src/features/mandates/MandateForm.tsx, MandateCreatePage.tsx, MandateEditPage.tsx.
  - Angebot beim Öffnen und Fortsetzen über `?entwurf=<id>`; der Parameter wird danach entfernt (research R8).
  - Nach dem Speichern `markSaved`, beim Anlegen mit Bindung an das neue Mandat.
  - „Mandat anlegen“ bietet bei offenem Entwurf für ein neues Mandat zuerst Fortsetzen oder Verwerfen an (spec FR-003).
  - Tests in den vorhandenen Testdateien der drei Komponenten.
- [X] T016 [US1] Einbau in die Dialoge für Gebäude, Position und Positionsgruppe:
  - Betroffene Dateien: frontend/src/features/mandates/BuildingForm.tsx, PositionForm.tsx, PositionGroupForm.tsx.
  - `PositionsSection.tsx` öffnet bei `?entwurf=<id>` den passenden Dialog mit den Werten des Entwurfs.
  - Nach dem Speichern `markSaved` mit Bindung an das neue Objekt.
  - Tests in den vorhandenen Testdateien.
- [X] T017 [US1] Rückkehr nach der Anmeldung (spec FR-005; research R5):
  - Bei `previousSessionExpired` holt das Frontend den neuesten Entwurf im Zustand `OPEN`, der nach `previousLogin.at` gesichert wurde, und navigiert zu seinem Formular.
  - Beendet das Frontend die Sitzung selbst, führt `navigation.toLogin` auf `/anmelden?grund=abgelaufen`, und `LoginPage` zeigt den Text aus contracts/ui.md.
  - Betroffene Dateien: frontend/src/app/SessionContext.tsx, frontend/src/shared/api/client.ts, frontend/src/features/auth/LoginPage.tsx.
  - Tests in den zugehörigen Testdateien, auch dass nur Kennungen in der Adresse stehen.

**Checkpoint**: Eingaben überstehen das Sitzungsende; die Rückkehr ins Formular funktioniert.

## Phase 4: User Story 2 – Meine Entwürfe sehen und löschen (Priority: P1)

**Goal**: Übersicht mit Zustand, Fortsetzen und Löschen; Hinweis nach der Anmeldung.

**Independent Test**: Zwei Entwürfe zu verschiedenen Mandaten; Hinweis mit Anzahl; einen fortsetzen,
den anderen löschen; die Liste zeigt danach nur den fortgesetzten.

- [X] T018 [P] [US2] Tests in backend/src/test/java/de/vera/next/mandate/DraftServiceIT.java:
  - Liste neueste zuerst mit Nummer, Name, Gegenstand und Zustand.
  - `unchangedDays` nur bei nie gespeichertem neuem Mandat; Name aus dem verschlüsselten `label`.
  - Anzahl mit `newMandates`.
  - Löschen genau eines Entwurfs; die übrigen bleiben (spec FR-006).
- [X] T019 [US2] `GET /api/drafts`, `GET /api/drafts/count` und `DELETE /api/drafts/{id}`:
  - Dienst in backend/src/main/java/de/vera/next/mandate/internal/draft/DraftService.java, Controller in web/DraftController.java.
  - Felder nach data-model.md: `mandate_drafts.label`, `mandate_drafts.savedAt`.
  - Einträge in AuthorizationMatrixIT und HttpSurfaceIT.
- [X] T020 [P] [US2] Seite `DraftsPage` unter `/entwuerfe` nach contracts/ui.md mit Test `DraftsPage.test.tsx` in frontend/src/features/drafts/:
  - Tabelle mit Zuständen, „Fortsetzen“ nur bei offen oder gespeichert.
  - „Löschen“ mit Bestätigung; leerer Zustand.
  - Route in frontend/src/app/Router.tsx; Seite `/entwuerfe` in backend/src/main/java/de/vera/next/identity/internal/SecurityConfiguration.java und in backend/src/main/java/de/vera/next/web/internal/FrontendRoutes.java.
  - Menüpunkt mit Anzahl.
- [X] T021 [US2] Hinweis nach der Anmeldung mit Anzahl und eigener Nennung neuer Mandate (spec FR-005, contracts/ui.md) auf der Startseite der Vertrauensperson (frontend/src/features/mandates/MandateListPage.tsx) mit Test

**Checkpoint**: US1 und US2 bilden den nutzbaren Kern.

## Phase 5: User Story 5 – Kein Zugriff anderer, Aufbewahrung wie das Mandat (Priority: P2)

**Goal**: Nur das eigene Konto sieht Entwürfe; sie folgen der Aufbewahrung des Mandats.

**Independent Test**: Konto B versucht jeden Zugriff auf den Entwurf von Konto A; Mandat durchläuft
die Stufen aus 004; nach jeder Stufe ist der Entwurf im erwarteten Zustand oder gelöscht.

- [X] T022 [P] [US5] Test `DraftAccessIT` in backend/src/test/java/de/vera/next/mandate/ (spec FR-016, plan T-D1, T-D2):
  - Wer abgewiesen wird: fremde Vertrauensperson, Administrator ohne Rolle Vertrauensperson, nicht freigeschaltetes Konto.
  - Wie: dieselbe `404` für fremd und nicht vorhanden; Ereignis `DRAFT_NOT_ACCESSIBLE` ohne Werte.
  - Auch Konten nur mit Rolle Export oder Lastschrift werden abgewiesen.
  - Was abgewiesen wird: Objekt eines anderen Mandats, eingeschränktes Mandat.
  - Sperren und Zurücksetzen eines Kontos lassen seine Entwürfe unverändert (spec FR-012).
- [X] T023 [US5] Ereignis und einheitliche `404` in backend/src/main/java/de/vera/next/mandate/internal/draft/DraftService.java und web/DraftController.java; Fehlerantworten ohne Werte (spec FR-016)
- [X] T024 [P] [US5] Test `DraftRetentionIT` in backend/src/test/java/de/vera/next/mandate/ (spec FR-011, SC-005):
  - Zur Aufbewahrung: Reduzieren, Einschränken, Löschen und irrtümliches Löschen entfernen die Entwürfe des Mandats in derselben Transaktion; bei Fehlschlag bleibt beides.
  - Archiviert → `MANDATE_ARCHIVED`, nur löschen; wieder aktiv → vorheriger Zustand.
  - Gelöschtes Objekt → `OBJECT_DELETED`.
  - Ergänzungen in backend/src/test/java/de/vera/next/retention/internal/run/ReduceIT.java, RestrictIT.java, EraseIT.java und backend/src/test/java/de/vera/next/mandate/ErroneousDeletionIT.java.
- [X] T025 [US5] `DraftStore.removeAllOf(mandateId)` in `MandateRetentionService.reduce`, `restrict`, `erase` und `MandateService.deleteErroneous` aufrufen (research R10); betroffene Dateien in backend/src/main/java/de/vera/next/mandate/internal/
- [X] T026 [P] [US5] Schlüsselpflege verschlüsselt Entwürfe neu (research R2, spec FR-015):
  - `MandateKeyMaintenance.Report` um den Zähler `drafts`.
  - Umsetzung in backend/src/main/java/de/vera/next/mandate/internal/KeyMaintenance.java.
  - Test `DraftKeyMaintenanceIT` in backend/src/test/java/de/vera/next/mandate/.
  - Aufruf und Ausgabe im Wartungswerkzeug.
- [X] T027 [P] [US5] Markerwerte aus Entwürfen in backend/src/test/java/de/vera/next/security/MarkerValueLeakIT.java: nicht im Klartext in Datenbank, Logs und Ereignissen. Außerdem kein Entwurf im Export (backend/src/test/java/de/vera/next/mandate/MandateExportIT.java; spec FR-017).

**Checkpoint**: Sicherheit und Aufbewahrung nachgewiesen.

## Phase 6: User Story 3 – Warnung vor dem Sitzungsende (Priority: P2)

**Goal**: Zwei Minuten vor Ablauf ein Hinweis mit „Sitzung verlängern“; vor der harten Grenze ohne
Verlängerung und mit sofortiger Sicherung.

**Independent Test**: Mit gefälschter Uhr 13 Minuten ohne Eingabe: Hinweis mit Restzeit; „Sitzung
verlängern“ schließt ihn. 2 Minuten vor `sessionEndsAt`: Hinweis ohne Verlängerung, offene Formulare
sichern sofort.

- [X] T028 [US3] `SessionExpiryWarning` in frontend/src/app/SessionExpiryWarning.tsx mit Einbau in `watchInactivity` (frontend/src/app/SessionContext.tsx) nach research R6 und contracts/ui.md:
  - Früheres der beiden Enden; `alertdialog` mit Fokus.
  - Sichtbarer Zähler; Ansagen nur zu Beginn, bei 60 und bei 10 Sekunden.
  - „Sitzung verlängern“ sendet `GET /api/auth/session`.
  - Vor der harten Grenze: Ereignis zum sofortigen Sichern (spec FR-013).
  - Test `SessionExpiryWarning.test.tsx` mit gefälschter Uhr; bestehende Tests von `watchInactivity` anpassen.

**Checkpoint**: Warnungen für beide Enden.

## Phase 7: User Story 4 – Ungespeicherte Änderungen kenntlich machen (Priority: P3)

**Goal**: Beim Verlassen und Abmelden ist klar, was mit den Eingaben geschieht.

**Independent Test**: Mandatsformular mit Änderung verlassen: Hinweis „Eingaben als Entwurf
gesichert“. Einstellungen mit Änderung verlassen oder abmelden: Rückfrage. Abmelden mit Entwürfen:
Anzahl in der Bestätigung.

- [X] T029 [P] [US4] Wächter `useUnsavedChanges` in frontend/src/shared/useUnsavedChanges.ts (React Router `useBlocker`) mit Dialog „Änderungen verwerfen?“:
  - Einbau in frontend/src/features/settings/SettingsPage.tsx und in die Seiten der Administratoren mit „Speichern“: OrganisationPage, ContributionSettingsPage, SingleItemRulesPage, SumLimitsPage, VatRatesPage in frontend/src/features/admin/.
  - Tests (spec FR-014), auch dass Formulare der Einstellungen keinen Entwurf anlegen (spec US1 Szenario 5, FR-001).
- [X] T030 [US4] Mandatsformulare beim Verlassen über die Navigation (spec FR-014):
  - `flush()` aufrufen und 5 Sekunden lang „Eingaben als Entwurf gesichert“ zeigen, ohne Rückfrage.
  - Dialoge in `PositionsSection` auch beim „Abbrechen“.
  - Betroffene Dateien: frontend/src/features/drafts/useDraft.ts und die Formulare aus T015/T016.
  - Tests.
- [X] T031 [US4] Bestätigung beim Abmelden nach contracts/ui.md: Anzahl der Entwürfe über `GET /api/drafts/count` und Rückfrage bei ungespeicherten Einstellungen. Ohne beides meldet VERA sofort ab, wie bisher. Umsetzung in der Abmelde-Schaltfläche in frontend/src/app/ mit Test.

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T032 [P] E2E `us44-entwuerfe.spec.ts` in frontend/e2e/ (quickstart.md):
  - Entwurf nach Sitzungsende: Sitzung über „Sitzungen beenden“ in einem zweiten Kontext beenden, neu anmelden, Rückkehr ins Formular und Fortsetzen.
  - „Meine Entwürfe“ mit Löschen.
  - Abweichende Felder nach Änderung in einem zweiten Tab.
  - Warnung mit `page.clock`.
  - Nach dem Abmelden ist der Speicher des Browsers leer.
  - Neue Konten in .github/workflows/ci.yml und in der Notiz zum lokalen Stack, falls nötig.
- [X] T033 [P] Lasttest `DraftLoadIT` in backend/src/test/java/de/vera/next/mandate/ (plan Performance Goals, spec SC-007): Sichern von 32 KB unter 300 ms im Mittel über 100 Sicherungen; Liste mit 500 Entwürfen unter 1 s.
- [X] T034 [P] Dokumentation (spec FR-018):
  - ADR docs/adr/0025-entwuerfe-auf-dem-server.md.
  - READMEs: backend/src/main/java/de/vera/next/mandate/README.md (Entwürfe, Sammlung, Aufbewahrung) und identity/README.md (`lastLogoutAt`, `AuthState`).
  - Betrieb: docs/operations/security-inventory.md (Sammlung, Verschlüsselung, Ereignis, Grenze) und docs/operations/maintenance.md (Schlüsselpflege mit Entwürfen).
  - Datenschutz: docs/data-retention.md (Entwürfe, Löschung nach FR-009, FR-011, FR-012, Hinweis für das künftige Löschen von Konten).
  - docs/release-notes.md.
- [X] T035 Gesamtprüfung:
  - `./gradlew -p backend check`.
  - `cd frontend && npm run check`.
  - E2E auf frischem Stack.
  - Schritte aus quickstart.md von Hand, dabei Tippen ohne spürbare Verzögerung und Fortsetzen nach der Anmeldung in höchstens 30 Sekunden (spec SC-006, SC-007).

## Dependencies & Execution Order

- **Setup (Phase 1)**: T001, T002, T003 parallel.
- **Foundational (Phase 2)**: nach Phase 1; T004 und T005 parallel, T006 danach (nutzt beide).
- **US1 (Phase 3)**:
  - nach Phase 2
  - T007 vor T008, T008 vor T009
  - T010 unabhängig vom Backend der Entwürfe
  - T011, T013, T014 parallel
  - T012 nach T011
  - T015, T016 nach T012 bis T014
  - T017 nach T010 und T015
- **US2 (Phase 4)**: nach T008/T009 (gleiche Dienstklasse); T020 nach T011; T021 nach T019.
- **US5 (Phase 5)**: nach T009; T024/T025 unabhängig von US2; T026, T027 parallel.
- **US3 (Phase 6)**: nach T010 und T012.
- **US4 (Phase 7)**: T029 unabhängig; T030 nach T015/T016; T031 nach T019.
- **Polish (Phase 8)**: nach allen Stories.

## Parallel Example: Setup und Foundational

```text
T001 OpenAPI  ∥  T002 Datenbankrollen  ∥  T003 Typen
T004 DraftForm  ∥  T005 DraftTarget
```

## Parallel Example: User Story 1

```text
T007 DraftServiceIT  ∥  T010 identity  ∥  T011 draftsApi  ∥  T013 Komponenten  ∥  T014 draftFields
```

## Parallel Example: User Story 5

```text
T022 DraftAccessIT  ∥  T024 DraftRetentionIT  ∥  T026 Schlüsselpflege  ∥  T027 Markerwerte
```

## Implementation Strategy

1. **MVP**: Phasen 1 und 2, dazu US1. Eingaben überstehen das Sitzungsende, die Rückkehr ins Formular funktioniert.
2. **Dann US2 und US5**, vor jeder Auslieferung, denn ohne Übersicht, Trennung und Aufbewahrung
   dürfen Entwürfe nicht in Betrieb gehen.
3. **Dann US3 und US4**, dann Polish.

## Phase 9: Convergence

- [X] T036 Hinweis „Gespeichert: …“ mit lesbarer Bezeichnung auch an Auswahl- und Ja/Nein-Feldern in frontend/src/features/mandates/PositionForm.tsx (Art, Summe, Gruppe, Fruchtart, Fahrzeug-, Maschinen- und Mengenart, Einheiten, `itemOutside`, `itemCommunity`) und frontend/src/features/mandates/PositionGroupForm.tsx (Summe, Art, Gebäude) anzeigen, mit Tests per FR-008 (partial)
- [X] T037 Hinweis an den Verantwortlichen, das Verzeichnis der Verarbeitungstätigkeiten um die Entwürfe zu ergänzen, im Abschnitt 025 von docs/data-retention.md ergänzen per FR-018 (partial)

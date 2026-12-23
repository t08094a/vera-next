# Tasks: Angaben der Vertrauensperson in ihren Einstellungen

**Input**: Design documents from `/specs/023-vertrauensperson-daten/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#74](https://github.com/t08094a/vera-next/issues/74)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen
Umsetzung geschrieben und muss zuerst fehlschlagen. Jede Prüfregel braucht Negativ- und
Angriffsfälle (Konstitution II).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Eigene Angaben pflegen
  - US2: Angaben auf dem Versicherungsschein
  - US3: Sperre bei fehlenden Pflichtangaben
  - US4: Kein Zugriff anderer

## Phase 1: Setup

- [X] T001 Modul `trustedperson` anlegen: backend/src/main/java/de/vera/next/trustedperson/package-info.java (`@ApplicationModule`, allowedDependencies `shared`, `audit`, `protection`, `identity`, `banking`, `@NullMarked`), README.md, internal/package-info.java; in backend/src/main/java/de/vera/next/mandate/package-info.java `trustedperson` erlauben (research R1)
- [X] T002 [P] OpenAPI 1.26.0 nach contracts/api.md (drei Endpunkte unter `/api/trusted-person/details`, `TrustedPersonDetails`, `TrustedPersonDetailsInput`, Verlauf, `contactName`/`contactPhone` in `ManagedAccount`, Codes `TRUSTED_PERSON_INCOMPLETE`, `DETAILS_UNREADABLE`, `USAGE_LIMIT_EXCEEDED`, neue Sicherheitsereignistypen) in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api`
- [X] T003 [P] E2E-Seeds `e2e.%02g` bis 95 in .github/workflows/ci.yml; Gedächtnisnotiz zum lokalen Stack nachziehen (research R10)

## Phase 2: Foundational

**Purpose**: Veröffentlichte Typen, verschlüsselte Ablage, Protokoll, Grenzen und Testdaten, die
alle Stories brauchen. Testhelfer und Seeder kommen vor der Sperre (plan.md, Risiken).

- [X] T004 Veröffentlichte Typen in backend/src/main/java/de/vera/next/trustedperson/:
  - `TrustedPersonLine` (Record `name`, `phone`, `@Nullable mobile`, `@Nullable email`)
  - Port `TrustedPersonContact` (`contact(UserId)` → `Optional<TrustedPersonLine>`, `complete(UserId)`)
  - Ereignis `TrustedPersonDetailsCompleted(UserId accountId)`
  - Port `TrustedPersonKeyMaintenance` (research R1)
- [X] T005 [P] Port `AccountContactSource` (`contacts(Set<UserId>)` → Name und Telefon je Konto; ohne Umsetzung leer) in backend/src/main/java/de/vera/next/identity/AccountContactSource.java, README von identity ergänzen (research R6)
- [X] T006 [P] Neue Werte in backend/src/main/java/de/vera/next/audit/SecurityEventType.java: `TRUSTED_PERSON_BANK_ACCOUNT_CHANGED` (Detail `action`), `TRUSTED_PERSON_DETAILS_UNREADABLE`; `subjectType` `TRUSTED_PERSON` für `ChangeRecord` (data-model.md: `Änderungsprotokoll.subjectType`, `Änderungsprotokoll.action`); `ChangeLogExport` für das Modul `trustedperson` freigeben und um seitenweises Lesen mit `before` ergänzen in backend/src/main/java/de/vera/next/audit/ (data-model.md: Sicherheitsereignisse)
- [X] T007 [P] Test und Umsetzung der Nutzungsgrenze `TRUSTED_PERSON_DETAILS_SAVE`: 60 je Stunde und Konto, Stundenfenster, fest. Dateien: backend/src/main/java/de/vera/next/shared/UsageKind.java und backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java (spec FR-010; data-model.md: Nutzungsgrenze)
- [X] T008 Test `TrustedPersonDetailsValidationTest` in backend/src/test/java/de/vera/next/trustedperson/internal/. Fälle:
  - Grenzwerte und Pflicht zu den Feldern `TrustedPersonDetails.name`, `.phone`, `.mobile`, `.email`, `.address`, `.bankAccount` (data-model.md)
  - Steuerzeichen, Zeilenumbrüche, HTML und Skript im Namen
  - Telefon mit Buchstaben
  - unvollständige Anschrift und Bankverbindung (`INCOMPLETE`)
  - IBAN mit falscher Prüfziffer, mit Kleinbuchstaben und mit Leerzeichen in Vierergruppen (angenommen, ohne Leerzeichen gespeichert)
- [X] T009 Umsetzung `TrustedPersonDetails` (Record) und `TrustedPersonDetailsValidation` mit `IbanRules` in backend/src/main/java/de/vera/next/trustedperson/internal/. Felder und Fehlercodes nach data-model.md: `TrustedPersonDetails.name`, `.phone`, `.mobile`, `.email`, `.address`, `.bankAccount` (spec FR-004, research R9)
- [X] T010 Test und Umsetzung `TrustedPersonDetailsStore`:
  - Sammlung `trusted_person_details` mit Feldern nach data-model.md: `trusted_person_details._id`, `.version`, `.complete`, `.dataKey`, `.content`, `.updatedAt`
  - Inhalt mit `DataProtector`, Kontext `TRUSTED_PERSON_DETAILS` + Konto-ID
  - Bedingtes Schreiben auf `version`
  - Datenbankrolle der Anwendung ohne Löschen; Prüfung in backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java und in der Rollen-Datei des Betriebs
  - Umsetzung in backend/src/main/java/de/vera/next/trustedperson/internal/TrustedPersonDetailsStore.java (research R2)
- [X] T011 Testhelfer: Beim Anlegen einer Vertrauensperson in backend/src/test/java/de/vera/next/support/IdentityTestSupport.java werden Name und Telefon über `TrustedPersonDetailsStore` (T010) gespeichert, mit einer Option „ohne Angaben“. Bestehende Integrationstests laufen danach unverändert grün (research R10)
- [X] T012 [P] Seeder `LocalTrustedPersonSeeder`: Name „Test <Kennung>“ und Telefon für alle vorgegebenen und zusätzlichen Testkonten der Rolle Vertrauensperson, außer `e2e.95`. Er läuft nach den Konten und vor den Testdaten zur Aufbewahrung. Datei: backend/src/localDev/java/de/vera/next/trustedperson/localdev/LocalTrustedPersonSeeder.java (research R10)

**Checkpoint**: `TrustedPersonDetailsValidationTest`, `DatabaseRoleIT` und die bestehenden
Integrationstests sind grün.

## Phase 3: User Story 1 – Eigene Angaben pflegen (Priority: P1) 🎯 MVP

**Goal**: Die Vertrauensperson sieht und speichert ihre Angaben mit Verlauf. Bei der
Bankverbindung verlangt VERA eine erneute Anmeldung und schreibt ein Sicherheitsereignis.

**Independent Test**: Als Vertrauensperson alle Angaben speichern, neu laden, Verlauf ansehen;
ungültige Eingaben, veralteter Stand und Bankverbindung ohne erneute Anmeldung werden abgewiesen.

- [X] T013 [P] [US1] Test `TrustedPersonDetailsIT` in backend/src/test/java/de/vera/next/trustedperson/:
  - Leere Angaben mit `version` 0 und `complete` false; erstes Speichern (`CREATED`) und Änderung (`UPDATED`) mit Protokolleintrag, Werte verschlüsselt, IBAN gekürzt.
  - Verlauf neueste zuerst, vollständig, seitenweise zu 100 Einträgen mit `before` und `more` (contracts/api.md).
  - Leeren freiwilliger Angaben (Mobil, Anschrift, Bankverbindung) entfernt sie, mit Protokolleintrag; Name und Telefon lassen sich nicht leeren (spec US1 Szenario 4).
  - `STALE_VERSION`.
  - Erneute Anmeldung bei `ADDED`, `CHANGED` (auch nur Kontoinhaber) und `REMOVED`, nicht bei den übrigen Feldern; Ereignis ohne IBAN und ohne Kontoinhaber.
  - 61. Speichervorgang der Stunde ergibt `429`.
  - Nicht entschlüsselbare Angaben ergeben `409 DETAILS_UNREADABLE` und ein Ereignis; `TrustedPersonContact.complete` liefert dann `false`.
  - `Cache-Control: no-store`.
  - Keine Werte in Logs.
  - `TrustedPersonDetailsCompleted` nur beim Wechsel auf vollständig.
- [X] T014 [US1] Umsetzung `TrustedPersonDetailsService` in backend/src/main/java/de/vera/next/trustedperson/internal/TrustedPersonDetailsService.java:
  - Konto aus der Sitzung, Rolle prüfen.
  - Nutzungsgrenze.
  - Prüfung mit `TrustedPersonDetailsValidation`.
  - Vergleich der Bankverbindung, dann `RecentReauthentication`.
  - Speichern und `ChangeRecord` in einer Transaktion (data-model.md: Änderungsprotokoll).
  - Sicherheitsereignis, Ereignis `TrustedPersonDetailsCompleted` nach dem Commit.
  - Protokollwerte nach data-model.md: `Änderungsprotokoll.changes` je geändertem Feld und `Änderungsprotokoll.Werte` verschlüsselt, `bankAccount.iban` gekürzt.
  - Verlauf über `ChangeLogExport`.
  - Entschlüsselungsfehler ergeben `DETAILS_UNREADABLE` mit Ereignis.
  - Bezug: spec FR-001, FR-002, FR-006, FR-009 bis FR-011; research R3, R7.
- [X] T015 [US1] Umsetzung `TrustedPersonDetailsController` in backend/src/main/java/de/vera/next/trustedperson/internal/web/TrustedPersonDetailsController.java, mit drei Endpunkten nach contracts/api.md:
  - `GET /api/trusted-person/details`
  - `PUT /api/trusted-person/details`
  - `GET /api/trusted-person/details/history`
  - Kein Kontoparameter, `no-store`, `403 REAUTHENTICATION_REQUIRED` über eine Advice-Klasse mit Vorrang, `429` und `409`.
- [X] T016 [P] [US1] Test `SettingsPage.test.tsx` in frontend/src/features/settings/. Fälle:
  - Pflichtmarkierung, Hinweis bei fehlenden Angaben, Feldfehler am Feld mit Zusammenfassung
  - Speichern mit Bestätigung, `STALE_VERSION` mit erhaltenen Eingaben
  - Dialog zur erneuten Anmeldung mit erneutem Speichern
  - IBAN in Vierergruppen, Verlaufstabelle mit gekürzter IBAN und „Ältere Einträge anzeigen“
  - Fehler beim Speichern (Server nicht erreichbar): Meldung, Eingaben bleiben im Formular (spec Edge Cases)
  - `DETAILS_UNREADABLE` ohne Formular
- [X] T017 [US1] Umsetzung in frontend/src/features/settings/ (contracts/ui.md):
  - `settingsApi.ts`
  - `TrustedPersonContext.tsx` (lädt die eigenen Angaben für die Rolle Vertrauensperson, `complete`, `refresh`)
  - `SettingsPage.tsx` mit Abschnitten „Meine Angaben“ und „Verlauf“
  - Route `/einstellungen` und Menüpunkt „Einstellungen“ in frontend/src/app/Router.tsx und frontend/src/app/Layout.tsx

**Checkpoint**: US1 ist allein nutzbar und testbar.

## Phase 4: User Story 2 – Angaben auf dem Versicherungsschein (Priority: P1)

**Goal**: Neue Versionen zeigen Name und Telefon sowie, wenn gefüllt, Mobil und E-Mail der
Vertrauensperson. Gespeicherte Dokumente bleiben unverändert.

**Independent Test**: Angaben pflegen, Version abschließen, Seite 1 prüfen; Angaben ändern, altes
Dokument byte-gleich, neue Version mit neuen Angaben.

- [X] T018 [P] [US2] Test in backend/src/test/java/de/vera/next/mandate/internal/document/InsuranceDocumentTest.java. Fälle:
  - Zeile 1 mit Name und Telefon
  - Zeile darunter mit Mobil (eine Spalte) und E-Mail (drei Spalten); nur Mobil oder nur E-Mail über alle vier Spalten; ohne beide keine Zeile
  - Längste Eingaben (Name 200, Telefon und Mobil je 30, E-Mail 254) mit den längsten Mandatsangaben: Seite 1 bleibt eine Seite
  - Zeichen außerhalb der Schrift als „?“
- [X] T019 [US2] Umsetzung in backend/src/main/java/de/vera/next/mandate/internal/document/ (spec FR-003, research R4):
  - `DocumentInput.trustedPerson` wird `TrustedPersonLine` statt String
  - `InsuranceDocument.fields` mit der neuen Zeile
  - `SampleInput` mit erfundener Vertrauensperson
  - Aufrufer und Tests nachziehen
- [X] T020 [US2] Umsetzung in backend/src/main/java/de/vera/next/mandate/internal/VersionDocuments.java: Angaben über `TrustedPersonContact.contact(owner)` statt Benutzerkennung; `AccountDirectory.usernames` nur noch, wo sonst gebraucht. Dazu der Adapter `TrustedPersonContactAdapter` in backend/src/main/java/de/vera/next/trustedperson/internal/ (setzt `TrustedPersonContact` um, Lesen ohne Protokoll). Die Angaben werden je Abschluss genau einmal gelesen, so entsteht kein Mischstand bei gleichzeitigem Speichern (spec Edge Cases)
- [X] T021 [US2] Test in backend/src/test/java/de/vera/next/mandate/VersionDocumentIT.java (spec FR-003, FR-008, SC-003):
  - PDF einer neuen Version zeigt Name, Telefon, Mobil, E-Mail.
  - Nach Änderung der Angaben ist das alte PDF unverändert (gleiche Prüfsumme), die neue Version hat die neuen Angaben.
  - Anschrift und Bankverbindung der Vertrauensperson stehen nicht im Text.

**Checkpoint**: US1 und US2 zusammen ergeben vollständige Versicherungsscheine.

## Phase 5: User Story 3 – Sperre bei fehlenden Pflichtangaben (Priority: P2)

**Goal**: Ohne Name oder Telefon kann diese Vertrauensperson keine Mandate anlegen und keine
Versionen abschließen. Ein Hinweis steht oben auf jeder Seite.

**Independent Test**: Vertrauensperson ohne Angaben: Anlegen und Abschließen auch direkt über die
Schnittstelle abgelehnt, andere Vertrauenspersonen nicht betroffen; nach dem Speichern gelingt
beides ohne neue Anmeldung.

- [X] T022 [P] [US3] Tests in backend/src/test/java/de/vera/next/mandate/VersionDocumentIT.java (`trustedPersonIncomplete`, neben dem Test des unvollständigen Briefkopfs; statt CreateMandateIT und MandateVersionsIT):
  - `409 TRUSTED_PERSON_INCOMPLETE` beim Anlegen und Abschließen, Version bleibt offen
  - `SETTINGS_INCOMPLETE` hat Vorrang
  - Andere Vertrauensperson nicht betroffen
  - Ansehen, Bearbeiten und Ändern offener Versionen weiter möglich
- [X] T023 [US3] Umsetzung in backend/src/main/java/de/vera/next/mandate/internal/MandateService.java und backend/src/main/java/de/vera/next/mandate/internal/VersionDocuments.java: Nach dem Briefkopf wird `TrustedPersonContact.complete(owner)` geprüft: `true` nur bei gesetztem Feld und lesbarem Inhalt (data-model.md: `trusted_person_details.complete`, `trusted_person_details.content`; research R5). Bei fehlenden Angaben `TRUSTED_PERSON_INCOMPLETE`, Javadoc ergänzen (spec FR-007, research R5)
- [X] T024 [US3] Test und Umsetzung nachträglicher Dokumente:
  - Die Erzeugung wartet je Mandat auf vollständige Angaben der Vertrauensperson.
  - Sie läuft erneut nach `TrustedPersonDetailsCompleted`, ohne Neustart.
  - Ein schon gespeichertes Dokument bleibt unverändert.
  - Dateien: backend/src/main/java/de/vera/next/mandate/internal/VersionBootstrap.java und backend/src/test/java/de/vera/next/mandate/internal/VersionBootstrapIT.java (spec FR-008, research R5).
- [X] T025 [P] [US3] Tests in frontend/src/app/Layout.test.tsx, frontend/src/features/mandates/MandateCreatePage.test.tsx und frontend/src/features/mandates/CloseVersionDialog.test.tsx:
  - Hinweis mit Link nur für die Rolle Vertrauensperson ohne Angaben; verschwindet nach `refresh`
  - Absenden deaktiviert
  - Bei `TRUSTED_PERSON_INCOMPLETE` der eigene Text, bei `SETTINGS_INCOMPLETE` und unvollständigen Angaben beide Texte
- [X] T026 [US3] Umsetzung (contracts/ui.md; spec FR-007, FR-012):
  - Hinweis in frontend/src/app/Layout.tsx
  - Hinweis und Fehlertexte in frontend/src/features/mandates/MandateCreatePage.tsx, frontend/src/features/mandates/CloseVersionDialog.tsx und frontend/src/features/mandates/versionsApi.ts

**Checkpoint**: Die Sperre greift serverseitig und ist in der Oberfläche erklärt.

## Phase 6: User Story 4 – Kein Zugriff anderer (Priority: P2)

**Goal**: Nur die Person selbst pflegt ihre Angaben. Der Administrator sieht Name und Telefon in
der Kontenübersicht, sonst niemand etwas.

**Independent Test**: Mit Konten aller Rollen die drei Endpunkte aufrufen; Kontenübersicht als
Administrator zeigt Name und Telefon, aber keine anderen Angaben.

- [X] T027 [P] [US4] Tests:
  - backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java: drei neue Operationen, nur `TRUSTED_PERSON`; Administrator, Export, Beitragseinzug und ausstehende Konten erhalten `403` mit `ACCESS_DENIED`.
  - backend/src/test/java/de/vera/next/identity/AccountOverviewIT.java: `contactName` und `contactPhone` gefüllt oder `null`, keine weiteren Angaben in der Antwort.
- [X] T028 [US4] Umsetzung des Ports `AccountContactSource` durch `AccountContacts`, mit Entschlüsseln nur von Name und Telefon:
  - backend/src/main/java/de/vera/next/trustedperson/internal/AccountContacts.java
  - backend/src/main/java/de/vera/next/identity/internal/administration/ManagedAccountView.java (data-model.md: `ManagedAccountView.contactName`, `ManagedAccountView.contactPhone`, beide nullable)
  - backend/src/main/java/de/vera/next/identity/internal/administration/AccountOverviewService.java
  - Bezug: spec FR-005, research R6
- [X] T029 [P] [US4] Test und Umsetzung der Spalten „Name“ und „Telefon“ („nicht gepflegt“, nur lesend) in frontend/src/features/admin/AccountsPage.tsx und frontend/src/features/admin/AccountsPage.test.tsx

**Checkpoint**: Alle Stories sind umgesetzt.

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T030 Test `DetailsKeyMaintenanceIT` in backend/src/test/java/de/vera/next/trustedperson/ und Umsetzung der Schlüsselpflege:
  - `DetailsKeyMaintenance` verschlüsselt Angaben und Protokollwerte mit einem neuen Datenschlüssel und prüft die Gleichheit.
  - Ein gleichzeitig geändertes Konto wird übersprungen.
  - Aufruf in backend/src/main/java/de/vera/next/maintenance/MaintenanceOperations.java nach den Mandaten.
  - Bezug: spec FR-011, research R3.
- [X] T031 [P] Sicherheitstests in backend/src/test/java/de/vera/next/security/:
  - `StoredDataEncryptionIT`: kein Klartext von Name, Telefon und IBAN in `trusted_person_details` und `change_log`
  - `MarkerValueLeakIT`: Markerwerte nicht in Logs und Fehlern
  - `HttpSurfaceIT`: neue Endpunkte mit Kopfzeilen
- [X] T032 [P] Modultests: `TrustedPersonModuleTest` in backend/src/test/java/de/vera/next/trustedperson/, Architekturtest der erlaubten Abhängigkeiten (kein Zyklus `identity` ↔ `trustedperson`)
- [X] T033 [P] E2E `us42-vertrauensperson-angaben.spec.ts` mit `e2e.95` (quickstart.md, Schritte 1 bis 7) in frontend/e2e/us42-vertrauensperson-angaben.spec.ts; bestehende E2E mit gepflegten Testkonten grün
- [X] T034 [P] Dokumentation:
  - docs/adr/0023-angaben-der-vertrauensperson.md
  - README von `trustedperson`, `mandate`, `identity` und `audit` („Ergänzung Feature 023“)
  - docs/release-notes.md: Sperre nach dem Einspielen, neue Seite, Datenbankrolle
  - docs/data-retention.md und docs/operations/security-inventory.md: neue Datenart
  - Bezug: spec FR-011
- [X] T035 Gesamtprüfung:
  - `cd backend && ./gradlew check`
  - `cd frontend && npm run check`
  - E2E auf frischem Stack mit `e2e.01` bis `e2e.95`

## Phase 8: Nach dem Code-Review (Jochen 2026-12-23: alle sechs Befunde beheben)

- [X] T036 `/einstellungen` in die Seitenlisten von backend/src/main/java/de/vera/next/identity/internal/SecurityConfiguration.java und backend/src/main/java/de/vera/next/web/internal/FrontendRoutes.java; Test `servesSettingsPage` in backend/src/test/java/de/vera/next/security/HttpSurfaceIT.java (direkter Aufruf, Lesezeichen, Link im Hinweis)
- [X] T037 Schlüsselpflege erhöht `version` (data-model.md: `trusted_person_details.version`), damit ein Speichern mit dem alten Schlüssel als `STALE_VERSION` scheitert, in backend/src/main/java/de/vera/next/trustedperson/internal/TrustedPersonDetailsStore.java; Test `changeReadBeforeMaintenanceIsStale` in backend/src/test/java/de/vera/next/trustedperson/DetailsKeyMaintenanceIT.java
- [X] T038 Schlüsselpflege überspringt ein Konto bei Schreibkonflikt oder nicht lesbaren Angaben und läuft weiter, in backend/src/main/java/de/vera/next/trustedperson/internal/DetailsKeyMaintenance.java; Test `unreadableAccountIsSkipped`
- [X] T039 Frontend: Ladefehler gelten als „unbekannt“ (kein Hinweis, keine Sperre), nicht lesbare Angaben zeigen den Hinweis auf den Administrator; der Stand gilt nur für das Konto, für das er geladen wurde, in frontend/src/features/settings/TrustedPersonContext.tsx, frontend/src/app/Layout.tsx, frontend/src/features/mandates/MandateCreatePage.tsx, frontend/src/features/mandates/CloseVersionDialog.tsx; Tests in frontend/src/features/settings/TrustedPersonContext.test.tsx und frontend/src/app/Layout.test.tsx
- [X] T040 Kontenübersicht: nicht lesbare Angaben erscheinen als „nicht gepflegt“, ohne Sicherheitsereignis im Namen der Vertrauensperson, in backend/src/main/java/de/vera/next/trustedperson/internal/AccountContacts.java; Test `unreadableDetailsWithoutEvent` in backend/src/test/java/de/vera/next/identity/AccountOverviewIT.java

## Dependencies & Execution Order

- **Setup (Phase 1)**: keine Voraussetzungen. T002 und T003 parallel zu T001.
- **Foundational (Phase 2)**: nach Phase 1, blockiert alle Stories. T005, T006, T007 und T012 parallel; T008 vor T009 vor T010 vor T011.
- **US1 (Phase 3)**: nach Phase 2.
- **US2 (Phase 4)**: nach Phase 2. Testdaten über T011, unabhängig von der Oberfläche aus US1.
- **US3 (Phase 5)**: nach Phase 2 und T011, denn ohne Testhelfer schlagen bestehende Tests fehl. T024 braucht das Ereignis aus T014.
- **US4 (Phase 6)**: nach Phase 2. T028 braucht den Store aus T010.
- **Polish (Phase 7)**: nach allen Stories.

## Parallel Example: User Story 1

```text
T013 TrustedPersonDetailsIT  ∥  T016 SettingsPage.test.tsx
```

## Parallel Example: User Story 3

```text
T022 CreateMandateIT/MandateVersionsIT  ∥  T025 Layout/MandateCreatePage/VersionBar tests
```

## Implementation Strategy

1. **MVP**: Phase 1, 2 und US1. Vertrauenspersonen können ihre Angaben pflegen.
2. **Dann US2**: Die Angaben erscheinen auf neuen Versicherungsscheinen.
3. **Dann US3**: Die Sperre greift. Erst danach ausliefern, weil sonst Dokumente ohne Telefon
   entstehen; Testhelfer und Seeder müssen vorher stehen.
4. **Dann US4 und Polish**, danach Gesamtprüfung.

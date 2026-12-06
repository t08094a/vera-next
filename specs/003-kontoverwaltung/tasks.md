---

description: "Aufgabenliste für Feature 003 Kontoverwaltung durch Administrator"
---

# Tasks: Kontoverwaltung durch Administrator

**Input**: Entwurfsdokumente in `specs/003-kontoverwaltung/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md),
[asvs-level2.md](asvs-level2.md)

**Tests**: Pflicht. Constitution VI verlangt für jede Verhaltensänderung zuerst einen
fehlschlagenden Test. Testaufgaben stehen vor der zugehörigen Umsetzung und MÜSSEN vor ihr rot
sein. Testschichten nach Constitution VII.

**Organization**: Aufgaben sind nach User Stories gruppiert. Reihenfolge der Story-Phasen nach
plan.md (Umsetzungsreihenfolge): US4 → US1 → US2 → US3. US4 (P1) zuerst, weil die
Kontenübersicht Voraussetzung für die Aktionen der anderen Stories ist (spec.md US4). Der
Notweg des Betreibers (FR-014) wird je Story mit umgesetzt: `lock` in US1, `reset-code` in US2,
`unlock` in US3.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel ausführbar (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: zugehörige User Story (US1 bis US4 aus spec.md)
- Feldregeln stehen in [data-model.md](data-model.md); Aufgaben verweisen darauf als
  `data-model.md: Sammlung.feld` und wiederholen die Regeln nicht.

## Path Conventions

- Backend: `backend/src/main/java/de/vera/next/<modul>/` (öffentliche API im Wurzelpaket, Rest
  unter `internal/`); neue interne Pakete `identity/internal/administration/` und
  `identity/internal/reset/`; Tests unter `backend/src/test/java/de/vera/next/<modul>/`,
  Testdaten-Code unter `backend/src/localDev/`
- Abkürzungen in den Aufgaben: `…/identity/internal/` = `backend/src/main/java/de/vera/next/identity/internal/`,
  `…/test/identity/` = `backend/src/test/java/de/vera/next/identity/`
- Frontend: `frontend/src/`, Unit-Tests neben dem Code, E2E unter `frontend/e2e/`
- Vertrag: Die Ergänzung `contracts/openapi.yaml` wird in
  `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammengeführt (Quelle für
  `npm run generate:api`)

---

## Phase 1: Setup (gemeinsame Infrastruktur)

**Purpose**: Vertrag, Entscheidungsdokumente, Restrisiko zur Akzeptanz vorlegen

- [X] T001 [P] Vertrag zusammenführen: Pfade, Schemas (`ManagedAccount`, `AccessHistory`, Problemcodes) und erweitertes `AuthState` (Schritte `RESET_PASSWORD`, `RESET_PASSKEY`, Felder `resetExpiresAt`, `notice`) aus `specs/003-kontoverwaltung/contracts/openapi.yaml` in `specs/001-mandatsverwaltung/contracts/openapi.yaml` übernehmen (Version 1.3.0), Typen mit `npm --prefix frontend run generate:api` nach `frontend/src/shared/api/schema.d.ts` erzeugen; `check:api` muss grün sein
- [X] T002 [P] ADR `docs/adr/0009-sperren-und-zuruecksetzen-von-konten.md` anlegen (Entscheidungen research R2–R8, R14, R16; Status „angenommen“) und `docs/adr/0003-authentication-and-security-level.md` um den Rücksetzweg ergänzen (Startpasswort nur noch für Testdaten, research R14)
- [X] T003 [P] Restrisiko R-16 (Kontoübernahme durch einen Administrator, Spec FR-019, research R16, plan T-K2) als Entwurf in `docs/risk-acceptance.md` eintragen; R-13 und R-14 um Rücksetzcodes ergänzen; in `docs/operations/production-readiness.md` P-05 auf R-01 bis R-16 erweitern und P-16 um den Text der Datenschutzhinweise für das Zurücksetzen (FR-021) ergänzen

---

## Phase 2: Foundational (blockierende Voraussetzungen)

**Purpose**: Risikotest, Sperre als Merkmal, Status `RESET_PENDING`, Codeart `RESET`,
Anmeldeschritte, Zugriffsmatrix, Ereignisse, Zählung handlungsfähiger Administratoren. Keine
Story beginnt vor Abschluss dieser Phase.

### Risikotest zuerst (plan.md, Umsetzungsreihenfolge Schritt 1)

- [X] T004 Integrationstest `backend/src/test/java/de/vera/next/identity/ResetPasskeySpikeIT.java`: Passkey-Registrierung mit `SoftwarePasskey` für ein Konto mit data-model.md: accounts.status `RESET_PENDING` und Faktor `FACTOR_RESET_CODE`, während alte Passkeys desselben `webAuthnUserHandle` bestehen; neuer Passkey mit data-model.md: passkeys.pendingUntil, alter bleibt für die Anmeldung gültig, neuer nicht (research R6, plan T-K8). Der Test ist rot, bis T011 und T013 umgesetzt sind; scheitert er aus einem anderen Grund, vor Phase 3 den Ausweichweg aus plan.md (neuer `webAuthnUserHandle` beim Abschluss) in research R6 festhalten. Ergebnis: grün mit bestehendem Handle, Ausweichweg nicht nötig; die Sitzung im Schritt `RESET_PASSKEY` stellt die Testhilfe `backend/src/test/java/de/vera/next/support/ResetSessionSupport.java` her; `pendingUntil` und die Ablehnung neuer Passkeys folgen mit T047

### `shared` und `audit`

- [X] T005 [P] `UsageKind.RESET_CODE_CREATE` und `UsageKind.ACCOUNT_LOCK` in `backend/src/main/java/de/vera/next/shared/UsageKind.java` mit Grenzen nach data-model.md: usage_limits `RESET_CODE_CREATE`, `ACCOUNT_LOCK` in `backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java`; Test zuerst in `backend/src/test/java/de/vera/next/web/UsageLimiterIT.java` (Kalendertag Europe/Berlin, Spec FR-015)
- [X] T006 [P] Neue Werte in `backend/src/main/java/de/vera/next/audit/SecurityEventType.java` nach data-model.md: security_events (Tabelle neue Typen); `RESET_CODE_REJECTED` und `RESET_CODE_THROTTLED` erhalten data-model.md: security_events.expiresAt = + 1 Monat (Spec FR-017); Test in `backend/src/test/java/de/vera/next/audit/SecurityEventLogIT.java` ergänzen

### `identity`: Konto, Sperre, Status

- [X] T007 Unit-Test zuerst `…/test/identity/AccountStateTest.java`: Zustände und Übergänge nach data-model.md: Zustände (Kontoverwaltung und Sperre); Sperre orthogonal zu data-model.md: accounts.status; `canLogIn` und `sessionValid` für gesperrte Konten und `RESET_PENDING` `false`; Sperre nur bei `ACTIVE` oder `RESET_PENDING` (data-model.md: accounts.lock)
- [X] T008 `AccountStatus`: `DISABLED` entfernen, `RESET_PENDING` ergänzen in `…/identity/internal/AccountStatus.java` und `…/identity/internal/LoginSteps.java`; `Account` um data-model.md: accounts.lock, accounts.lock.lockedAt, accounts.lock.lockedBy, accounts.lock.note, accounts.reset, accounts.reset.pendingPasswordHash, accounts.reset.expiresAt, accounts.lastLock, accounts.unlockNoticePending, accounts.lastResetAt in `…/identity/internal/Account.java` und `…/identity/internal/AccountRepository.java`
- [X] T009 Migration `DISABLED` → `ACTIVE` mit data-model.md: accounts.lock (Akteur `SYSTEM`, research R2) beim Start, idempotent, in `…/identity/internal/LockMigration.java`; Index (`status`, `lock`) nach data-model.md: accounts Index in `…/identity/internal/IdentityIndexes.java`; Test zuerst in `…/test/identity/LockMigrationIT.java` (gesperrte Altlast bleibt gesperrt, zweiter Start ändert nichts, Konten ohne `DISABLED` unverändert)
- [X] T010 Codeart `RESET`: `InvitationKind.RESET` in `…/identity/internal/invitation/InvitationKind.java`, `InvitationStatus.REPLACED` nach data-model.md: invitations.status in `…/identity/internal/invitation/InvitationStatus.java`, Felder data-model.md: invitations.accountId, invitations.replacedAt und Regeln zu data-model.md: invitations.kind, invitations.note, invitations.expiresAt, invitations.createdBy in `…/identity/internal/invitation/Invitation.java`; eindeutiger Teilindex je `accountId` für `kind = RESET, status = OPEN` in `…/identity/internal/invitation/InvitationRepository.java`; Test zuerst in `…/test/identity/InvitationRepositoryIT.java` (zweiter offener `RESET`-Code je Konto scheitert, `RESET` zählt nicht zur Grenze offener Einladungscodes)

### Anmeldeschritte, Faktor, Zugriffsmatrix

- [X] T011 `LoginStep.RESET_PASSWORD` und `LoginStep.RESET_PASSKEY` nach data-model.md: Anmeldeschritte in `…/identity/internal/LoginStep.java` und `…/identity/internal/LoginSteps.java`; Faktor `Authorities.RESET_CODE_FACTOR = "FACTOR_RESET_CODE"` in `backend/src/main/java/de/vera/next/shared/Authorities.java`; gesperrte Konten und `RESET_PENDING` mit `FACTOR_PASSWORD` → `ANONYMOUS` (research R3, R6)
- [X] T012 Matrixtest zuerst: `backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java` um die Schritte aus T011, gesperrte Konten (alle Rollen) und die neuen Operationen aus contracts/openapi.yaml erweitern: `/api/reset/**` nur anonym bzw. in `RESET_*`, Passkey- und Ersatzcode-Endpunkte auch in `RESET_PASSKEY`, `/api/admin/accounts/**` nur handlungsfähige Administratoren (Spec FR-001, FR-008), `/api/account/access-history` und Quittung nur `AUTHENTICATED` bzw. `AWAITING_APPROVAL`; `ACCESS_DENIED` bei verweigerten Zugriffen (US4-2, plan T-K11)
- [X] T013 Zugriffsregeln nach T012 in `…/identity/internal/SecurityConfiguration.java` und `…/identity/internal/LoginStepGuardFilter.java`; Seitenpfade `/zugang-zuruecksetzen/**` in `PAGES` von `SecurityConfiguration.java` und in `backend/src/main/java/de/vera/next/web/internal/FrontendRoutes.java`
- [X] T014 Sitzungen gesperrter Konten und von Konten in `RESET_PENDING` (ohne `FACTOR_RESET_CODE`) enden mit der nächsten Anfrage in `…/identity/internal/SessionPolicyFilter.java` (Spec FR-006, FR-011, plan T-K1); Test zuerst in `…/test/identity/SessionLifetimeIT.java`
- [X] T015 Handlungsfähige Administratoren: `RoleChanges.activeAdministrators()` zählt nur data-model.md: accounts.status `ACTIVE` ohne data-model.md: accounts.lock (Spec FR-008, research R7) in `…/identity/internal/RoleChanges.java`; Rollenänderung für gesperrte Konten und `RESET_PENDING` mit `409 NOT_ACTIVE` abweisen (Spec FR-002) in `…/identity/internal/registration/RoleManagementService.java`; Tests zuerst in `…/test/identity/RoleManagementIT.java`
- [X] T016 `AuthState` mit `resetExpiresAt` und `notice` (contracts/openapi.yaml: AuthState) in `…/identity/internal/AuthFlow.java`; Test in `…/test/identity/LoginIT.java` ergänzen (Felder nur in den vorgesehenen Schritten)

### Frontend-Grundlagen

- [X] T017 [P] Routing für `RESET_PASSWORD` und `RESET_PASSKEY` sowie Route `/zugang-zuruecksetzen` (contracts/ui.md, Routen) in `frontend/src/app/Router.tsx` und `frontend/src/app/SessionContext.tsx`; Tests zuerst in `frontend/src/app/Router.test.tsx` und `frontend/src/app/SessionContext.test.tsx`

**Checkpoint**: Sperre, Status, Schritte und Zugriffsmatrix stehen; Stories können beginnen.

---

## Phase 3: User Story 4 – Übersicht der Konten (Priority: P1)

**Goal**: Der Administrator sieht Zustand, Rollen, Vermerk und Ablauf des Rücksetzcodes je Konto.

**Independent Test**: Mit Konten in allen drei Zuständen (direkt angelegt) die Übersicht öffnen; Zustand, Rollen und mögliche Aktionen sichtbar, keine Zugangsdaten und keine Mandatsangaben (spec.md US4).

### Tests for User Story 4 ⚠️

- [X] T018 [P] [US4] Integrationstest `…/test/identity/AccountOverviewIT.java`: `GET /api/admin/accounts` liefert nur Konten mit data-model.md: accounts.status `ACTIVE` oder `RESET_PENDING`, Felder nach contracts/openapi.yaml: ManagedAccount (Zustand, `lockedAt`, `lockedBy` als Benutzerkennung bzw. `Betreiber`, `lockNote`, `resetCodeExpiresAt`), keine Faktoren, keine Mandatsangaben, keine Zahl von Mandaten (Spec FR-003, FR-004); Vertrauensperson → `403` und `ACCESS_DENIED` (US4-2)
- [X] T019 [P] [US4] Frontend-Test `frontend/src/features/admin/AccountsPage.test.tsx` erweitern: Spalten und Zustandstexte nach contracts/ui.md (Verwaltung: Kontenübersicht), je Zustand nur die zulässigen Aktionen, keine Aktionen am eigenen Konto, „Rollen ändern“ nicht bei gesperrt oder „Zurücksetzen ausstehend“
- [X] T020 [P] [US4] E2E `frontend/e2e/us17-kontenuebersicht.spec.ts` (US4-Szenarien 1–2)

### Implementation for User Story 4

- [X] T021 [US4] `ManagedAccountView` und Abfrage in `…/identity/internal/administration/AccountOverviewService.java` und `…/identity/internal/administration/ManagedAccountView.java`; `GET /api/admin/accounts` von `…/identity/internal/registration/RoleManagementController.java` nach `…/identity/internal/administration/AccountAdministrationController.java` verlegen (research R11); `PUT …/roles` bleibt in `RoleManagementController`
- [X] T022 [US4] `frontend/src/features/admin/adminApi.ts` und `frontend/src/features/admin/AccountsPage.tsx`: Zustand, Vermerk, Ablauf des Rücksetzcodes; Aktionen als Platzhalter je Zustand (Umsetzung in US1–US3)

**Checkpoint**: Die Übersicht zeigt alle Zustände; Aktionen folgen.

---

## Phase 4: User Story 1 – Konto sperren (Priority: P1) 🎯 MVP

**Goal**: Ein Administrator sperrt ein Konto; Sitzungen enden, Anmeldung meldet die Sperre erst nach beiden Faktoren; Notweg `lock` für den Betreiber.

**Independent Test**: Vertrauensperson angemeldet, Administrator sperrt; nächste Anfrage abgewiesen, neue Anmeldung ohne Sitzung, Mandate unverändert, Ereignis vorhanden (spec.md US1).

### Tests for User Story 1 ⚠️

- [X] T023 [P] [US1] Integrationstest `…/test/identity/AccountLockIT.java`: Sperren mit erneuter Anmeldung (sonst `403 REAUTHENTICATION_REQUIRED`, US1-6), Vermerk nach data-model.md: Validierungsregeln `note` (Pflicht, Allowlist), unbekannte Felder `400`, eigenes Konto `403 OWN_ACCOUNT` mit `ACCESS_DENIED`, Pfad-IDs nach data-model.md: Validierungsregeln Pfad-IDs, `409 ALREADY_LOCKED`, letzter handlungsfähiger Administrator `409 LAST_ADMINISTRATOR` mit `ACCESS_DENIED` (Spec FR-016); Wirkung: Sitzungen enden, bekannte Geräte vergessen (Spec FR-006), Faktoren und Mandate unverändert (SC-004), `ArchivingJob` verarbeitet Mandate gesperrter Konten unverändert weiter (US1-3); `ACCOUNT_LOCKED` ohne Vermerk; Ereignis nicht speicherbar → keine Sperre (Spec FR-016, plan T-K15); 11. Sperre am Tag → `429 USAGE_LIMIT_EXCEEDED` mit `USAGE_LIMIT_EXCEEDED` (Spec FR-015)
- [X] T024 [P] [US1] Nebenläufigkeitstest `…/test/identity/MutualLockIT.java`: zwei Administratoren sperren sich gleichzeitig gegenseitig → genau einer gelingt, der andere `409 ACTOR_NOT_ACTIVE`; immer ein handlungsfähiger Administrator (US1-5, SC-005, plan T-K6)
- [X] T025 [P] [US1] Integrationstest `…/test/identity/LockedLoginIT.java`: gesperrtes Konto mit Passwort und Passkey bzw. Passwort und Ersatzcode → `403 ACCOUNT_LOCKED` ohne Sitzung, `LOGIN_REFUSED_LOCKED`, Ersatzcode bleibt verbraucht; falsches Passwort oder falscher zweiter Faktor → neutrale Antwort aus 001; Passwortschritt gleich wie bei aktiven Konten; Wartezeiten unverändert; bekanntes Gerät hilft nicht (Spec FR-007, research R8, plan T-K5)
- [X] T026 [P] [US1] Frontend-Tests: Sperr-Dialog in `frontend/src/features/admin/AccountsPage.test.tsx` (Pflichtfeld, Hinweis zum Inhalt nach Spec FR-005, Nachfrage, erneute Anmeldung, Fehlercodes nach contracts/ui.md); `ACCOUNT_LOCKED` und Hinweis bei fehlgeschlagener Anmeldung (Spec FR-020) in `frontend/src/features/auth/LoginPage.test.tsx` und `frontend/src/features/auth/SecondFactorPage.test.tsx`
- [X] T027 [P] [US1] Befehl `lock` in `backend/src/test/java/de/vera/next/maintenance/MaintenanceCommandTest.java` und `MaintenanceIT.java`: Sperre mit Vermerk, Akteur `OPERATOR`, keine Tagesgrenze, letzter handlungsfähiger Administrator nur mit `--confirm-last-administrator`, sonst Abbruch mit Grund (Spec FR-014, research R12)
- [X] T028 [P] [US1] E2E `frontend/e2e/us14-sperren.spec.ts` (US1-Szenarien 1, 2, 4, 6)

### Implementation for User Story 1

- [X] T029 [US1] `AccountLockService.lock` in `…/identity/internal/administration/AccountLockService.java`: eine Transaktion mit `RoleChanges.lockAdministrators()`, Prüfung des Handelnden (`ACTOR_NOT_ACTIVE`), Zielkonto, Tagesgrenze `ACCOUNT_LOCK`, data-model.md: accounts.lock setzen, Ereignis mit `requireInTransaction`; danach `SessionTermination` und `KnownDevices` (research R3, R7, R13); abgewiesene Versuche protokollieren `ACCESS_DENIED`
- [X] T030 [US1] `POST /api/admin/accounts/{accountId}/lock` mit eigenem Eingabetyp (nur `note`, data-model.md: Validierungsregeln `note`, Pfad-IDs, unbekannte Felder; die Pfad-ID-Prüfung gilt für alle Endpunkte unter `/api/admin/accounts/{accountId}/**`) und `Reauthentication.valid` in `…/identity/internal/administration/AccountAdministrationController.java`; Problemcodes in `…/identity/internal/IdentityProblems.java`
- [X] T031 [US1] Abweisung nach dem zweiten Faktor für gesperrte Konten (Sitzung beenden, Ereignis, `403 ACCOUNT_LOCKED`) in `…/identity/internal/PasskeyLoginHandlers.java`, `…/identity/internal/LoginService.java` (Ersatzcode-Weg) und `…/identity/internal/AuthFlow.java` (research R8)
- [X] T032 [US1] Öffentliche Schnittstelle `AccountAdministration` mit `lock` in `backend/src/main/java/de/vera/next/identity/AccountAdministration.java` und Umsetzung in `…/identity/internal/administration/MongoAccountAdministration.java` (contracts/modules.md); Befehl `lock` in `backend/src/main/java/de/vera/next/maintenance/MaintenanceCommand.java`, `MaintenanceOperations.java`, `MaintenanceRunner.java`; Beschreibung in `docs/operations/maintenance.md`
- [X] T033 [US1] Sperr-Dialog und `lockAccount` in `frontend/src/features/admin/AccountsPage.tsx` und `frontend/src/features/admin/adminApi.ts`; Meldung `ACCOUNT_LOCKED` und Ergänzung der neutralen Fehlermeldung (contracts/ui.md, Anmeldung) in `frontend/src/features/auth/messages.ts`, `LoginPage.tsx`, `SecondFactorPage.tsx`

**Checkpoint**: Konten lassen sich sperren, auch über das Wartungswerkzeug.

---

## Phase 5: User Story 2 – Konto zurücksetzen (Priority: P2)

**Goal**: Rücksetzcode erzeugen, ersetzen, widerrufen, ablaufen lassen; Neueinrichtung durch die Person; Notweg `reset-code`.

**Independent Test**: Rücksetzcode erzeugen, alte Faktoren sofort abgewiesen, mit Benutzerkennung und Code Passwort, Passkey und Ersatzcodes neu einrichten, Mandate unverändert (spec.md US2).

### Tests for User Story 2 ⚠️

- [X] T034 [P] [US2] Integrationstest `…/test/identity/ResetCodeIT.java`: Erzeugen mit erneuter Anmeldung, Wert nur in der 201-Antwort, Konto data-model.md: accounts.status `RESET_PENDING`, Sitzungen enden, Geräte vergessen; zweiter Code → alter data-model.md: invitations.status `REPLACED` mit data-model.md: invitations.replacedAt und Verweis im Ereignis (Spec FR-016); eigenes Konto, letzter handlungsfähiger Administrator, Abweisungen am eigenen Konto und am letzten handlungsfähigen Administrator mit `ACCESS_DENIED`; 21. offener Code `409 TOO_MANY_OPEN_RESET_CODES` (data-model.md: invitation_counter `open_resets`), nach Widerruf, Ersetzen, Ablauf und Abschluss ist wieder Platz frei; ersetzte Codes erhalten `retainUntil` nach 2 Jahren (Spec FR-017); 11. Code am Tag `429 USAGE_LIMIT_EXCEEDED`; Widerruf mit erneuter Anmeldung bei `OPEN` und `EXPIRED` → `ACTIVE` (bzw. weiter gesperrt), vorläufige Angaben entfernt; Ablaufjob mit `TestClock` nach 24 h → `EXPIRED`, `RESET_CODE_EXPIRED`, Konto bleibt `RESET_PENDING`; Ereignis nicht speicherbar → keine Änderung, Ablauf beim nächsten Lauf nachgeholt (Spec FR-010, FR-011, FR-015, FR-016)
- [X] T035 [P] [US2] Integrationstest `…/test/identity/ResetIT.java`: vollständiger Ablauf (Benutzerkennung und Code, Passwort nach 001-FR-006/-054, Passkey, Ersatzcodes, Quittierung) → `ACTIVE`, Rollen und Mandate unverändert, data-model.md: accounts.lastResetAt gesetzt, `RESET_COMPLETED`; `oldFactorsRefused` (alter Passkey, altes Passwort, alte Ersatzcodes nach Abschluss nie mehr); `pendingFactorsUnusable` (data-model.md: accounts.reset.pendingPasswordHash und Passkeys mit data-model.md: passkeys.pendingUntil gelten nicht für die Anmeldung); Frist 60 min nach data-model.md: accounts.reset.expiresAt; Abbruch; Sperre, Widerruf oder neuer Code während der Neueinrichtung → nächste Anfrage `RESET_EXPIRED`, vorläufige Angaben entfernt; gesperrtes Konto kann nicht einlösen; abgewiesene Kombinationen (falsche Kennung, Code eines anderen Kontos, abgelaufen, widerrufen, verbraucht, ersetzt) alle `400 RESET_REJECTED`; HMAC und Kontosuche laufen in jedem Fall (Spec FR-012, FR-013, plan T-K7, T-K8)
- [X] T036 [P] [US2] Nebenläufigkeitstest `…/test/identity/ResetConcurrencyIT.java`: derselbe Code in zwei gleichzeitigen Abschlüssen → höchstens einer (plan T-K9); zwei Administratoren erzeugen gleichzeitig Rücksetzcodes füreinander bzw. einer sperrt, während der andere ihn zurücksetzt → genau einer gelingt (US1-5, SC-005)
- [X] T037 [P] [US2] Drosselungstest `backend/src/test/java/de/vera/next/security/ResetThrottleIT.java`: Fehlversuche mit Rücksetzcodes bremsen die Kontoanlage und umgekehrt (Wartezeit je Browser und Obergrenze 100 je Stunde gemeinsam, Spec FR-012), `429` mit `Retry-After`, `RESET_CODE_REJECTED` und `RESET_CODE_THROTTLED` mit data-model.md: security_events.expiresAt nach 1 Monat (Spec FR-017, plan T-K4)
- [X] T038 [P] [US2] Markerwert-Test `…/test/identity/ResetMarkerLeakIT.java` (wie `RegistrationMarkerLeakIT`): Codewert, neues Passwort und eingegebene Benutzerkennung erscheinen nirgends in Logs, Ereignissen, Fehlern oder URLs (Spec FR-010, FR-016, plan T-K10)
- [X] T039 [P] [US2] Integrationstest `…/test/identity/ResetPendingLoginIT.java`: alte Faktoren beide richtig → `403 RESET_PENDING` ohne Sitzung, `LOGIN_REFUSED_RESET_PENDING`, Ersatzcode verbraucht; falscher Faktor neutral (Spec FR-011)
- [X] T040 [P] [US2] Frontend-Tests `frontend/src/features/reset/ResetCodePage.test.tsx`, `ResetPasswordPage.test.tsx` (Datenschutzhinweise vor den Feldern, Feldattribute, neutrale Meldung, Wartezeit, Restzeit, Abbruch, `RESET_EXPIRED`) und Rücksetz- und Widerrufsdialog in `frontend/src/features/admin/AccountsPage.test.tsx` (einmalige Anzeige mit Benutzerkennung, Kopieren, Wert nicht in `localStorage`, `sessionStorage`, IndexedDB oder URL); `RESET_PENDING` in `frontend/src/features/auth/SecondFactorPage.test.tsx`
- [X] T041 [P] [US2] Befehl `reset-code` in `backend/src/test/java/de/vera/next/maintenance/MaintenanceCommandTest.java` und `MaintenanceIT.java`: Wert nur auf stdout des Werkzeugs, nie im Logging; Akteur `OPERATOR`; auch für den einzigen Administrator; keine Tagesgrenze (Spec FR-014)
- [X] T042 [P] [US2] E2E `frontend/e2e/us15-zuruecksetzen.spec.ts` (US2-Szenarien 1–3, 5, 7; Code in Kleinbuchstaben ohne Bindestriche eingeben)

### Implementation for User Story 2

- [X] T043 [US2] `ResetCodeService` (Erzeugen, Ersetzen, Widerrufen) in `…/identity/internal/administration/ResetCodeService.java`: eine Transaktion mit Zähler `admins` und data-model.md: invitation_counter `open_resets`, Prüfung des Handelnden, Tagesgrenze `RESET_CODE_CREATE`, Code über `InvitationCodes` mit data-model.md: invitations.kind `RESET`, invitations.accountId, invitations.expiresAt, invitations.createdBy, Status `RESET_PENDING`, Ereignisse mit `requireInTransaction`; Ersetzen und Widerruf verlassen `OPEN` mit Zähler `open_resets` und setzen `retainUntil` nach data-model.md: invitations (Aufbewahrung, auch bei `REPLACED`); danach `SessionTermination` und `KnownDevices` (research R4, R7)
- [X] T044 [US2] `POST /api/admin/accounts/{accountId}/reset-code` und `POST …/reset-code/revocation` mit `Reauthentication.valid` und Pfad-IDs nach data-model.md: Validierungsregeln Pfad-IDs in `…/identity/internal/administration/AccountAdministrationController.java`
- [X] T045 [US2] `ResetService` und `ResetSession` in `…/identity/internal/reset/`: Einlösen mit Bremse der Instanz, Wartezeit je Browser (Zählweg der Kontoanlage), Prüfung nach data-model.md: invitations (Gültigkeit) und Validierungsregeln `username`, `code`; neue Sitzungs-ID; Passwort nach data-model.md: Validierungsregeln `newPassword` als data-model.md: accounts.reset.pendingPasswordHash; Faktor `FACTOR_RESET_CODE`; Prüfung bei jeder Anfrage auf Sperre, Widerruf und Ersetzen (Spec FR-013); Abbruch (research R5, R6)
- [X] T046 [US2] `ResetController` für `POST /api/reset/code`, `POST /api/reset/password`, `DELETE /api/reset` (contracts/openapi.yaml) in `…/identity/internal/reset/ResetController.java`
- [X] T047 [US2] Passkey-Registrierung für `RESET_PENDING` setzt data-model.md: passkeys.pendingUntil = data-model.md: accounts.reset.expiresAt in `…/identity/internal/webauthn/PasskeyStore.java`; Abschluss in `…/identity/internal/RegistrationCompletion.java`: bedingter Übergang `OPEN → USED` mit Zähler data-model.md: invitation_counter `open_resets`, Passwort-Hash ersetzen, alte Passkeys löschen, neue ohne `pendingUntil`, neue Ersatzcodes, data-model.md: accounts.lastResetAt, `ACTIVE`, `RESET_COMPLETED` in einer Transaktion (research R3, R6)
- [X] T048 [US2] `RegistrationExpiryJob`: `RESET`-Codes nach data-model.md: invitations.expiresAt → `EXPIRED` mit `RESET_CODE_EXPIRED` und Zähler data-model.md: invitation_counter `open_resets`, abgelaufene data-model.md: accounts.reset samt vorläufigen Passkeys entfernen, unterbliebenen Ablauf beim nächsten Lauf nachholen, in `…/identity/internal/registration/RegistrationExpiryJob.java`
- [X] T049 [US2] Abweisung nach dem zweiten Faktor für `RESET_PENDING` (`403 RESET_PENDING`, `LOGIN_REFUSED_RESET_PENDING`) in `…/identity/internal/PasskeyLoginHandlers.java`, `…/identity/internal/LoginService.java` und `…/identity/internal/AuthFlow.java` (nach T031, gleiche Dateien)
- [X] T050 [US2] `AccountAdministration.createResetCode` in `backend/src/main/java/de/vera/next/identity/AccountAdministration.java` und `…/identity/internal/administration/MongoAccountAdministration.java`; Befehl `reset-code` in `backend/src/main/java/de/vera/next/maintenance/MaintenanceCommand.java`, `MaintenanceOperations.java`; `docs/operations/maintenance.md` ergänzen (nach T032)
- [X] T051 [US2] Datenschutzhinweise für das Zurücksetzen (Spec FR-021): Ergänzung in `frontend/src/features/reset/privacyNoticeReset.md` (Inhalt vom Verantwortlichen; bis dahin Platzhalter, den der Produktions-Build ablehnt) und Prüfung in `frontend/scripts/check-privacy-notice.mjs` — **Umsetzung:** Platzhalter wird nicht angezeigt; `npm run check:privacy -- --production` lehnt ihn ab, `npm run check` warnt nur, damit CI-Image und E2E bauen (P-16).
- [X] T052 [US2] Feste Rücksetzcodes für E2E nur im Profil `local` über `VERA_SEED_RESET_CODES` in `backend/src/localDev/java/de/vera/next/identity/localdev/LocalAccountSeeder.java` und `frontend/e2e/support/codes.mjs` (quickstart.md) — **Entfallen (Umsetzung Phase 5):** Die E2E-Tests lesen den Code aus der einmaligen Anzeige des Administrators; ein vorab gesäter Code passt nicht zu den gesäten Konten, die erst im Test ihre Ersteinrichtung durchlaufen.
- [X] T053 [US2] Seiten `frontend/src/features/reset/ResetCodePage.tsx`, `ResetPasswordPage.tsx`, `frontend/src/features/reset/resetApi.ts`; Wiederverwendung von `frontend/src/features/auth/PasskeyEnrollmentPage.tsx` für `/zugang-zuruecksetzen/passkey`; Rücksetz- und Widerrufsdialog in `frontend/src/features/admin/AccountsPage.tsx`; Hinweis `RESET_PENDING` mit Link in `frontend/src/features/auth/SecondFactorPage.tsx` und Link „Zugang verloren?“ in `LoginPage.tsx` (contracts/ui.md)

**Checkpoint**: Verlorene Zugänge lassen sich ohne Startpasswort neu einrichten.

---

## Phase 6: User Story 3 – Konto entsperren (Priority: P3)

**Goal**: Entsperren stellt den Zustand vor der Sperre her; einmaliger Hinweis; Zugangsverlauf auf der Kontoseite; Notweg `unlock`.

**Independent Test**: Gesperrtes Konto entsperren; Anmeldung gelingt, Hinweis erscheint einmal, Mandate unverändert (spec.md US3).

### Tests for User Story 3 ⚠️

- [X] T054 [P] [US3] Integrationstest `…/test/identity/AccountUnlockIT.java`: Entsperren mit erneuter Anmeldung, `409 NOT_LOCKED`, Rückkehr zu `ACTIVE` bzw. `RESET_PENDING` mit weiter verwendbarem Code (US3-3), data-model.md: accounts.lock entfernt (Vermerk und `lockedBy` gelöscht), data-model.md: accounts.lastLock ersetzt, data-model.md: accounts.unlockNoticePending gesetzt, `ACCOUNT_UNLOCKED`; Ereignis nicht speicherbar → keine Änderung; bekannte Geräte nicht wiederhergestellt; `notice` in `GET /api/auth/session` bis zur Quittung, danach nicht mehr; `GET /api/account/access-history` mit `lastResetAt` und `lastLock` ohne Vermerk und Administrator (Spec FR-009, FR-017, FR-020)
- [X] T055 [P] [US3] Frontend-Tests: Hinweis nach Entsperrung mit „Verstanden“ in `frontend/src/app/Layout.test.tsx`; Abschnitt „Verlauf Ihres Zugangs“ in `frontend/src/features/auth/AccountPage.test.tsx`; Entsperr-Dialog in `frontend/src/features/admin/AccountsPage.test.tsx`
- [X] T056 [P] [US3] Befehl `unlock` in `backend/src/test/java/de/vera/next/maintenance/MaintenanceCommandTest.java` und `MaintenanceIT.java` (Akteur `OPERATOR`, Spec FR-014)
- [X] T057 [P] [US3] E2E `frontend/e2e/us16-entsperren.spec.ts` (US3-Szenarien 1, 2, 4) — **Umsetzung:** Konten `e2eadmin.11` und `e2e.69`; die CI sät dafür 12 statt 10 Administratoren (`.github/workflows/ci.yml`).

### Implementation for User Story 3

- [X] T058 [US3] `AccountLockService.unlock` in `…/identity/internal/administration/AccountLockService.java` (Transaktion, Ereignis mit `requireInTransaction`, research R9) und `POST /api/admin/accounts/{accountId}/unlock` (Pfad-IDs nach data-model.md: Validierungsregeln Pfad-IDs) in `AccountAdministrationController.java`
- [X] T059 [US3] `notice` im Schritt `AUTHENTICATED` in `…/identity/internal/AuthFlow.java`; `POST /api/account/notice/acknowledgement` und `GET /api/account/access-history` in `…/identity/internal/web/AccountController.java` (contracts/openapi.yaml: AccessHistory)
- [X] T060 [US3] `AccountAdministration.unlock` in `backend/src/main/java/de/vera/next/identity/AccountAdministration.java` und `MongoAccountAdministration.java`; Befehl `unlock` in `backend/src/main/java/de/vera/next/maintenance/MaintenanceCommand.java`, `MaintenanceOperations.java`; `docs/operations/maintenance.md` ergänzen (nach T050)
- [X] T061 [US3] Entsperr-Dialog in `frontend/src/features/admin/AccountsPage.tsx`; Hinweis in `frontend/src/app/Layout.tsx`; Abschnitt „Verlauf Ihres Zugangs“ in `frontend/src/features/auth/AccountPage.tsx` und `frontend/src/features/auth/accountApi.ts` (contracts/ui.md)

**Checkpoint**: Alle User Stories umgesetzt.

---

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T062 [P] Architekturtest in `backend/src/test/java/de/vera/next/architecture/ModuleStructureTest.java`: `identity.internal.administration` und `identity.internal.reset` ohne Typen aus `mandate`; Felder von `ManagedAccountView` ohne Faktoren und Mandatsangaben; `maintenance` nutzt nur `AccountAdministration`; Produktionscode ruft die Bereitstellung mit Startpasswort nicht auf, nur `localDev` und Tests (contracts/modules.md, research R14, plan T-K12)
- [X] T063 [P] Dokumentation: `backend/src/main/java/de/vera/next/identity/README.md` (Sperre, Rücksetzcode, Neueinrichtung, Endpunkte, Tests), `specs/001-mandatsverwaltung/contracts/modules.md` (Ergänzungen aus contracts/modules.md), Hinweis auf das entfallene Startpasswort in `specs/002-kontofreigabe/data-model.md`, `docs/operations/production-readiness.md` (P-13 Kontoverwaltung erfüllt)
- [X] T064 [P] Sicherheitsinventar und ASVS-Nachweis: `docs/operations/security-inventory.md` um neue Felder, Codeart und Endpunkte ergänzen; in `specs/003-kontoverwaltung/asvs-level2.md` je Zeile den abdeckenden Test nennen
- [X] T065 Ausdrückliche Sicherheitsprüfung (Constitution I, Änderungen an Authentifizierung: Anmeldung gesperrter Konten, Faktor `FACTOR_RESET_CODE`) gegen `specs/003-kontoverwaltung/checklists/security.md` und plan.md §Threat Model; Ergebnis in `specs/003-kontoverwaltung/security-review.md` — **Ergebnis:** drei fehlende Nachweise ergänzt (`AccountManagementCsrfIT`, `ResetIT.noCompletionWithoutPasskey`, `ResetPendingLoginIT.noSessionWithoutRefusalEvent`), keine Schwachstelle im Code; von einem menschlichen Prüfer bestätigt am 2026-12-06.
- [ ] T066 `./gradlew -p backend check`, `npm --prefix frontend run check`, `npm --prefix frontend run e2e` und die manuelle Abnahme aus `specs/003-kontoverwaltung/quickstart.md` durchlaufen; je Schritt den abdeckenden Test in quickstart.md eintragen; dabei SC-002 (Zeiten) und SC-006 (Ereignisse) prüfen — **Stand Phase 7:** `backend check` und `frontend check` grün, Abdeckung je Schritt sowie SC-002 und SC-006 in quickstart.md eingetragen; E2E in der CI grün (PR #6, 2026-12-05: 51 bestanden, `us14` bis `us17` alle grün, 1 übersprungen: `us12` nur auf leerer Instanz); offen: die manuelle Abnahme mit echtem Passkey auf der Zielumgebung.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sofort
- **Foundational (Phase 2)**: nach Phase 1; T004 zuerst schreiben (Risikotest, rot bis T011/T013); blockiert alle Stories
- **US4 (Phase 3)**: nach Phase 2
- **US1 (Phase 4)**: nach Phase 2; Oberfläche baut auf T022 auf, Backend unabhängig von US4
- **US2 (Phase 5)**: nach Phase 2; Tests können gesperrte Konten direkt anlegen; T049 nach T031, T050 nach T032
- **US3 (Phase 6)**: nach US1 (braucht `AccountLockService`); T060 nach T050
- **Polish (Phase 7)**: nach den gewünschten Stories

### Within Each User Story

- Tests zuerst und rot, dann Dienst, dann Controller, dann Oberfläche
- `AccountAdministrationController.java` in T021, T030, T044, T058 nacheinander
- `AccountLockService.java` in T029 und T058 nacheinander
- `PasskeyLoginHandlers.java`, `LoginService.java`, `AuthFlow.java` in T016, T031, T049, T059 nacheinander
- `MaintenanceCommand.java` und `AccountAdministration.java` in T032, T050, T060 nacheinander
- `AccountsPage.tsx` und `AccountsPage.test.tsx` in T019/T022, T026/T033, T040/T053, T055/T061 nacheinander
- `MaintenanceCommandTest.java` und `MaintenanceIT.java` in T027, T041, T056 nacheinander

### Parallel Opportunities

- Phase 1: T001 bis T003 parallel
- Phase 2: T005, T006 und T017 parallel; T007 bis T016 überwiegend nacheinander (gleiche Dateien)
- In jeder Story die Testaufgaben mit [P] parallel, soweit sie nicht dieselbe Datei ändern (siehe oben)
- US2-Backend (T043–T048) kann parallel zu US1-Oberfläche (T033) laufen
- Phase 7: T062 bis T064 parallel

---

## Parallel Example: User Story 2

```bash
# Tests für US2 gemeinsam starten (alle müssen zunächst fehlschlagen):
Task: "T034 ResetCodeIT.java"
Task: "T035 ResetIT.java"
Task: "T036 ResetConcurrencyIT.java"
Task: "T037 security/ResetThrottleIT.java"
Task: "T038 ResetMarkerLeakIT.java"
Task: "T039 ResetPendingLoginIT.java"
Task: "T042 e2e/us15-zuruecksetzen.spec.ts"

# Unabhängige Bausteine danach parallel:
Task: "T043 ResetCodeService.java"
Task: "T045 reset/ResetService.java"
Task: "T051 privacyNoticeReset.md und Build-Prüfung"
Task: "T052 LocalAccountSeeder.java"
```

---

## Implementation Strategy

### MVP First

1. Phase 1 und 2; scheitert T004 aus einem anderen Grund als fehlender Umsetzung, zuerst den Ausweichweg festlegen
2. US4 und US1: Übersicht und Sperren – ab hier gibt es eine Sofortmaßnahme bei Verdacht auf Missbrauch
3. **Anhalten und prüfen** mit quickstart.md, Schritte 1, 2, 8, 9 und 10 (`lock`)

### Incremental Delivery

1. US2: Zurücksetzen – erst damit ist ein Konto nach Verlust aller Faktoren wieder nutzbar
2. US3: Entsperren, Hinweis und Zugangsverlauf
3. Phase 7 vor jedem Produktivbetrieb

Vor dem Produktivbetrieb außerdem nötig: Unterschrift zu R-16 in docs/risk-acceptance.md
(Spec FR-019) und der Text der Datenschutzhinweise für das Zurücksetzen (Spec FR-021, T051).

---

## Notes

- [P] = andere Dateien, keine Abhängigkeit von offenen Aufgaben
- Jede Aufgabe beginnt mit einem fehlschlagenden Test; Umsetzungsaufgaben ohne eigene
  Testnennung werden durch die vorangehenden Testaufgaben ihrer Phase abgedeckt
- Nach jeder Aufgabe oder logischen Gruppe committen
- Anmeldung, Autorisierung, Kryptografie und Eingabeprüfung brauchen eine ausdrückliche
  Sicherheitsprüfung (Constitution I, T065)

---

description: "Aufgabenliste für Feature 002 Kontofreigabe durch Administrator"
---

# Tasks: Kontofreigabe durch Administrator

**Input**: Entwurfsdokumente in `specs/002-kontofreigabe/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md),
[asvs-level2.md](asvs-level2.md)

**Tests**: Pflicht. Constitution VI verlangt für jede Verhaltensänderung zuerst einen
fehlschlagenden Test. Testaufgaben stehen vor der zugehörigen Umsetzung und MÜSSEN vor ihr rot
sein. Testschichten nach Constitution VII.

**Organization**: Aufgaben sind nach User Stories gruppiert. Reihenfolge der Story-Phasen:
US1 → US2 → US5 → US3 → US4 → US6. US5 (P1) folgt auf US2, weil die Ersteinrichtung den
Ablauf der Kontoanlage aus US2 nutzt (spec.md, FR-027); bis dahin legen Tests und das Profil
`local` Administratoren über `AccountProvisioning` an.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel ausführbar (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: zugehörige User Story (US1 bis US6 aus spec.md)
- Feldregeln stehen in [data-model.md](data-model.md); Aufgaben verweisen darauf als
  `data-model.md: Sammlung.feld` und wiederholen die Regeln nicht.

## Path Conventions

- Backend: `backend/src/main/java/de/vera/next/<modul>/` (öffentliche API im Wurzelpaket, Rest
  unter `internal/`); neue interne Pakete `identity/internal/invitation/` (Abkürzung `…/invitation/`)
  und `identity/internal/registration/` (`…/registration/`); Tests unter
  `backend/src/test/java/de/vera/next/<modul>/`, Testdaten-Code unter `backend/src/localDev/`
- Frontend: `frontend/src/`, Unit-Tests neben dem Code, E2E unter `frontend/e2e/`
- Vertrag: Die Ergänzung `contracts/openapi.yaml` wird in
  `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammengeführt (Quelle für
  `npm run generate:api`)

---

## Phase 1: Setup (gemeinsame Infrastruktur)

**Purpose**: Geheimnis, Vertrag, Dokumentrahmen

- [X] T001 `generateLocalSecrets` in `backend/build.gradle.kts` schreibt zusätzlich `VERA_INVITATION_KEY` (256 Bit, Base64) in `.env`, ohne eine vorhandene `.env` zu überschreiben; `compose.yaml` reicht die Variable an die Anwendung durch (research R5)
- [X] T002 [P] Starttest zuerst in `backend/src/test/java/de/vera/next/identity/InvitationKeyStartupTest.java` und `backend/src/test/java/de/vera/next/StartupSafetyTest.java` (fehlender oder zu kurzer Schlüssel außerhalb des Profils `local` bricht den Start ab), dann Eigenschaft `invitationKey` in `backend/src/main/java/de/vera/next/identity/internal/IdentityProperties.java` (research R5, plan T-A7)
- [X] T003 [P] Vertrag zusammenführen: Pfade, Schemas und erweitertes `AuthState` aus `specs/002-kontofreigabe/contracts/openapi.yaml` in `specs/001-mandatsverwaltung/contracts/openapi.yaml` übernehmen (Version 1.2.0), Typen mit `npm --prefix frontend run generate:api` nach `frontend/src/shared/api/schema.d.ts` erzeugen; `check:api` muss grün sein
- [X] T004 [P] ADR `docs/adr/0008-kontoanlage-mit-einladungscode-und-freigabe.md` anlegen (Entscheidungen research R1–R6, R15–R17; Status „angenommen“) und `docs/adr/0003-authentication-and-security-level.md` um Verweis ergänzen

---

## Phase 2: Foundational (blockierende Voraussetzungen)

**Purpose**: Risikotest, Rollen, Status, Anmeldeschritte, Zugriffsmatrix, Ereignisse. Keine
Story beginnt vor Abschluss dieser Phase.

### Risikotest zuerst (plan.md, Umsetzungsreihenfolge Schritt 1)

- [ ] T005 Spike-Integrationstest `backend/src/test/java/de/vera/next/identity/RegistrationPasskeySpikeIT.java`: Passkey-Registrierung über `/webauthn/register/options` und `/webauthn/register` für ein Konto im Status `REGISTERING` mit `SoftwarePasskey`; Passkey-Eintrag mit `pendingUntil`; TTL-Index entfernt Konto und Passkey nach Fristende (data-model.md: accounts.registrationExpiresAt, passkeys.pendingUntil; research R4). Scheitert er, Ausweichweg aus plan.md (Zustand nur in der Sitzung) in research.md festhalten, bevor weitergearbeitet wird

### `shared` und `audit`

- [ ] T006 [P] `Authorities.ADMINISTRATOR` und `ADMINISTRATOR_ROLE` in `backend/src/main/java/de/vera/next/shared/Authorities.java`; `UsageKind.INVITATION_CREATE` in `backend/src/main/java/de/vera/next/shared/UsageKind.java` mit Grenze nach data-model.md: usage_limits `INVITATION_CREATE` in `backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java`; Test zuerst in `backend/src/test/java/de/vera/next/web/UsageLimiterIT.java` (Kalendertag Europe/Berlin, Spec FR-007)
- [ ] T007 [P] Neue Werte in `backend/src/main/java/de/vera/next/audit/SecurityEventType.java` (data-model.md: security_events, Tabelle neue Typen) und `ChangeActor`-Werte `SYSTEM`/`OPERATOR` für Ereignisse prüfen bzw. ergänzen in `backend/src/main/java/de/vera/next/audit/SecurityEvent.java`
- [ ] T008 Feld `expiresAt` (data-model.md: security_events.expiresAt) in `backend/src/main/java/de/vera/next/audit/SecurityEvent.java` und `backend/src/main/java/de/vera/next/audit/internal/MongoSecurityEventLog.java`, TTL-Index in `backend/src/main/java/de/vera/next/audit/internal/AuditIndexes.java`; Test zuerst in `backend/src/test/java/de/vera/next/audit/SecurityEventExpiryIT.java` (Ereignis mit `expiresAt` verschwindet, ohne bleibt; Datenbankrolle weiter ohne `remove`, ADR 0006)

### `identity`: Konto, Rollen, Schritte

- [ ] T009 Unit-Test zuerst `backend/src/test/java/de/vera/next/identity/AccountStateTest.java`: Zustände und Übergänge laut data-model.md: accounts.status (Zustandsdiagramm), `canLogIn` für `REGISTERING`, `PENDING_APPROVAL`, `REJECTED`
- [ ] T010 `AccountStatus` um `REGISTERING`, `PENDING_APPROVAL`, `REJECTED` erweitern in `backend/src/main/java/de/vera/next/identity/internal/AccountStatus.java`; `Account` um Rollenmenge und Felder data-model.md: accounts.roles, accounts.registrationExpiresAt, accounts.registeredAt, accounts.invitationId, accounts.approvedAt, accounts.approvedBy, accounts.rejectedAt, accounts.rejectedBy, accounts.purgeAt in `backend/src/main/java/de/vera/next/identity/internal/Account.java`
- [ ] T011 Öffentliches `AccountRole` in `backend/src/main/java/de/vera/next/identity/AccountRole.java`; `AccountProvisioning.provision(…, Set<AccountRole> roles)`, `grantRole`, `revokeRole` in `backend/src/main/java/de/vera/next/identity/AccountProvisioning.java` und `backend/src/main/java/de/vera/next/identity/internal/MongoAccountProvisioning.java` (contracts/modules.md); Test zuerst in `backend/src/test/java/de/vera/next/identity/AccountProvisioningIT.java` (mindestens eine Rolle, mindestens ein Administrator bleibt, Ereignisse `ROLE_GRANTED`/`ROLE_REVOKED`)
- [ ] T012 Migration `role` → `roles` beim Start (idempotent) und neue Indizes (data-model.md: accounts Index (`status`, `registeredAt`), TTL auf accounts.registrationExpiresAt, passkeys.pendingUntil) in `backend/src/main/java/de/vera/next/identity/internal/IdentityIndexes.java` und `backend/src/main/java/de/vera/next/identity/internal/AccountRepository.java`; Test zuerst in `backend/src/test/java/de/vera/next/identity/RoleMigrationIT.java` (Konten aus 001 erhalten `[TRUSTED_PERSON]`, zweiter Start ändert nichts)
- [ ] T013 `LoginStep` um `REGISTRATION_PASSWORD`, `REGISTRATION_PASSKEY`, `AWAITING_APPROVAL` erweitern (data-model.md: Anmeldeschritte) in `backend/src/main/java/de/vera/next/identity/internal/LoginStep.java` und `backend/src/main/java/de/vera/next/identity/internal/LoginSteps.java`; Rollen bei jeder Anfrage aus `accounts` (research R2, R7); `AccountUserDetails`/`AccountPrincipal` ohne Rollen-Cache
- [ ] T014 Matrixtest zuerst: `backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java` um alle Schritte aus T013, Rollenkombinationen (nur Vertrauensperson, nur Administrator, beide) und die neuen Operationen erweitern; erwartete Ergebnisse nach research R7 (Tabelle) und Spec FR-014, FR-020, FR-023; `ACCESS_DENIED` bei verweigerten Zugriffen (SC-003)
- [ ] T015 Zugriffsregeln in `backend/src/main/java/de/vera/next/identity/internal/SecurityConfiguration.java` und `backend/src/main/java/de/vera/next/identity/internal/LoginStepGuardFilter.java` nach research R7: `/api/registration/**`, `/api/account/**` auch in `AWAITING_APPROVAL`, `/api/admin/**` nur `ADMINISTRATOR`, übrige `/api/**` nur `TRUSTED_PERSON`; Passkey- und Ersatzcode-Endpunkte auch in `REGISTRATION_PASSKEY`; erneute Anmeldung in `AWAITING_APPROVAL` erlaubt
- [ ] T016 `AuthState` mit `roles` und `registrationExpiresAt` (contracts/openapi.yaml: AuthState) in `backend/src/main/java/de/vera/next/identity/internal/AuthFlow.java`; Test in `backend/src/test/java/de/vera/next/identity/LoginIT.java` ergänzen
- [ ] T017 Sitzungen und Geräte beim Wechsel nach `REJECTED` beenden wie bei `DISABLED` (001-FR-038) in `backend/src/main/java/de/vera/next/identity/internal/SessionPolicyFilter.java`; Test zuerst in `backend/src/test/java/de/vera/next/identity/SessionLifetimeIT.java`

### `identity`: Codes (gemeinsam für US1, US2, US5)

- [ ] T018 [P] Unit-Test zuerst `backend/src/test/java/de/vera/next/identity/InvitationCodesTest.java`: Alphabet und Länge nach Spec FR-002, Normalisierung (Groß-/Kleinschreibung, Bindestriche, Leerraum; data-model.md: Validierungsregeln `code`), HMAC deterministisch und schlüsselabhängig, Zufallsquelle `SecureRandom`, Rohwert über 32 Zeichen abgewiesen
- [ ] T019 `InvitationCodes` (Erzeugen, Formatieren in Viererblöcken, Normalisieren, HMAC-SHA-256 mit `invitationKey`) in `backend/src/main/java/de/vera/next/identity/internal/invitation/InvitationCodes.java` (research R5)
- [ ] T020 `Invitation` und `InvitationRepository` mit Feldern data-model.md: invitations.kind, invitations.codeHash, invitations.note, invitations.status, invitations.createdAt, invitations.createdBy, invitations.expiresAt, invitations.usedAt, invitations.accountId, invitations.revokedAt, invitations.revokedBy, invitations.retainUntil und Indizes (eindeutiger `codeHash`, (`status`, `expiresAt`), TTL `retainUntil`) in `backend/src/main/java/de/vera/next/identity/internal/invitation/Invitation.java` und `…/invitation/InvitationRepository.java`; bedingte Übergänge laut Zustandsdiagramm data-model.md: invitations; Zählerdokumente data-model.md: invitation_counter._id (`open`, `admins`) und invitation_counter.version in `…/invitation/InvitationCounter.java`; Test zuerst in `backend/src/test/java/de/vera/next/identity/InvitationRepositoryIT.java`

### Frontend-Grundlagen

- [ ] T021 [P] Routing nach Schritt und Rollen (contracts/ui.md, Routen und Weiterleitung) in `frontend/src/app/Router.tsx` und `frontend/src/app/SessionContext.tsx`; Navigation „Mandate“/„Verwaltung“ je Rolle in `frontend/src/app/Layout.tsx`; Tests zuerst in `frontend/src/app/Router.test.tsx` (alle Schritte × Rollenkombinationen)
- [ ] T022 [P] Seitenpfade `/konto-anlegen/**`, `/freigabe-ausstehend`, `/verwaltung/**` in `PAGES` von `backend/src/main/java/de/vera/next/identity/internal/SecurityConfiguration.java` und in `backend/src/main/java/de/vera/next/web/internal/FrontendRoutes.java`; Test in `backend/src/test/java/de/vera/next/security/HttpSurfaceIT.java`

**Checkpoint**: Rollen, Schritte und Zugriffsmatrix stehen; Stories können beginnen.

---

## Phase 3: User Story 1 – Einladungscode erzeugen (Priority: P1) 🎯 MVP

**Goal**: Ein Administrator erzeugt, sieht und widerruft Einladungscodes.

**Independent Test**: Mit einem über `AccountProvisioning` angelegten Administrator Code erzeugen (einmal sichtbar), in der Liste ohne Wert sehen, widerrufen; Ereignisse prüfen (spec.md US1).

### Tests for User Story 1 ⚠️

- [ ] T023 [P] [US1] Integrationstest `backend/src/test/java/de/vera/next/identity/InvitationIT.java`: Erzeugen mit Vermerk (data-model.md: Validierungsregeln `note`), Wert nur in der 201-Antwort, Liste ohne Wert (FR-006), Widerruf nur `OPEN` (`409 NOT_OPEN`), Tagesgrenze 10 und Bestandsgrenze 20 auch bei gleichzeitiger Erzeugung (FR-007, research R10), erneute Anmeldung nur fürs Erzeugen (FR-001), Ereignisse `INVITATION_CREATED`/`INVITATION_REVOKED` ohne Wert und Vermerk (FR-021), Vorgang unterbleibt ohne Ereignis; Antworten mit dem Codewert tragen `Cache-Control: no-store` (FR-003)
- [ ] T024 [P] [US1] Frontend-Tests `frontend/src/features/admin/InvitationsPage.test.tsx` (einmalige Anzeige, Kopieren, Liste, Widerruf mit Nachfrage, erneute Anmeldung, leere Liste; der Codewert landet weder in `localStorage`, `sessionStorage`, IndexedDB noch in URL oder Verlauf und ist nach Verlassen der Anzeige nicht mehr im Zustand der Seite (FR-003); contracts/ui.md, Verwaltung)
- [ ] T025 [P] [US1] E2E `frontend/e2e/us8-einladung.spec.ts` (US1-Szenarien 1–4)

### Implementation for User Story 1

- [ ] T026 [US1] `InvitationService` (Erzeugen mit Vermerk nach data-model.md: invitations.note und Validierungsregeln `note`, Grenzen, Liste offener Codes, Widerruf; Vermerk-Löschung bei Widerruf nach Spec FR-004) in `backend/src/main/java/de/vera/next/identity/internal/invitation/InvitationService.java`
- [ ] T027 [US1] `InvitationController` für `GET/POST /api/admin/invitations`, `POST /api/admin/invitations/{id}/revocation` mit eigenen Eingabetypen (data-model.md: Validierungsregeln `note`, Pfad-IDs, unbekannte Felder) und `Reauthentication.valid` beim Erzeugen in `backend/src/main/java/de/vera/next/identity/internal/invitation/InvitationController.java`
- [ ] T028 [US1] `frontend/src/features/admin/adminApi.ts` und `frontend/src/features/admin/InvitationsPage.tsx`; Route `/verwaltung/einladungen`

**Checkpoint**: Codes lassen sich erzeugen und widerrufen.

---

## Phase 4: User Story 2 – Konto mit Einladungscode anlegen (Priority: P2)

**Goal**: Kontoanlage mit Code, Wartezeiten, Obergrenze, Abbruch; Ergebnis „Freigabe ausstehend“.

**Independent Test**: Mit gültigem Code ein Konto anlegen (Status `PENDING_APPROVAL`, Code verbraucht); mit ungültigem, abgelaufenem, widerrufenem oder benutztem Code entsteht keines (spec.md US2).

### Tests for User Story 2 ⚠️

- [ ] T029 [P] [US2] Integrationstest `backend/src/test/java/de/vera/next/identity/RegistrationIT.java`: vollständiger Ablauf (Einlösen, vergebene Benutzerkennung nach research R11, Passwort nach 001-FR-006/-054, Passkey, Ersatzcodes, Quittierung → `PENDING_APPROVAL`, data-model.md: accounts.registeredAt, accounts.invitationId), neue Sitzungs-ID beim Einlösen, neutrale Antworten für alle Ablehnungsgründe auch beim Abschluss (FR-009, `410 REGISTRATION_EXPIRED`), manipulierte Felder `roles`/`status`/`username` → 400 und `INPUT_REJECTED` (FR-013), Frist 60 Minuten und 15 Minuten Inaktivität (FR-012), vorläufiger Datensatz und Passkey nach 15 Minuten ohne Anfrage spätestens 5 Minuten später entfernt (data-model.md: accounts.registrationExpiresAt, passkeys.pendingUntil), Abbruch entfernt vorläufige Angaben sofort und Code bleibt gültig (US2-5), Datenschutzhinweise nicht Teil der API
- [ ] T030 [P] [US2] Nebenläufigkeitstest `backend/src/test/java/de/vera/next/identity/RegistrationConcurrencyIT.java`: derselbe Code in zwei gleichzeitigen Abschlüssen → höchstens ein Konto (FR-012, plan T-A6)
- [ ] T031 [P] [US2] Drosselungstest `backend/src/test/java/de/vera/next/security/InvitationThrottleIT.java`: Wartezeit je Browser-Cookie und gemeinsame Wartezeit ohne Cookie (FR-010), `429` mit `Retry-After`, Obergrenze 100 je Stundenfenster mit `TestClock` (nur geprüfte falsche Codes zählen), Bremse ohne Einfluss auf Anmeldungen, Ereignisse nach FR-021/FR-022 (keine Einzelereignisse während der Bremse, `INVITATION_INSTANCE_LIMIT_REACHED`, `INVITATION_INSTANCE_LIMIT_ENDED` mit Anzahl, `INVITATION_ATTACK_REPORTABLE` ab 10.000), `expiresAt` 1 Monat bei nicht zugeordneten Ereignissen (FR-024)
- [ ] T032 [P] [US2] Markerwert-Test erweitern in `backend/src/test/java/de/vera/next/security/MarkerValueLeakIT.java`: Codewert, Vermerk und eingegebene Kennung erscheinen nirgends in Logs, Ereignissen, Fehlern oder URLs (FR-003, FR-021)
- [ ] T033 [P] [US2] Frontend-Tests `frontend/src/features/registration/RegistrationCodePage.test.tsx`, `RegistrationPasswordPage.test.tsx` (Datenschutzhinweise vor dem Codefeld, Feldattribute, neutrale Meldungen, Wartezeit, Restzeit, Abbruch, versteckte Benutzerkennung; contracts/ui.md, Kontoanlage)
- [ ] T034 [P] [US2] E2E `frontend/e2e/us9-konto-anlegen.spec.ts` (US2-Szenarien 1–5; Kleinbuchstaben ohne Bindestriche eingeben)

### Implementation for User Story 2

- [ ] T035 [US2] Zählweg je Browser: Cookie `__Host-VERA_REG` bzw. `VERA_REG` lokal (research R6) und Nutzung von `LoginThrottle` mit Konto-Schlüssel und Zählweg nach data-model.md: login_throttles (Ergänzung: Konto-Schlüssel `invitation`, Zählweg Cookie-Hash bzw. `NO_COOKIE`) in `backend/src/main/java/de/vera/next/identity/internal/invitation/InvitationThrottle.java`
- [ ] T036 [US2] `InvitationAttemptLimit` mit data-model.md: invitation_attempts._id, invitation_attempts.failures, invitation_attempts.limitReported, invitation_attempts.rejectedDuringLimit, invitation_attempts.summaryReported, invitation_attempts.rejectedTotal, invitation_attempts.attackReported, invitation_attempts.expiresAt (Grenze und TTL dort) und den Ereignissen der Bremse in `backend/src/main/java/de/vera/next/identity/internal/invitation/InvitationAttemptLimit.java`
- [ ] T037 [US2] `RegistrationService`: Einlösen (Drosselung, Prüfung `OPEN` und `expiresAt`, Sitzungszustand `registration`, Benutzerkennung nach research R11), Passwort (vorläufiger Datensatz data-model.md: accounts.status `REGISTERING`, accounts.registrationExpiresAt einschließlich Fortschreiben bei jeder Anfrage der Kontoanlage), Abschluss in einer Transaktion (data-model.md: invitations.status `OPEN → USED`, accounts.status `REGISTERING → PENDING_APPROVAL`, Entfernen von accounts.registrationExpiresAt und passkeys.pendingUntil), Abbruch; Ereignis `ACCOUNT_REGISTERED` in `backend/src/main/java/de/vera/next/identity/internal/registration/RegistrationService.java`
- [ ] T038 [US2] Passkey-Registrierung im Schritt `REGISTRATION_PASSKEY` setzt und schreibt data-model.md: passkeys.pendingUntil fort in `backend/src/main/java/de/vera/next/identity/internal/webauthn/PasskeyStore.java`; Ersatzcode-Quittierung schließt im Schritt `REGISTRATION_PASSKEY` die Kontoanlage ab statt der Erstanmeldung in `backend/src/main/java/de/vera/next/identity/internal/AuthFlow.java`
- [ ] T039 [US2] `RegistrationController` für `POST /api/registration/invitation`, `POST /api/registration/password`, `DELETE /api/registration` (contracts/openapi.yaml) in `backend/src/main/java/de/vera/next/identity/internal/registration/RegistrationController.java`
- [ ] T040 [US2] Datenschutzhinweise: Der freigegebene Text liegt bereits in `frontend/src/features/registration/privacyNotice.md` (Stand 05.2018, unverändert übernommen); Darstellung auf `/konto-anlegen` und Build-Prüfung in `frontend/scripts/check-privacy-notice.mjs` (Abbruch außerhalb des Ziels `local`, research R16); Aufnahme in `npm run check` in `frontend/package.json`
- [ ] T041 [US2] Seiten `frontend/src/features/registration/RegistrationCodePage.tsx`, `RegistrationPasswordPage.tsx`, Wiederverwendung von `frontend/src/features/auth/PasskeyEnrollmentPage.tsx` für `/konto-anlegen/passkey`, `frontend/src/features/registration/registrationApi.ts`; Link auf `/anmelden` in `frontend/src/features/auth/LoginPage.tsx`

**Checkpoint**: Konten lassen sich mit Code anlegen und warten auf Freigabe.

---

## Phase 5: User Story 5 – Ersteinrichtung durch den ersten Administrator (Priority: P1)

**Goal**: Auf einer leeren Instanz wird der Erste mit Einrichtungscode Administrator.

**Independent Test**: Leere Instanz, `setup-code`, Kontoanlage → sofort `ACTIVE` mit `[ADMINISTRATOR]`; zweiter `setup-code` abgewiesen (spec.md US5).

### Tests for User Story 5 ⚠️

- [ ] T042 [P] [US5] Integrationstest `backend/src/test/java/de/vera/next/identity/FirstAdministratorSetupIT.java`: Erzeugen nur ohne Administrator, früherer Code ungültig, 24 Stunden (data-model.md: invitations.kind, invitations.expiresAt), Einlösen wie Einladungscode, Abschluss → data-model.md: accounts.status `ACTIVE`, accounts.roles `[ADMINISTRATOR]` ohne Freigabe; danach jeder Einrichtungscode neutral abgewiesen; zwei gleichzeitige Ersteinrichtungen → höchstens ein Administrator (Zähler data-model.md: invitation_counter `admins`); ohne Code keine Kontoanlage auf leerer Instanz (FR-027, SC-001)
- [ ] T043 [P] [US5] Test `backend/src/test/java/de/vera/next/maintenance/MaintenanceCommandTest.java` und `MaintenanceIT.java` erweitern: `setup-code` gibt den Wert nur auf stdout des Werkzeugs aus, nie über das Logging (research R3), Ereignis `SETUP_CODE_CREATED`, Abbruch bei vorhandenem Administrator
- [ ] T044 [P] [US5] E2E `frontend/e2e/us12-ersteinrichtung.spec.ts` (US5-Szenarien 1–4) gegen einen eigenen, frisch gestarteten Stack mit `VERA_SEED=none` und eigenem Port; Hilfsfunktion `frontend/e2e/support/maintenance.ts` ruft das Wartungswerkzeug über `docker compose exec` mit dem Befehl `setup-code` auf (Aufruf wie docs/operations/maintenance.md) und liest den Code aus stdout; Start des Stacks und Aufruf in `frontend/package.json` als Skript `e2e:setup` und im CI-Workflow `.github/workflows/` als eigener Schritt

### Implementation for User Story 5

- [ ] T045 [US5] Öffentliche Schnittstelle `SetupCodes` in `backend/src/main/java/de/vera/next/identity/SetupCodes.java` und Umsetzung in `backend/src/main/java/de/vera/next/identity/internal/invitation/MongoSetupCodes.java` (contracts/modules.md)
- [ ] T046 [US5] Abschluss mit `kind = SETUP` in `backend/src/main/java/de/vera/next/identity/internal/registration/RegistrationService.java`: Prüfung „kein Administrator“ und Zähler `admins` in derselben Transaktion, `ACTIVE` mit `[ADMINISTRATOR]`, alle `SETUP`-Einträge ungültig, Ereignisse `ACCOUNT_REGISTERED` und `ROLE_GRANTED` (Akteur `SYSTEM`)
- [ ] T047 [US5] Befehl `setup-code` in `backend/src/main/java/de/vera/next/maintenance/MaintenanceCommand.java`, `MaintenanceOperations.java`, `MaintenanceRunner.java`; Beschreibung in `docs/operations/maintenance.md`
- [ ] T048 [US5] Weiterleitung nach Ersteinrichtung auf `/verwaltung/einladungen` mit Hinweis auf zweiten Administrator in `frontend/src/features/admin/InvitationsPage.tsx` (contracts/ui.md, Ersteinrichtung)

**Checkpoint**: Eine neue Instanz lässt sich ohne Testdaten einrichten (SC-006).

---

## Phase 6: User Story 3 – Konto freischalten oder ablehnen (Priority: P3)

**Goal**: Administratoren entscheiden über ausstehende Konten; Ablauf nach 30 Tagen.

**Independent Test**: Ein Konto freischalten (danach Mandatsfunktionen), ein zweites ablehnen (danach keine Anmeldung) (spec.md US3).

### Tests for User Story 3 ⚠️

- [ ] T049 [P] [US3] Integrationstest `backend/src/test/java/de/vera/next/identity/ApprovalIT.java`: Liste nach FR-015 (contracts/openapi.yaml: PendingAccount, ohne Zugangsdaten), Freischalten mit erneuter Anmeldung (FR-016), Ablehnen ohne, Wirkung mit der nächsten Anfrage (SC-004), Ablehnung entfernt Zugangsdaten und Passkeys und beendet Sitzungen (FR-017, data-model.md: accounts.rejectedAt, accounts.rejectedBy, accounts.purgeAt), `409 NOT_PENDING` bei zweiter Entscheidung, eigenes Konto abgewiesen, Rollen unverändert (FR-019), Vermerk nach Entscheidung gelöscht (FR-004), Ereignisse `ACCOUNT_APPROVED`/`ACCOUNT_REJECTED`
- [ ] T050 [P] [US3] Integrationstest mit `TestClock` `backend/src/test/java/de/vera/next/identity/RegistrationExpiryJobIT.java`: automatische Ablehnung nach 30 Tagen (FR-018), Codes nach `expiresAt` → `EXPIRED` mit Ereignis, Bereinigung abgelehnter Konten nach data-model.md: accounts.purgeAt (nur `_id`, `username`, `status` bleiben), beendete Codes ohne Vermerk mit data-model.md: invitations.retainUntil, Zusammenfassung der Bremse nach Fensterende, gleichzeitige Freigabe und Ablehnung (Spec Edge Cases), idempotent bei zwei Läufen
- [ ] T051 [P] [US3] Frontend-Tests `frontend/src/features/admin/ApprovalsPage.test.tsx` (Nachfrage mit Benutzerkennung und Folgen, erneute Anmeldung beim Freischalten, `NOT_PENDING`, leere Liste)
- [ ] T052 [P] [US3] E2E `frontend/e2e/us10-freigabe.spec.ts` (US3-Szenarien 1–5)

### Implementation for User Story 3

- [ ] T053 [US3] `ApprovalService` (Liste, Freischalten, Ablehnen mit `SessionTermination`, bedingte Übergänge nach research R8) in `backend/src/main/java/de/vera/next/identity/internal/registration/ApprovalService.java`
- [ ] T054 [US3] `ApprovalController` für `/api/admin/pending-accounts/**` in `backend/src/main/java/de/vera/next/identity/internal/registration/ApprovalController.java`
- [ ] T055 [US3] `RegistrationExpiryJob` (stündlich und beim Start wie `ArchivingJob`; Ablehnung nach 30 Tagen, Ablauf von Codes, Bereinigung nach `purgeAt`, Zusammenfassung der Bremse) in `backend/src/main/java/de/vera/next/identity/internal/registration/RegistrationExpiryJob.java`
- [ ] T056 [US3] `frontend/src/features/admin/ApprovalsPage.tsx` und Erweiterung von `frontend/src/features/admin/adminApi.ts`; Route `/verwaltung/freigaben`

**Checkpoint**: Neue Vertrauenspersonen können vollständig aufgenommen werden.

---

## Phase 7: User Story 4 – Warten auf Freigabe (Priority: P4)

**Goal**: Nicht freigeschaltete Konten sehen den Hinweis und verwalten ihren Zugang, aber keine Mandate.

**Independent Test**: Mit Konto `PENDING_APPROVAL` anmelden; nur Hinweis, Abmelden und Zugangsverwaltung erreichbar; Mandatsaufrufe abgewiesen und protokolliert (spec.md US4).

### Tests for User Story 4 ⚠️

- [ ] T057 [P] [US4] Integrationstest `backend/src/test/java/de/vera/next/identity/AwaitingApprovalIT.java`: Anmeldung mit beiden Faktoren → `AWAITING_APPROVAL`; jede Mandatsoperation → 403 und `ACCESS_DENIED` (FR-014, SC-003); Passwort, Passkeys, Ersatzcodes und Sitzungen mit erneuter Anmeldung änderbar; nach Freigabe ohne neue Anmeldung `AUTHENTICATED`
- [ ] T058 [P] [US4] Frontend-Test `frontend/src/features/registration/AwaitingApprovalPage.test.tsx` (Abfrage beim Laden und bei Rückkehr in den Tab)
- [ ] T059 [P] [US4] E2E `frontend/e2e/us11-warten.spec.ts` (US4-Szenarien 1–3)

### Implementation for User Story 4

- [ ] T060 [US4] `frontend/src/features/registration/AwaitingApprovalPage.tsx`, Route `/freigabe-ausstehend`, `/konto` auch in `AWAITING_APPROVAL` in `frontend/src/app/Router.tsx` und `frontend/src/features/auth/AccountPage.tsx`
- [ ] T061 [US4] Zugangsverwaltung im Schritt `AWAITING_APPROVAL` freigeben: Passwortwechsel, Passkeys, Ersatzcodes und Sitzungen in `backend/src/main/java/de/vera/next/identity/internal/web/AccountController.java` sowie erneute Anmeldung (Passwort und Passkey) in `backend/src/main/java/de/vera/next/identity/internal/Reauthentication.java` und `LoginStepGuardFilter.java` für diesen Schritt zulassen; Mandatsendpunkte bleiben gesperrt (FR-014)

**Checkpoint**: Spec-Rahmenbedingung „nichts bearbeiten vor der Freigabe“ ist erfüllt und nachgewiesen.

---

## Phase 8: User Story 6 – Rolle Administrator vergeben und entziehen (Priority: P5)

**Goal**: Administratoren verwalten Rollen anderer Konten; Notweg im Wartungswerkzeug.

**Independent Test**: Mit zwei Administratoren und einer Vertrauensperson Rollen ändern; Wirkung mit der nächsten Anfrage, letzter Administrator geschützt (spec.md US6).

### Tests for User Story 6 ⚠️

- [ ] T062 [P] [US6] Integrationstest `backend/src/test/java/de/vera/next/identity/RoleManagementIT.java`: `GET /api/admin/accounts` ohne Zugangsdaten (contracts/openapi.yaml: AccountRoles), `PUT …/roles` mit erneuter Anmeldung, nicht eigenes Konto (`OWN_ACCOUNT`), nur `ACTIVE` (`NOT_ACTIVE`), leere Menge → 400, letzter Administrator (`LAST_ADMINISTRATOR`) auch bei zwei gleichzeitigen Entzügen (data-model.md: invitation_counter `admins`), Wirkung mit der nächsten Anfrage, Konto mit beiden Rollen sieht nur eigene Mandate (FR-023), Ereignisse `ROLE_GRANTED`/`ROLE_REVOKED`
- [ ] T063 [P] [US6] Wartungsbefehle `admin grant|revoke` in `backend/src/test/java/de/vera/next/maintenance/MaintenanceCommandTest.java` und `MaintenanceIT.java` (gleiche Regeln, Akteur `OPERATOR`)
- [ ] T064 [P] [US6] Frontend-Test `frontend/src/features/admin/AccountsPage.test.tsx` und E2E `frontend/e2e/us13-rollen.spec.ts` (US6-Szenarien 1–5)

### Implementation for User Story 6

- [ ] T065 [US6] `RoleManagementService` und `RoleManagementController` (research R17; Eingabe nach data-model.md: accounts.roles und Validierungsregeln Pfad-IDs, unbekannte Felder) in `backend/src/main/java/de/vera/next/identity/internal/registration/RoleManagementService.java` und `…/registration/RoleManagementController.java`
- [ ] T066 [US6] Befehle `admin grant|revoke --user` in `backend/src/main/java/de/vera/next/maintenance/MaintenanceCommand.java` und `MaintenanceOperations.java`; `docs/operations/maintenance.md` ergänzen
- [ ] T067 [US6] `frontend/src/features/admin/AccountsPage.tsx`, Route `/verwaltung/konten` (contracts/ui.md, Konten)

**Checkpoint**: Alle User Stories umgesetzt.

---

## Phase 9: Polish & Cross-Cutting Concerns

- [ ] T068 [P] Architekturtest in `backend/src/test/java/de/vera/next/architecture/ModuleStructureTest.java`: Controller unter `/api/admin/**` liefern keine Typen aus `mandate` oder `audit.ChangeRecord` (contracts/modules.md, FR-020)
- [ ] T069 [P] Testdaten im Profil `local`: Administrator `admin.a`, feste Codes aus `VERA_SEED_INVITATION_CODES`, Schalter `VERA_SEED=none` in `backend/src/localDev/java/de/vera/next/identity/localdev/LocalAccountSeeder.java`; Prüfung „nicht im Produktivartefakt“ wie 001-FR-059 in bestehendem Build-Test
- [ ] T070 [P] Dokumentation: `backend/src/main/java/de/vera/next/identity/README.md` (Daten, Endpunkte, Regeln, Tests), `specs/001-mandatsverwaltung/contracts/modules.md` (Ergänzungen aus contracts/modules.md), `docs/risk-acceptance.md` (Restrisiken T-A2, T-A9, T-A11), `docs/data-retention.md` (Fristen aus FR-005, FR-017, FR-024), `docs/operations/production-readiness.md` (Datenschutzhinweise, Meldeverfahren ab 10.000)
- [ ] T071 [P] Sicherheitsinventar und ASVS-Nachweis: `docs/operations/security-inventory.md` um neue Sammlungen, Schlüssel und Endpunkte ergänzen; in `specs/002-kontofreigabe/asvs-level2.md` Nummern gegen ASVS 5.0.0 bestätigen und je Zeile den Test nennen; Rechnung zu SC-001 (≤ 100 geprüfte Versuche je Stunde × 8.760 Stunden × 20 / 31¹² ≈ 2 · 10⁻¹¹ < 10⁻⁹) als Nachweis aufnehmen
- [ ] T072 Ausdrückliche Sicherheitsprüfung (Constitution, Änderungen an Authentifizierung und Autorisierung) gegen `specs/002-kontofreigabe/checklists/security.md` und plan.md §Threat Model; Ergebnis in `specs/002-kontofreigabe/security-review.md`
- [ ] T073 `./gradlew -p backend check`, `npm --prefix frontend run check`, `npm --prefix frontend run e2e` und die manuelle Abnahme aus `specs/002-kontofreigabe/quickstart.md` durchlaufen; je Schritt den abdeckenden Test in quickstart.md eintragen; dabei SC-002 (Code erzeugen < 1 min, Kontoanlage < 10 min) und SC-006 (Ersteinrichtung bis zum ersten Einladungscode < 15 min) mit Uhr messen und die Zeiten in quickstart.md festhalten

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sofort; T002 vor T019
- **Foundational (Phase 2)**: nach Phase 1; T005 zuerst (Risikotest); blockiert alle Stories
- **US1 (Phase 3)**: nach Phase 2
- **US2 (Phase 4)**: nach Phase 2; nutzt Codes aus T019/T020 (Tests legen Codes direkt an, unabhängig von US1)
- **US5 (Phase 5)**: nach US2 (nutzt deren Ablauf der Kontoanlage)
- **US3 (Phase 6)**: nach US2 (braucht wartende Konten)
- **US4 (Phase 7)**: nach Phase 2; vollständig prüfbar mit über US2 angelegten Konten, Tests können `PENDING_APPROVAL` direkt anlegen
- **US6 (Phase 8)**: nach Phase 2; unabhängig von US1–US5
- **Polish (Phase 9)**: nach den gewünschten Stories

### Within Each User Story

- Tests zuerst und rot, dann Dienst, dann Controller, dann Oberfläche
- `RegistrationService.java` wird in T037 und T046 nacheinander geändert, nicht parallel
- `MaintenanceCommand.java` in T047 und T066 nacheinander
- `SecurityConfiguration.java` in T015 und T022 nacheinander

### Parallel Opportunities

- Phase 1: T002 bis T004 parallel nach T001
- Phase 2: T006, T007, T018 und T021, T022 parallel; T009 bis T017 überwiegend nacheinander (gleiche Dateien)
- In jeder Story alle Testaufgaben mit [P] parallel
- US4 und US6 können parallel zu US1–US3 laufen
- Phase 9: T068 bis T071 parallel

---

## Parallel Example: User Story 2

```bash
# Tests für US2 gemeinsam starten (alle müssen zunächst fehlschlagen):
Task: "T029 RegistrationIT.java"
Task: "T030 RegistrationConcurrencyIT.java"
Task: "T031 InvitationThrottleIT.java"
Task: "T032 MarkerValueLeakIT.java"
Task: "T033 Frontend-Tests features/registration"
Task: "T034 e2e/us9-konto-anlegen.spec.ts"

# Unabhängige Bausteine danach parallel:
Task: "T035 InvitationThrottle.java"
Task: "T036 InvitationAttemptLimit.java"
Task: "T040 privacyNotice.md und Build-Prüfung"
```

---

## Implementation Strategy

### MVP First

1. Phase 1 und 2; bei Scheitern von T005 zuerst den Ausweichweg festlegen
2. US1 und US2: Codes erzeugen und Konten damit anlegen
3. US5: Ersteinrichtung – ab hier ist eine neue Instanz ohne Testdaten nutzbar
4. US3: Freigabe – erst damit ist der Ablauf für neue Vertrauenspersonen vollständig
5. **Anhalten und prüfen** mit quickstart.md, Schritte 0 bis 12

### Incremental Delivery

1. US4: Wartehinweis und Zugangsverwaltung vor der Freigabe (der Schutz selbst steht schon mit Phase 2)
2. US6: Rollenverwaltung
3. Phase 9 vor jedem Produktivbetrieb

Datenschutzhinweise (freigegeben), Verfahren zur Protokollauswertung (eingerichtet) und
Restrisiken R-13 bis R-15 (akzeptiert) liegen seit 2026-12-01 vor; offen bleiben die
Unterschrift in docs/risk-acceptance.md, die Übernahme des Textes in `privacyNotice.md` (T040)
und die weiterhin fehlenden Features zum Sperren und Zurücksetzen von Konten
(docs/operations/production-readiness.md, P-05, P-16 bis P-18).

---

## Notes

- [P] = andere Dateien, keine Abhängigkeit von offenen Aufgaben
- Jede Aufgabe beginnt mit einem fehlschlagenden Test; Umsetzungsaufgaben ohne eigene
  Testnennung werden durch die vorangehenden Testaufgaben ihrer Phase abgedeckt
- Nach jeder Aufgabe oder logischen Gruppe committen
- Anmeldung, Autorisierung, Kryptografie und Eingabeprüfung brauchen eine ausdrückliche
  Sicherheitsprüfung (Constitution I, T072)

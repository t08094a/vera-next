---

description: "Aufgabenliste für Feature 001 Mandatsverwaltung"
---

# Tasks: Mandatsverwaltung für Vertrauenspersonen

**Input**: Entwurfsdokumente in `specs/001-mandatsverwaltung/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: Pflicht. Constitution VI verlangt für jede Verhaltensänderung zuerst einen
fehlschlagenden Test. Testaufgaben stehen daher vor der zugehörigen Umsetzung und MÜSSEN vor
ihr rot sein. Testschichten nach Constitution VII und research R13.

**Organization**: Aufgaben sind nach User Stories gruppiert, damit jede Story für sich umgesetzt
und geprüft werden kann.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel ausführbar (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: zugehörige User Story (US1 bis US7)
- Feldregeln stehen in [data-model.md](data-model.md); Aufgaben verweisen darauf als
  `data-model.md: Sammlung.feld` und wiederholen die Regeln nicht.

## Path Conventions

- Backend: `backend/src/main/java/de/vera/next/<modul>/` (öffentliche API im Wurzelpaket,
  Rest unter `internal/`), Tests unter `backend/src/test/java/de/vera/next/<modul>/`,
  Testdaten-Code unter `backend/src/localDev/`
- Frontend: `frontend/src/`, Unit-Tests neben dem Code (`*.test.ts(x)`), E2E unter `frontend/e2e/`
- Betrieb: `compose.yaml`, `Dockerfile`, `deploy/mongodb/`, `.github/workflows/`

---

## Phase 1: Setup (gemeinsame Infrastruktur)

**Purpose**: Gerüst, Werkzeuge und lokale Umgebung (plan.md, Umsetzungsreihenfolge Schritt 1)

- [X] T001 `.gitignore` um `node_modules/`, `.gradle/`, `backend/build/`, `frontend/dist/`, `frontend/test-results/` ergänzen; `.env` bleibt ausgeschlossen
- [X] T002 Gradle-Wrapper 9.9.3 und `backend/settings.gradle.kts`, `backend/build.gradle.kts` mit Java-25-Toolchain, Spring Boot 4.2.0, Spring Modulith 2.2.0, spring-security-webauthn 7.2.0, mongodb-spring-session 4.0.0, Tink 1.24.0, BouncyCastle 1.87, Testcontainers 2.0.5 anlegen; feste Versionen mit Prüfsummen in `backend/gradle/verification-metadata.xml` (research R1, R12)
- [X] T003 Qualitätswerkzeuge in `backend/build.gradle.kts` und `backend/config/checkstyle/checkstyle.xml`: Spotless, Error Prone mit NullAway (JSpecify), `-Xlint:all -Werror`, Checkstyle mit Javadoc-Pflicht, JaCoCo; Aufgabe `check` bündelt alles (research R12)
- [X] T004 [P] Quellsatz `localDev` in `backend/build.gradle.kts` (nicht im `bootJar`), Aufgaben `bootRunLocal` und `generateLocalSecrets` (schreibt `.env` mit Datenbankpasswörtern, Schlüsselsatz und Startpasswort) (research R17, FR-059)
- [X] T005 [P] Frontend-Gerüst `frontend/package.json` (feste Versionen: TypeScript 5.9.3, React 19.3, React Router 8.5, Vite 8.4, Vitest 5.1, Testing Library, Playwright 1.65; `engines.node` `>=26 <27`), `.nvmrc` mit `26`, `frontend/tsconfig.json` mit `strict`, `frontend/vite.config.ts` mit Weiterleitung von `/api`, `/webauthn` und `/login` an `:8080` (research R1, R2)
- [X] T006 [P] Frontend-Qualität: `frontend/eslint.config.js` (typescript-eslint, eslint-plugin-jsdoc), `frontend/.prettierrc`, Vitest-Coverage in `frontend/vite.config.ts`, Skripte `check`, `e2e`, `generate:api` in `frontend/package.json` (research R12)
- [X] T007 [P] Typen aus dem Vertrag erzeugen: Skript `generate:api` erzeugt `frontend/src/shared/api/schema.d.ts` aus `specs/001-mandatsverwaltung/contracts/openapi.yaml` mit openapi-typescript; `check` scheitert bei veralteter Datei
- [X] T008 [P] `compose.yaml` mit MongoDB 8.0 als Replica Set mit Authentifizierung, Profil `app` für die Anwendung; `deploy/mongodb/init-replica-set.js` und `deploy/mongodb/app-role.js` mit Anwendungsrolle nach research R9 (kein `remove` auf `mandates` und `accounts`, nur `find` und `insert` auf `change_log` und `security_events`)
- [X] T009 [P] Mehrstufiges `./Dockerfile` (Node 26 baut Frontend, Gradle baut JAR, schlankes Java-25-Laufzeitimage, Nicht-Root) mit Zielen `local` und `production` (research R14)
- [X] T010 [P] CI in `.github/workflows/ci.yml` (Node-Version aus `.nvmrc`, JDK 25): Backend `check`, Frontend `check`, E2E gegen Variante A, Semgrep, OSV-Scanner (Abhängigkeiten und Image), gitleaks, CycloneDX-Stückliste; nächtlicher Lauf mit `performanceTest`, ein Fehlschlag sperrt das Release (SC-004); Aktionen auf Commit-Hashes fixiert (research R12, R17)
- [X] T011 [P] Playwright-Konfiguration `frontend/playwright.config.ts` und Hilfsfunktion für den virtuellen WebAuthn-Authentifikator von Chromium in `frontend/e2e/support/passkey.ts` (research R13)
- [X] T012 [P] Testunterstützung Backend: Testcontainers-MongoDB als Replica Set mit Anwendungsrolle aus `deploy/mongodb/app-role.js` in `backend/src/test/java/de/vera/next/support/MongoTestSupport.java`, verstellbare `Clock` in `backend/src/test/java/de/vera/next/support/TestClock.java`, fester Testschlüsselsatz in `backend/src/test/resources/test-keyset.json`

---

## Phase 2: Foundational (blockierende Voraussetzungen)

**Purpose**: Risikotests und die Module `shared`, `protection`, `audit`, `web` (plan.md, Schritte 2 und 3)

**⚠️ CRITICAL**: Keine User Story beginnt vor Abschluss dieser Phase.

### Risikotests zuerst (plan.md, Schritt 2)

- [X] T013 Integrationstest für Sitzungen in MongoDB mit mongodb-spring-session unter Spring Boot 4.2: Speichern, Laden, JSON-Serialisierung, Ablauf, ID-Wechsel in `backend/src/test/java/de/vera/next/identity/SessionStoreSpikeIT.java`; scheitert er, Ausweichweg nach research R3 (eigenes `SessionRepository`) umsetzen
- [X] T014 Integrationstest für Passkey als zweiten Faktor mit Spring Security 7.2: kein Zugriff mit Passkey allein, kein fremder Passkey nach eigenem Passwort, Registrierung nur in erlaubten Schritten, Benutzerprüfung `required` in `backend/src/test/java/de/vera/next/identity/PasskeySecondFactorSpikeIT.java`; Ausweichweg nach research R5
- [X] T015 Ergebnis beider Risikotests und gewählten Weg festhalten in `docs/adr/0004-session-store-and-passkey-integration.md`

### `shared` und Modulgrenzen

- [X] T016 [P] Architekturtest `ApplicationModules.verify()` mit Abhängigkeitsregeln aus `contracts/modules.md` in `backend/src/test/java/de/vera/next/architecture/ModuleStructureTest.java`; `package-info.java` je Modul unter `backend/src/main/java/de/vera/next/{shared,protection,audit,identity,mandate,web}/`, `VeraApplication.java`
- [X] T017 [P] Tests und Umsetzung der Grundtypen `UserId`, `AuthenticatedUser`, `Authorities` (Rolle `TRUSTED_PERSON`, Faktoren), `ResourceNotAccessibleException`, `StateConflictException`, `ValidationFailedException` sowie Schnittstelle `UsageLimiter` in `backend/src/main/java/de/vera/next/shared/` (Tests in `backend/src/test/java/de/vera/next/shared/`)

### `protection` (research R7, R20)

- [X] T018 Tests zuerst in `backend/src/test/java/de/vera/next/protection/DataProtectorTest.java`: AAD bindet an Datentyp und Dokument-ID (Vertauschen scheitert, T12); `newDataKey` erzeugt je Aufruf einen neuen Schlüssel, verschlüsselt mit dem Organisationsschlüssel; ohne Datenschlüssel nicht lesbar; nach Wechsel des Organisationsschlüssels wird neu geschrieben und Altes gelesen (FR-040); `toString()` ohne Inhalte
- [X] T019 `DataProtector`, `WrappedDataKey`, `ProtectionContext` und Tink-Umsetzung in `backend/src/main/java/de/vera/next/protection/` und `.../protection/internal/`; Laden des Schlüsselsatzes aus Umgebung bzw. Secret-Dienst, Startabbruch ohne Schlüsselsatz (FR-040)
- [X] T020 [P] Modultest `protection` mit `@ApplicationModuleTest`: Verschlüsseln, Entschlüsseln, `newDataKey` und Schlüsselwechsel nur über `DataProtector`, Testschlüsselsatz, in `backend/src/test/java/de/vera/next/protection/ProtectionModuleTest.java` (Constitution VII)

### `audit` (research R8, R9, R15)

- [X] T021 [P] Tests zuerst in `backend/src/test/java/de/vera/next/audit/ChangeLogIT.java`: `record` nur in laufender Transaktion; Rollback verwirft Mandatsänderung und Eintrag gemeinsam (FR-034); `data-model.md: change_log.changes` mit dem übergebenen Datenschlüssel verschlüsselt, `change_log.fields` unverschlüsselt, `change_log.details` nur bei `OBJECTED`, `change_log.actorId` leer bei `ARCHIVED`; `FieldChange.toString()` ohne Werte (SC-006)
- [X] T022 [P] Tests zuerst in `backend/src/test/java/de/vera/next/audit/SecurityEventLogIT.java`: eigener Schreibvorgang übersteht Rollback; Felder nach `data-model.md: security_events` (nie Passwörter, Codes, Feldinhalte, eingegebene Kennungen); zusätzlich strukturierte Logzeile (research R17)
- [X] T023 [P] Rechtetest in `backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java`: Anwendungsrolle kann `change_log` und `security_events` weder ändern noch löschen und `mandates` sowie `accounts` nicht löschen (research R9, T11) (FR-035)
- [X] T024 `ChangeLog`, `ChangeRecord`, `ChangeActor`, `ChangeAction`, `FieldChange` in `backend/src/main/java/de/vera/next/audit/` und Speicherung nach `data-model.md: change_log` (`change_log._id`, `change_log.occurredAt`, `change_log.actorId`, `change_log.subjectType`, `change_log.subjectId`, `change_log.action`, `change_log.fields`, `change_log.changes`, `change_log.details`) in `backend/src/main/java/de/vera/next/audit/internal/ChangeLogRepository.java` mit Index (`subjectId`, `occurredAt`)
- [X] T025 `SecurityEventLog`, `SecurityEvent`, `SecurityEventType` (alle Typen aus `data-model.md: security_events.type`, Faktoren aus `data-model.md: security_events.factor`) in `backend/src/main/java/de/vera/next/audit/` mit Index (`subjectIds`, `occurredAt`)
- [X] T026 [P] Modultest `audit` mit `@ApplicationModuleTest` über `ChangeLog` und `SecurityEventLog`, `DataProtector` ersetzt: Werte nur verschlüsselt an `protection`, `change_log.fields` ohne Werte, in `backend/src/test/java/de/vera/next/audit/AuditModuleTest.java` (Constitution VII)

### `web` (research R10, R11, R17)

- [X] T027 [P] Tests zuerst in `backend/src/test/java/de/vera/next/web/WebHardeningIT.java`: Fehlerantworten als `application/problem+json` mit `correlationId`, Feldname und Code, ohne Eingabewerte und interne Details (FR-031); Jackson weist unbekannte Felder, Typumwandlungen und doppelte Schlüssel ab; Anfragen über 64 KB → 413; Header HSTS, CSP (`object-src 'none'`, `base-uri 'none'`, `frame-ancestors 'none'`), API mit `default-src 'none'; sandbox`, `Cache-Control: no-store` (FR-032, FR-043)
- [X] T028 Umsetzung in `backend/src/main/java/de/vera/next/web/internal/`: `ProblemResponses.java`, `CorrelationIdFilter.java`, `SecurityHeadersConfiguration.java`, `StrictJsonConfiguration.java`, `RequestSizeLimitFilter.java`; Log-Stufen für Web- und MongoDB-Pakete auf `WARN` in `backend/src/main/resources/application.yaml`; im Produktivprofil strukturierte JSON-Logs auf stdout zur Weiterleitung an ein getrenntes System, ohne Mandatsdaten (research R11, FR-061)
- [X] T029 [P] Tests zuerst in `backend/src/test/java/de/vera/next/web/UsageLimiterIT.java` als `@ApplicationModuleTest` mit ersetztem `SecurityEventLog` (Constitution VII): Grenzen und Zeitfenster nach `data-model.md: usage_limits` (Kalendertag Europe/Berlin über `Clock`), Zählung nur bei wirksamer Speicherung derselben Transaktion, Überschreitung → 429, nichts geändert, Ereignis `USAGE_LIMIT_EXCEEDED` (FR-056)
- [X] T030 `UsageLimiter`-Umsetzung mit atomaren Zählern und TTL in `backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java`
- [X] T031 [P] Starttests in `backend/src/test/java/de/vera/next/StartupSafetyTest.java`: ohne Profil `local` scheitert der Start ohne TLS zur Datenbank, mit Passwortanmeldung an der Datenbank, ohne Schlüsselsatz und wenn Klassen aus `localDev` vorhanden sind (research R14, R17, FR-058, FR-059); Umsetzung in `backend/src/main/java/de/vera/next/StartupSafetyChecks.java`

### Frontend-Grundlagen

- [X] T032 [P] Tests zuerst, dann API-Client in `frontend/src/shared/api/client.ts` (`client.test.ts`): gleiche Herkunft, CSRF-Header aus `__Host-XSRF-TOKEN`, Auswertung von Problem-Antworten, `401` führt per vollständigem Seitenwechsel zu `/anmelden`, keine Speicherung in `localStorage`, `sessionStorage` oder IndexedDB (contracts/ui.md)
- [X] T033 [P] Tests zuerst, dann Formatierung in `frontend/src/shared/format/amount.ts` und `iban.ts` (`*.test.ts`): Beträge im deutschen Format ohne Gleitkommarechnung, mehrdeutige Eingaben als Fehler; IBAN ohne Gruppierungsleerzeichen, großgeschrieben (contracts/ui.md, Formulare)
- [X] T034 [P] Tests zuerst, dann Bestätigungsdialog `frontend/src/shared/ui/ConfirmDialog.tsx` (`ConfirmDialog.test.tsx`): „Abbrechen“ voreingestellt und auf der Eingabetaste, Bestätigen nur über die eigens beschriftete Schaltfläche, Anzeige von Mandatsnummer, Versicherungsnehmer und Folgentext (FR-072)
- [X] T035 Tests zuerst, dann App-Gerüst in `frontend/src/app/` (`Router.tsx`, `SessionContext.tsx`, `Layout.tsx`): Routen aus contracts/ui.md, Umleitung je Anmeldeschritt, „Abmelden“ auf jeder Seite nach der Anmeldung, Neuladen bei `pageshow` mit `persisted`, kein Service Worker

**Checkpoint**: Grundlagen fertig; User Stories können beginnen.

---

## Phase 3: User Story 1 – Sicher anmelden (Priority: P1) 🎯 MVP

**Goal**: Anmeldung mit Passwort und Passkey, Erstanmeldung mit Passwortwechsel, Passkey und Ersatzcodes, Abmelden und Sitzungsgrenzen.

**Independent Test**: Mit dem lokalen Konto `vertrauensperson.a` die Erstanmeldung durchlaufen; Anmeldung gelingt nur mit beiden Faktoren, Fehlversuche werden gebremst, nach Abmeldung oder Inaktivität ist nichts Geschütztes erreichbar (spec.md, US1; quickstart.md, Schritte 1 bis 4, 14, 16).

### Tests for User Story 1 ⚠️

- [X] T036 [P] [US1] Unit-Tests Passwortregeln in `backend/src/test/java/de/vera/next/identity/PasswordPolicyTest.java`: 15 bis 128 Codepoints unverändert geprüft, Leerzeichen und Umlaute erlaubt, keine Zusammensetzungsregeln, Abweisung bei Benutzerkennung, Kontextwort oder Startpasswort (FR-006, FR-008, FR-054)
- [X] T037 [P] [US1] Unit-Tests Prüfdienst in `backend/src/test/java/de/vera/next/identity/PwnedPasswordCheckerTest.java` gegen lokalen Stub: nur 5 Hash-Zeichen gesendet, keine Weiterleitung, Netzfehler oder Zeitüberschreitung → Vergabe abgewiesen (research R4, FR-006)
- [X] T038 [P] [US1] Unit-Tests Wartezeiten in `backend/src/test/java/de/vera/next/identity/LoginThrottleTest.java`: 30 s ab dem 3. Fehlversuch, Verdopplung bis 15 min, eigener Zählweg je bekanntem Gerät, gemeinsamer für unbekannte, keine Verlängerung während der Wartezeit, Rücksetzen nur nach Regeln aus FR-003, Ablauf nach `data-model.md: login_throttles.nextAllowedAt` und TTL (research R6)
- [X] T039 [P] [US1] Integrationstest Erstanmeldung in `backend/src/test/java/de/vera/next/identity/InitialSetupIT.java`: Reihenfolge Passwort → Passkey → Ersatzcodes quittieren nach `data-model.md: accounts.status`; Frist `accounts.setupDeadline` (7 Tage über `Clock`); Startpasswort danach ungültig; 10 Ersatzcodes einmal angezeigt, gespeichert nach `accounts.recoveryCodes`; ohne Abschluss kein Mandatszugriff (FR-005, FR-007)
- [X] T040 [P] [US1] Integrationstest Anmeldung in `backend/src/test/java/de/vera/next/identity/LoginIT.java`: Passwort allein und Passkey allein ohne Zugriff (FR-001); neutrale Antworten, unbekannte Kennungen gleiches Verhalten (FR-002); Ersatzcode und Passkey-Antwort nur einmal (FR-003); neue Sitzungs-ID je Schritt; Hinweis auf letzte Anmeldung und Fehlversuche nach `accounts.lastLoginAt`, `accounts.failedSinceLastLogin` (FR-053); bekanntes Gerät nach FR-062 und `data-model.md: known_devices`; Sicherheitsereignisse nach FR-037; scheitert die Protokollierung einer erfolgreichen Anmeldung, wird sie verweigert
- [X] T041 [P] [US1] Integrationstest Sitzungen in `backend/src/test/java/de/vera/next/identity/SessionLifetimeIT.java`: 15 min Inaktivität, 8 h Höchstdauer, Abmelden löscht Sitzungs-Cookie, nicht das Geräte-Cookie; gesperrtes Konto beendet alle Sitzungen mit der nächsten Anfrage (FR-004, FR-038); Sitzungs-ID 256 Bit, CSRF-Token 128 Bit (FR-057); Sitzungs-Cookie und Passkey-Antwort einer anderen Instanz (anderer Ursprung, andere `rpId`) abgewiesen (FR-009, SC-011)
- [X] T042 [P] [US1] Frontend-Tests in `frontend/src/features/auth/LoginPage.test.tsx`, `SecondFactorPage.test.tsx`, `InitialPasswordPage.test.tsx`, `PasskeyEnrollmentPage.test.tsx`: `autocomplete`-Werte und Feldgrenzen aus contracts/ui.md, Einfügen erlaubt, Hinweis bei fehlender Passkey-Unterstützung, „Weiter“ erst nach Bestätigung der Ersatzcodes, Abmelden nach 15 min ohne Eingabe
- [X] T043 [P] [US1] E2E je Akzeptanzszenario 1 bis 13 der US1 in `frontend/e2e/us1-anmelden.spec.ts` mit virtuellem Authentifikator
- [X] T044 [P] [US1] Modultest `identity` mit `@ApplicationModuleTest`: Anmeldeschritte, Erstanmeldung und Wartezeiten über die veröffentlichte Schnittstelle, `SecurityEventLog` und `UsageLimiter` ersetzt; jedes Ereignis nach FR-037 gemeldet, Anmeldung verweigert, wenn das Protokoll scheitert, in `backend/src/test/java/de/vera/next/identity/IdentityModuleTest.java` (Constitution VII)

### Implementation for User Story 1

- [X] T045 [US1] Konto und Speicherung nach `data-model.md: accounts` (`accounts._id` = `mandates.ownerId`, `accounts.username`, `accounts.role`, `accounts.status`, `accounts.passwordHash`, `accounts.setupDeadline`, `accounts.webAuthnUserHandle`, `accounts.recoveryCodes`, `accounts.lastLoginAt`, `accounts.failedSinceLastLogin`) in `backend/src/main/java/de/vera/next/identity/internal/Account.java` und `AccountRepository.java`
- [X] T046 [P] [US1] Argon2id-Hashing (19 MiB, 2 Durchläufe, Parallelität 1) mit begrenzter Parallelität in `backend/src/main/java/de/vera/next/identity/internal/PasswordHashing.java` (research R4, FR-044)
- [X] T047 [P] [US1] `PasswordPolicy` mit Kontextwortliste in `backend/src/main/java/de/vera/next/identity/internal/PasswordPolicy.java` und `backend/src/main/resources/identity/context-words.txt` (FR-054)
- [X] T048 [P] [US1] Prüfdienst: Schnittstelle `CompromisedPasswordCheck`, Produktivadapter `PwnedPasswordRangeCheck.java` in `backend/src/main/java/de/vera/next/identity/internal/`, lokale Sperrliste in `backend/src/localDev/java/de/vera/next/identity/LocalPasswordBlocklist.java` (research R4)
- [X] T049 [US1] Wartezeiten und bekannte Geräte nach `data-model.md: login_throttles` (`login_throttles.nextAllowedAt`, TTL) und `data-model.md: known_devices` (`known_devices.deviceRef`, `known_devices.tokenHash` eindeutig je `known_devices.userId`, `known_devices.lastSuccessAt` mit TTL, höchstens 10 je Konto) in `backend/src/main/java/de/vera/next/identity/internal/LoginThrottleService.java` und `KnownDeviceService.java`, Cookie `__Host-VERA_DEVICE` (research R6)
- [X] T050 [US1] Sitzungskonfiguration in `backend/src/main/java/de/vera/next/identity/internal/SessionConfiguration.java` und `SessionPolicyFilter.java`: Speicherung nach Ergebnis von T015, `SessionIdGenerator` mit 256 Bit, `sessionRef`, 15 min / 8 h, Statusprüfung je Anfrage nach `data-model.md: sessions` (research R3, FR-038)
- [X] T051 [US1] Sicherheitskonfiguration in `backend/src/main/java/de/vera/next/identity/internal/SecurityConfiguration.java`: Verweigern als Standard, Anmeldeschritte als Berechtigungen, Zugriffsregeln aus contracts/modules.md, `csrf.spa()` mit eigenem `CsrfTokenRepository` (128 Bit, `__Host-XSRF-TOKEN`), Cookies `HttpOnly`, `Secure`, `SameSite=Strict` (research R2, R17) (FR-042)
- [X] T052 [US1] WebAuthn: Speicher für `data-model.md: passkeys` (`passkeys.credentialId`, `passkeys.label`) als `MongoUserCredentialRepository.java` und `MongoUserEntityRepository.java` in `backend/src/main/java/de/vera/next/identity/internal/webauthn/`; Benutzerprüfung `required`, keine Attestierung; Endpunkte `passkeyAssertionOptions`, `passkeyLogin`, `passkeyCreationOptions`, `registerPasskey` aus contracts/openapi.yaml (research R5)
- [X] T053 [US1] Ersatzcodes (10 × 128 Bit, Base32, SHA-256 mit Salz) in `backend/src/main/java/de/vera/next/identity/internal/RecoveryCodes.java`
- [X] T054 [US1] Endpunkte `getSession`, `login`, `setInitialPassword`, `createInitialRecoveryCodes`, `acknowledgeRecoveryCodes`, `useRecoveryCode`, `logout` aus contracts/openapi.yaml in `backend/src/main/java/de/vera/next/identity/internal/web/AuthController.java`, mit Sicherheitsereignissen nach FR-037
- [X] T055 [US1] `AccountProvisioning` und `LocalAccountSeeder` im Quellsatz `localDev` (`backend/src/localDev/java/de/vera/next/identity/`): Konten `vertrauensperson.a` und `vertrauensperson.b` mit Startpasswort aus `.env` (contracts/modules.md, quickstart.md)
- [X] T056 [US1] Frontend-Seiten `/anmelden`, `/anmelden/zweiter-faktor`, `/erstanmeldung/passwort`, `/erstanmeldung/passkey` in `frontend/src/features/auth/` mit WebAuthn-Hilfen in `frontend/src/features/auth/webauthn.ts`; Hinweis zur letzten Anmeldung und leere Mandatsseite als Ziel nach der Anmeldung in `frontend/src/features/mandates/MandateListPage.tsx` (Gerüst)
- [X] T057 [US1] Inaktivitätsüberwachung (Abfrage von `getSession` höchstens einmal je Minute bei Eingaben, Ende nach 15 min) in `frontend/src/app/SessionContext.tsx` (contracts/ui.md, FR-004)

**Checkpoint**: Anmeldung vollständig und für sich prüfbar.

---

## Phase 4: User Story 2 – Neues Mandat anlegen (Priority: P2)

**Goal**: Eine Vertrauensperson legt ein Mandat an; Zuständigkeit, Nummer und Summen setzt das System.

**Independent Test**: Mandat anlegen; es ist der anlegenden Vertrauensperson zugeordnet, ungültige Angaben werden abgewiesen, die Anlage ist protokolliert (spec.md, US2; quickstart.md, Schritte 5, 6, 15).

### Tests for User Story 2 ⚠️

- [X] T058 [P] [US2] Unit-Tests Eingabeprüfung in `backend/src/test/java/de/vera/next/mandate/MandateInputValidationTest.java` für jede Regel aus `data-model.md: MandateContent` (`MandateContent.policyholder.name`, `MandateContent.policyholder.contact.phone`, `MandateContent.policyholder.contact.mobile`, `MandateContent.policyholder.contact.email`, `MandateContent.address.street`, `MandateContent.address.houseNumber`, `MandateContent.address.postalCode`, `MandateContent.address.city`, `MandateContent.directDebit`, `MandateContent.bankAccount.accountHolder`, `MandateContent.bankAccount.iban`, `MandateContent.validFrom`, `MandateContent.memberSince`, `MandateContent.publicNote`, `MandateContent.internalNote`, `MandateContent.vatDeductible`, `MandateContent.insuredSums.*`) und `data-model.md: mandates.documentsHandedOverOn`; Leerzeichen am Rand entfernt, Steuerzeichen abgewiesen, Bankverbindung genau bei Einzugsermächtigung (FR-070) (FR-016, FR-017, FR-022, SC-018)
- [X] T059 [P] [US2] Unit-Tests Gesamtsummen nach `data-model.md: MandateContent.totalSumNew` und `MandateContent.totalSumPrevious` (Regel Gesamtsummen) in `backend/src/test/java/de/vera/next/mandate/TotalSumsTest.java` (FR-018, FR-019, SC-010)
- [X] T060 [P] [US2] Integrationstest Anlage in `backend/src/test/java/de/vera/next/mandate/CreateMandateIT.java`: `data-model.md: mandates.ownerId` = angemeldete Vertrauensperson; `mandates.mandateNumber` eindeutig auch bei gleichzeitigen Anlagen, Erschöpfung nach `data-model.md: sequences` → `MANDATE_NUMBERS_EXHAUSTED`; `mandates.creationRequestId` liefert bei gleichem Inhalt dasselbe Mandat, sonst `ALREADY_CREATED`; vorgegebene Zuständigkeit, Nummer oder Summen → 400 und Sicherheitsereignis; Eintrag `CREATED` mit allen Werten; `mandates.dataKey` gesetzt; Lesezugriff `MANDATE_READ` vor der Antwort; 11. Anlage am Tag → 429 (FR-011, FR-012, FR-020, FR-021, FR-056) (SC-007)
- [X] T061 [P] [US2] Frontend-Tests in `frontend/src/features/mandates/MandateForm.test.tsx`: Pflichtfelder gekennzeichnet, Einzugsermächtigung voreingestellt „Ja“ mit Bankfeldern, bei „Nein“ ohne; Feldfehler am Feld, Eingaben bleiben; `autocomplete="off"`; Schaltfläche während des Sendens gesperrt; `creationRequestId` je geöffnetem Formular
- [X] T062 [P] [US2] E2E für Akzeptanzszenarien 1 bis 5 der US2 in `frontend/e2e/us2-anlegen.spec.ts`
- [X] T063 [P] [US2] Modultest `mandate` mit `@ApplicationModuleTest`: Anlegen und Lesen über die veröffentlichte Schnittstelle, `ChangeLog`, `SecurityEventLog`, `DataProtector` und `UsageLimiter` ersetzt; Lesezugriff vor der Ausgabe, ohne Protokolleintrag keine Ausgabe, je Mandat ein eigener Datenschlüssel; in US3 bis US7 je Vorgang erweitert, in `backend/src/test/java/de/vera/next/mandate/MandateModuleTest.java` (Constitution VII)

### Implementation for User Story 2

- [X] T064 [US2] Mandatsdokument nach `data-model.md: mandates` (`mandates._id` 128 Bit Base64url, `mandates.mandateNumber`, `mandates.ownerId`, `mandates.status`, `mandates.deletedAt`, `mandates.termination`, `mandates.documentsHandedOverOn`, `mandates.dataKey`, `mandates.version`, `mandates.creationRequestId`, `mandates.createdAt`, `mandates.updatedAt`, `mandates.content`) mit allen dort genannten Indizes in `backend/src/main/java/de/vera/next/mandate/internal/MandateDocument.java` und `MandateRepository.java` (FR-014)
- [X] T065 [P] [US2] Nummernvergabe über `data-model.md: sequences.next` mit `findOneAndUpdate` außerhalb der Transaktion in `backend/src/main/java/de/vera/next/mandate/internal/MandateNumberAllocator.java` (research R8)
- [X] T066 [P] [US2] Eingabetypen und Prüfer (`MandateInput`, `IbanValidator` mit Prüfziffer mod 97, `DirectDebitConsistency`) in `backend/src/main/java/de/vera/next/mandate/internal/web/` und `.../mandate/internal/validation/`; sensible Typen ohne Werte in `toString()` (research R10, R11)
- [X] T067 [US2] `MandateService.create` in `backend/src/main/java/de/vera/next/mandate/internal/MandateService.java`: Transaktion mit Mengenbegrenzung, Datenschlüssel, verschlüsseltem Inhalt und Eintrag `CREATED` (FR-033, FR-034, research R20)
- [X] T068 [US2] Endpunkt `createMandate` in `backend/src/main/java/de/vera/next/mandate/internal/web/MandateController.java` mit Antworten nach contracts/openapi.yaml
- [X] T069 [US2] Anlageformular `/mandate/neu` in `frontend/src/features/mandates/MandateForm.tsx` und `MandateCreatePage.tsx` nach contracts/ui.md (Beträge, IBAN, „Optierend“ mit drei Möglichkeiten, „Unterlagen ausgehändigt am“ mit Hinweis auf Unveränderlichkeit)

**Checkpoint**: US1 und US2 arbeiten zusammen; angelegte Mandate sind gespeichert und protokolliert.

---

## Phase 5: User Story 3 – Eigene Mandate auflisten und öffnen (Priority: P3)

**Goal**: Liste nur der eigenen Mandate und vollständige Ansicht eines Mandats; fremde Mandate wirken wie nicht vorhanden.

**Independent Test**: Mit zwei Konten sieht jedes nur eigene Mandate, auch bei direktem Link (spec.md, US3; quickstart.md, Schritte 9, 11).

### Tests for User Story 3 ⚠️

- [X] T070 [P] [US3] Integrationstest in `backend/src/test/java/de/vera/next/mandate/ReadMandatesIT.java`: Liste nur eigener Mandate, sortiert nach Nummer, standardmäßig aktive, archivierte wählbar, Seitengröße höchstens 100, ohne Bankverbindung (FR-023); Ansicht mit allen Feldern (FR-024); wirksamer Status nach `data-model.md: mandates.status` (Zustände); `DELETED` nie ausgegeben; Lesezugriffe `MANDATE_LIST_READ` und `MANDATE_READ` vor der Antwort, ohne Eintrag 503 ohne Daten (FR-045, SC-013); 301. Abruf in 10 min → 429
- [X] T071 [P] [US3] Integrationstest fremde und erfundene IDs in `backend/src/test/java/de/vera/next/mandate/ForeignMandateReadIT.java`: gleicher Status, gleicher Inhalt außer `correlationId`, Ereignis `MANDATE_NOT_ACCESSIBLE` (FR-013, T4); Benutzer ohne Rolle `TRUSTED_PERSON` → verweigert und protokolliert
- [X] T072 [P] [US3] Frontend-Tests in `frontend/src/features/mandates/MandateListPage.test.tsx` und `MandateDetailPage.test.tsx`: leere Liste mit Hinweis und „Neues Mandat“, Umschalter aktiv/archiviert, „gekündigt zum …“, „ausgeschlossen zum …“, archiviert deutlich gekennzeichnet ohne Bearbeiten
- [X] T073 [P] [US3] E2E für Akzeptanzszenarien 1 bis 5 der US3 in `frontend/e2e/us3-auflisten.spec.ts`

### Implementation for User Story 3

- [X] T074 [US3] Lesen in `backend/src/main/java/de/vera/next/mandate/internal/MandateService.java`: Filter nach `data-model.md: mandates.ownerId` in jeder Abfrage, wirksamer Status, Protokoll des Lesezugriffs vor der Ausgabe, Mengenbegrenzung `MANDATE_READ`
- [X] T075 [US3] Endpunkte `listMandates` und `getMandate` mit `MandateSummary` und `Mandate` (inkl. `deletableUntil`, `objectionPossibleUntil`, `documentsHandoverEditable`) aus contracts/openapi.yaml in `backend/src/main/java/de/vera/next/mandate/internal/web/MandateController.java`
- [X] T076 [US3] Frontend `/mandate` und `/mandate/:id` in `frontend/src/features/mandates/MandateListPage.tsx` und `MandateDetailPage.tsx`

**Checkpoint**: US1 bis US3 laufen; die Trennung zwischen Vertrauenspersonen ist beim Lesen nachgewiesen.

---

## Phase 6: User Story 4 – Mandat bearbeiten (Priority: P4)

**Goal**: Eigene aktive Mandate ändern, nachvollziehbar protokolliert.

**Independent Test**: Eigenes Mandat ändern; neue Werte erscheinen, das Protokoll enthält alt und neu, ungültige oder fremde Änderungen werden abgewiesen (spec.md, US4; quickstart.md, Schritte 7, 8).

### Tests for User Story 4 ⚠️

- [X] T077 [P] [US4] Integrationstest in `backend/src/test/java/de/vera/next/mandate/UpdateMandateIT.java`: veraltete `data-model.md: mandates.version` → `STALE_VERSION` (FR-026); Gesamtsummen nach Regel (US4, Szenarien 5 und 6); ohne inhaltliche Änderung keine neue Version und kein Eintrag; Eintrag `UPDATED` nur mit geänderten Feldern; Wechsel der Einzugsermächtigung auf „Nein“ entfernt `MandateContent.bankAccount` (FR-070); `mandates.documentsHandedOverOn` nach dem Setzen oder nach 480 Stunden nicht änderbar (FR-071); archiviert → `ARCHIVED` und `ARCHIVED_CHANGE_REJECTED`; fremd → wie nicht vorhanden; 21. Änderung am Tag → 429 (FR-025, SC-009)
- [X] T078 [P] [US4] Frontend-Tests in `frontend/src/features/mandates/MandateEditPage.test.tsx`: Hinweis bei `STALE_VERSION` mit Angebot zum Neuladen, eigene Eingaben werden nicht automatisch gespeichert; Hinweis beim Wechsel auf „Nein“, dass die Bankverbindung entfernt wird
- [X] T079 [P] [US4] E2E für Akzeptanzszenarien 1 bis 6 der US4 in `frontend/e2e/us4-bearbeiten.spec.ts`

### Implementation for User Story 4

- [X] T080 [US4] `MandateService.update` mit Filter auf ID, Zuständige, `ACTIVE` und Version, Summenregel, Feldvergleich für das Protokoll in `backend/src/main/java/de/vera/next/mandate/internal/MandateService.java` (research R8)
- [X] T081 [US4] Endpunkt `updateMandate` in `backend/src/main/java/de/vera/next/mandate/internal/web/MandateController.java`
- [X] T082 [US4] Bearbeitungsseite `/mandate/:id/bearbeiten` in `frontend/src/features/mandates/MandateEditPage.tsx` auf Basis von `MandateForm.tsx`

**Checkpoint**: Pflege des Bestands möglich.

---

## Phase 7: User Story 5 – Mandat kündigen und archivieren (Priority: P5)

**Goal**: Kündigung mit berechnetem Vertragsende und Archivierung zum Jahreswechsel; Ausschluss wegen Nichtzahlung mit sofortiger Archivierung.

**Independent Test**: Kündigung erfassen, Vertragsende prüfen, Jahreswechsel über die Uhr simulieren; Ausschluss erfassen und sofortige Archivierung prüfen (spec.md, US5; quickstart.md, Schritte 10, 19).

### Tests for User Story 5 ⚠️

- [X] T083 [P] [US5] Unit-Tests Fristen in `backend/src/test/java/de/vera/next/mandate/TerminationRulesTest.java` zu `data-model.md: mandates.termination`: Eingang 30.09. → 31.12. desselben Jahres, 01.10. → 31.12. des Folgejahres, Todesfall nur ab 1.10. → 31.12. desselben Jahres, Eingang nicht in der Zukunft und nicht vor 1.1. des Vorjahres (FR-027, FR-063); Ausschluss: Wirksamkeitstag nicht in der Zukunft und nicht vor 1.1. des Vorjahres (FR-069); Europe/Berlin, Jahreswechsel über `Clock` (SC-016)
- [X] T084 [P] [US5] Integrationstest in `backend/src/test/java/de/vera/next/mandate/TerminationIT.java`: Vorschau ändert nichts; Kündigung und Rücknahme mit Einträgen `TERMINATED` und `TERMINATION_REVOKED`; gekündigt bleibt änderbar (FR-064); Vertragsende in früherem Jahr → sofort archiviert; Ausschluss archiviert sofort, ersetzt eine Kündigung, ist nicht rücknehmbar; ohne `confirmed: true` → 400 und keine Änderung (FR-072, SC-020); archiviert → Änderung, Kündigung und Rücknahme abgewiesen; Mengenbegrenzung (FR-028, SC-009)
- [X] T085 [P] [US5] Integrationstest Archivierungslauf in `backend/src/test/java/de/vera/next/mandate/ArchivingJobIT.java`: beim Start und stündlich, idempotent, parallel auf zwei Instanzen ohne Doppeleintrag, Eintrag `ARCHIVED` mit Auslöser „System“ (`data-model.md: change_log.actorId` leer); ab 1.1. nach dem Vertragsende wirksam archiviert, auch wenn der Lauf ausfiel (FR-065, research R18)
- [X] T086 [P] [US5] Frontend-Tests in `frontend/src/features/mandates/TerminationDialog.test.tsx` und `ExclusionDialog.test.tsx`: Auswahl „außerordentlich wegen Todesfalls“ nur bei Eingang ab 1.10., Vertragsende vom Server, Hinweis bei sofortiger Archivierung; Nachfrage beim Ausschluss mit Folgentext nach FR-072, Abbruch ändert nichts
- [X] T087 [P] [US5] E2E für Akzeptanzszenarien 1 bis 11 der US5 in `frontend/e2e/us5-kuendigen.spec.ts`

### Implementation for User Story 5

- [X] T088 [US5] `TerminationRules` in `backend/src/main/java/de/vera/next/mandate/internal/TerminationRules.java` und wirksamer Status nach `data-model.md: mandates.status` (Jahr des Vertragsendes vor dem heutigen Jahr) in `.../mandate/internal/EffectiveStatus.java`
- [X] T089 [US5] `MandateService.previewTermination`, `terminate`, `revokeTermination` mit Ausschluss (`NON_PAYMENT`, sofort `ARCHIVED`) in `backend/src/main/java/de/vera/next/mandate/internal/MandateService.java`
- [X] T090 [US5] Zeitgesteuerter Lauf in `backend/src/main/java/de/vera/next/mandate/internal/ArchivingJob.java` mit Index (`status`, `termination.endsOn`) aus `data-model.md: mandates`
- [X] T091 [US5] Endpunkte `previewTermination`, `terminateMandate`, `revokeTermination` mit Konfliktcodes aus contracts/openapi.yaml in `backend/src/main/java/de/vera/next/mandate/internal/web/MandateController.java`
- [X] T092 [US5] `TerminationDialog.tsx`, `ExclusionDialog.tsx` und Rücknahme in `frontend/src/features/mandates/` mit `ConfirmDialog.tsx` (contracts/ui.md)

**Checkpoint**: Beendigung und Archivierung vollständig.

---

## Phase 8: User Story 6 – Eigenen Zugang verwalten (Priority: P6)

**Goal**: Passwort, Passkeys, Ersatzcodes und Sitzungen selbst verwalten.

**Independent Test**: Passwort und Passkeys ändern, zweite Sitzung eröffnen und beenden; ohne erneute Anmeldung ist nichts änderbar (spec.md, US6; quickstart.md, Schritte 12, 13).

### Tests for User Story 6 ⚠️

- [X] T093 [P] [US6] Integrationstest in `backend/src/test/java/de/vera/next/identity/AccountManagementIT.java`: Änderungen nur nach erneuter Anmeldung mit beiden Faktoren innerhalb von 5 min (FR-051); Passwortwechsel nach FR-049 und FR-006, danach bekannte Geräte außer dem eigenen ungültig (FR-062); Passkey hinzufügen, benennen (`data-model.md: passkeys.label`), entfernen, letzter nicht entfernbar (FR-050); neue Ersatzcodes machen alte ungültig; Sitzungsübersicht, Beenden einzelner oder aller anderen nach Bestätigung mit einem Faktor (FR-052); Ereignisse nach FR-037; Wartezeiten auch bei erneuter Anmeldung (FR-003) (FR-039); scheitert das Speichern des Ereignisses, unterbleiben Änderungen an Passwort, Passkeys und Ersatzcodes, Abmelden und Beenden von Sitzungen gelingen (FR-037)
- [X] T094 [P] [US6] Frontend-Tests in `frontend/src/features/auth/AccountPage.test.tsx`: Aufforderung zur erneuten Anmeldung, kein Entfernen des letzten Passkeys, Angebot „Andere Sitzungen beenden“
- [X] T095 [P] [US6] E2E für Akzeptanzszenarien 1 bis 5 der US6 in `frontend/e2e/us6-zugang.spec.ts`

### Implementation for User Story 6

- [X] T096 [US6] Endpunkte `reauthenticate`, `changePassword`, `listPasskeys`, `regenerateRecoveryCodes`, `listSessions`, `terminateSession`, `terminateOtherSessions` in `backend/src/main/java/de/vera/next/identity/internal/web/AccountController.java` und `removePasskey` in `.../identity/internal/webauthn/`
- [X] T097 [US6] Seite `/konto` in `frontend/src/features/auth/AccountPage.tsx` nach contracts/ui.md (Zugang verwalten)

**Checkpoint**: Vertrauenspersonen können bei Verdacht selbst reagieren.

---

## Phase 9: User Story 7 – Mandat löschen: Fehlanlage oder Widerspruch (Priority: P7)

**Goal**: Fehlanlagen binnen 20 Tagen löschen; Widerspruch anhand der Aushändigung erfassen; Werte auch im Protokoll unlesbar.

**Independent Test**: Je ein Mandat als Fehlanlage und durch Widerspruch löschen; es ist nirgends mehr sichtbar, die Nummer wird nicht neu vergeben, das Protokoll enthält den Vorgang ohne lesbare Werte (spec.md, US7; quickstart.md, Schritte 17, 18).

### Tests for User Story 7 ⚠️

- [X] T098 [P] [US7] Integrationstest in `backend/src/test/java/de/vera/next/mandate/ErroneousDeletionIT.java`: nur die anlegende Vertrauensperson, nur aktiv und nicht gekündigt, bis 480 Stunden nach `data-model.md: mandates.createdAt`, sonst `DELETION_PERIOD_EXPIRED` und `DELETION_REJECTED`; ohne `confirmed: true` keine Änderung (FR-072); `mandates.status` = `DELETED`, `mandates.deletedAt` gesetzt, `mandates.content` und `mandates.dataKey` entfernt; alle Protokollwerte des Mandats danach nicht entschlüsselbar, `change_log.fields` erhalten (FR-067, SC-019); Antwort wie bei nicht vorhandenem Mandat; Nummer nicht neu vergeben; erneutes Absenden der ursprünglichen Anlage erzeugt nichts (FR-021) (FR-066, FR-029)
- [X] T099 [P] [US7] Integrationstest in `backend/src/test/java/de/vera/next/mandate/ObjectionIT.java`: nur mit `data-model.md: mandates.documentsHandedOverOn`; Eingang zwischen Aushändigung und 14 Tagen danach, nicht in der Zukunft; Erfassung bis zum Ablauf des 20. Tages nach der Aushändigung, sonst `OBJECTION_NOT_POSSIBLE`; Eintrag `OBJECTED` mit `change_log.details` (Aushändigung und Eingang); Löschung wie in T098 (FR-068, SC-017)
- [X] T100 [P] [US7] Frontend-Tests in `frontend/src/features/mandates/DeletionDialog.test.tsx` und `ObjectionDialog.test.tsx`: Schaltflächen nur bei `deletableUntil` bzw. `objectionPossibleUntil`; Nachfrage mit Mandatsnummer, Versicherungsnehmer, Frist und Folgen nach FR-072; Abbruch ändert nichts
- [X] T101 [P] [US7] E2E für Akzeptanzszenarien 1 bis 8 der US7 in `frontend/e2e/us7-loeschen.spec.ts`

### Implementation for User Story 7

- [X] T102 [US7] `MandateService.deleteErroneous` und `recordObjection` in `backend/src/main/java/de/vera/next/mandate/internal/MandateService.java`: Inhalt und Datenschlüssel in derselben Transaktion wie der Protokolleintrag entfernen (research R19, R20)
- [X] T103 [US7] Endpunkte `deleteErroneousMandate` und `recordObjection` in `backend/src/main/java/de/vera/next/mandate/internal/web/MandateController.java`
- [X] T104 [US7] `DeletionDialog.tsx` und `ObjectionDialog.tsx` in `frontend/src/features/mandates/` mit `ConfirmDialog.tsx`; Einbindung in `MandateDetailPage.tsx`

**Checkpoint**: Alle User Stories sind für sich funktionsfähig.

---

## Phase 10: Polish & Cross-Cutting Concerns

**Purpose**: Querschnittsnachweise, Betrieb und Dokumentation (plan.md, Schritt 5)

- [X] T105 [P] Test fremder Zugriffe über alle Mandatsendpunkte (Liste, Öffnen, Bearbeiten, Vorschau, Kündigen, Rücknahme, Löschen, Widerspruch, erfundene ID, manipulierte Eingabe) in `backend/src/test/java/de/vera/next/security/ForeignMandateAccessIT.java` (SC-005) (FR-010, FR-015)
- [X] T106 [P] Matrixtest Anmeldeschritt × Endpunkt für alle 28 Operationen aus contracts/openapi.yaml, auch ohne Rolle `TRUSTED_PERSON` (T5, T14); zusätzlich je zustandsändernder Operation ohne CSRF-Token und mit falschem Token → 403 ohne Änderung (FR-042, T8); je Operation mit Eingaben überlange Werte, falsche Typen, unbekannte Felder und Operatorobjekte wie `{"$ne": …}` → 400 ohne Änderung, Ereignis `INPUT_REJECTED` (FR-022, Constitution VII) in `backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java`
- [X] T107 [P] Markerwert-Test: eindeutige Werte in allen Mandatsfeldern, Suche in technischen Logs, Sicherheitsereignissen, Fehlerantworten und Links (SC-008, research R11) in `backend/src/test/java/de/vera/next/security/MarkerValueLeakIT.java`
- [X] T108 [P] Test der gespeicherten Daten: `data-model.md: mandates.content` und `change_log.changes` ohne Schlüssel und mit dem Schlüsselsatz einer anderen Instanz unlesbar (SC-012, FR-009, SC-011, FR-030, FR-036, T10) in `backend/src/test/java/de/vera/next/security/StoredDataEncryptionIT.java`
- [X] T109 [P] Leistungstest mit 1.000 Mandaten je Vertrauensperson einschließlich Lesezugriffsprotokoll (SC-004) als Gradle-Aufgabe `performanceTest` in `backend/src/performanceTest/java/de/vera/next/MandatePerformanceTest.java`
- [X] T110 Tests zuerst, dann Wartungsprogramm ohne Web-Server in `backend/src/main/java/de/vera/next/maintenance/MaintenanceApplication.java`: Sitzungen eines oder aller Konten beenden (FR-055) und Neuverschlüsselung nach kompromittiertem Schlüssel mit Gleichheitsprüfung und Ereignis `KEY_MAINTENANCE_PERFORMED` (FR-046); Tests in `backend/src/test/java/de/vera/next/maintenance/MaintenanceIT.java`
- [X] T111 [P] E2E für Datenschutz im Browser: keine Mandatsdaten nach Abmelden und „Zurück“, kein Browser-Speicher, Formulare mit `autocomplete="off"` (FR-032, T9) in `frontend/e2e/privacy.spec.ts`
- [X] T112 [P] ADRs `docs/adr/0005-encryption-and-key-maintenance.md` (R7, R20), `docs/adr/0006-consistency-and-database-roles.md` (R8, R9), `docs/adr/0007-read-access-log.md` (R15)
- [X] T113 [P] Dokumente nach FR-060 in `docs/operations/security-inventory.md`: Datenklassen mit Schutz- und Aufbewahrungsregeln, Kryptoinventar, Protokollinventar, Berechtigungsregeln, Kommunikationsbeziehungen, ressourcenintensive Funktionen, Fristen für Schwachstellen, Verweis auf die Stückliste
- [X] T114 [P] Betriebsanleitungen `deploy/mongodb/README.md` (Rolle für Atlas, X.509) und `docs/operations/backup-restore.md` (Sicherung, Wiederherstellung einschließlich Schlüssel, halbjährliche Probe; FR-041) sowie Freigabeliste vor dem Produktivstart `docs/operations/production-readiness.md`: Ratenbegrenzung der Plattform (FR-047), Speicherverschlüsselung (FR-030), Weiterleitung der Logs (FR-061), erprobte Probe-Wiederherstellung mit Protokoll und höchstens 24 h Datenverlust als manuelle Abnahme (SC-014), unterschriebene Risikoakzeptanzen, Export-Feature
- [X] T115 [P] README je Modul in `backend/src/main/java/de/vera/next/{shared,protection,audit,identity,mandate,web}/README.md` und `frontend/README.md` (Constitution V)
- [X] T116 Nachweise je zutreffender ASVS-Anforderung in `specs/001-mandatsverwaltung/asvs-level2.md` ergänzen (SC-015) (FR-048)
- [X] T117 Quickstart vollständig durchlaufen (automatische Prüfungen und Schritte 1 bis 19) und Abweichungen in `specs/001-mandatsverwaltung/quickstart.md` korrigieren

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: keine Abhängigkeiten
- **Foundational (Phase 2)**: nach Setup; T013 bis T015 zuerst, weil sie Sitzungen und Passkeys festlegen; blockiert alle Stories
- **User Stories (Phase 3 bis 9)**: nach Phase 2, in Prioritätsreihenfolge
- **Polish (Phase 10)**: nach allen gewünschten Stories

### User Story Dependencies

- **US1 (P1)**: nur Phase 2
- **US2 (P2)**: braucht eine angemeldete Sitzung aus US1
- **US3 (P3)**: braucht Mandate aus US2
- **US4 (P4)**: braucht US3 (Öffnen) und `MandateForm.tsx` aus US2
- **US5 (P5)**: braucht US3; im Backend unabhängig von US4
- **US6 (P6)**: braucht nur US1 (Bausteine der Anmeldung)
- **US7 (P7)**: braucht US3; nutzt `ConfirmDialog.tsx` aus Phase 2

### Within Each User Story

- Tests zuerst und rot, dann Umsetzung (Constitution VI)
- Dokument und Speicherung vor Service, Service vor Endpunkt, Endpunkt vor Oberfläche
- Änderungen an `MandateService.java` und `MandateController.java` nacheinander, nicht parallel

### Parallel Opportunities

- Phase 1: T004 bis T012 parallel nach T002 und T003
- Phase 2: T016/T017, T020, T021 bis T023, T026, T027, T029, T031 und T032 bis T034 parallel
- In jeder Story alle Testaufgaben mit [P] parallel
- US6 kann parallel zu US2 bis US5 laufen, da sie nur `identity` und `AccountPage.tsx` betrifft
- Phase 10: alle [P]-Aufgaben parallel

---

## Parallel Example: User Story 1

```bash
# Tests für US1 gemeinsam starten (alle müssen zunächst fehlschlagen):
Task: "T036 PasswordPolicyTest.java"
Task: "T037 PwnedPasswordCheckerTest.java"
Task: "T038 LoginThrottleTest.java"
Task: "T039 InitialSetupIT.java"
Task: "T040 LoginIT.java"
Task: "T041 SessionLifetimeIT.java"
Task: "T042 Frontend-Tests features/auth"
Task: "T043 e2e/us1-anmelden.spec.ts"

# Unabhängige Bausteine danach parallel:
Task: "T046 PasswordHashing.java"
Task: "T047 PasswordPolicy.java"
Task: "T048 PwnedPasswordRangeCheck.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1 und 2 abschließen; bei Scheitern von T013 oder T014 zuerst den Ausweichweg umsetzen
2. Phase 3 (US1) umsetzen und mit quickstart.md, Schritte 1 bis 4, 14 und 16, prüfen
3. **Anhalten und prüfen**: Anmeldung ist die Grundlage aller weiteren Stories

### Incremental Delivery

1. US2 + US3: erster fachlicher Nutzen (anlegen, finden, öffnen)
2. US4: Pflege
3. US5: Beendigung und Archivierung
4. US6: Selbstverwaltung des Zugangs
5. US7: Löschen von Fehlanlagen und bei Widerspruch
6. Phase 10 vor jedem Produktivbetrieb

Produktivbetrieb setzt zusätzlich die Features Kontoverwaltung, Organisation, Export sowie
Aufbewahrung und Löschung voraus (spec.md, Assumptions; plan.md, Risiken).

---

## Notes

- [P] = andere Dateien, keine Abhängigkeit von offenen Aufgaben
- Jede Aufgabe beginnt mit einem fehlschlagenden Test; Umsetzungsaufgaben ohne eigene
  Testnennung werden durch die vorangehenden Testaufgaben ihrer Phase abgedeckt
- Nach jeder Aufgabe oder logischen Gruppe committen
- Anmeldung, Autorisierung, Kryptografie und Eingabeprüfung brauchen eine ausdrückliche
  Sicherheitsprüfung (Constitution I)

## Phase 11: Convergence

- [X] T118 CRITICAL: Abgewiesene eigene Passwörter (422 von `setInitialPassword`: `TOO_SHORT`, `TOO_LONG`, `CONTAINS_USERNAME`, `CONTAINS_CONTEXT_WORD`, `SAME_AS_START_PASSWORD`, `COMPROMISED`) als Sicherheitsereignis `INPUT_REJECTED` ohne Feldinhalt protokollieren, Test zuerst in `backend/src/test/java/de/vera/next/identity/InitialSetupIT.java`, Umsetzung in `backend/src/main/java/de/vera/next/identity/internal/AuthFlow.java` per Constitution I, FR-037 (contradicts)
- [X] T119 Inaktivitätsgrenze im Browser an die Serversitzung binden: `watchInactivity` in `frontend/src/app/SessionContext.tsx` beendet spätestens 15 Minuten nach der letzten an den Server gesendeten Anfrage (nicht nach der letzten Eingabe), damit nach Ablauf der Serversitzung keine Inhalte mehr sichtbar sind; Test zuerst in `frontend/src/app/SessionContext.test.tsx` per FR-004, US1/AC5 (partial)
- [X] T120 Fehlerfälle der Erstanmeldung im Frontend abfangen: scheitert in `frontend/src/features/auth/PasskeyEnrollmentPage.tsx` das Abrufen der Ersatzcodes nach erfolgreicher Registrierung, erneut nur die Codes abrufen statt einen weiteren Passkey zu registrieren; scheitert die Bestätigung, verständlichen Hinweis zeigen; Tests in `PasskeyEnrollmentPage.test.tsx` per contracts/ui.md (Passwortmanager und Passkeys), FR-007 (partial)

## Phase 12: Convergence

- [X] T121 Nachweis je zutreffender ASVS-Anforderung der Stufen 1 und 2 in `specs/001-mandatsverwaltung/asvs-level2.md` ergänzen: aus der offiziellen Liste ASVS 5.0.0 (CSV) eine Zeile je Anforderung mit Test, Dokument oder Freigabepunkt (docs/operations/production-readiness.md), „n. z.“ mit Begründung oder akzeptierter Abweichung (docs/risk-acceptance.md); Abschnitt E bleibt als Übersicht per SC-015, FR-048, T116 (partial)
- [X] T122 Manuelle Abnahme in `specs/001-mandatsverwaltung/quickstart.md` belegen: je Schritt 1 bis 19 den abdeckenden Test (E2E in `frontend/e2e/`, Integrationstest in `backend/src/test/`) nennen und die nur manuell prüfbaren Schritte (echter Passkey, Passwortmanager, Ersatzcode-Anmeldung, zweites Browserprofil) als offen für die Abnahme auf der Zielumgebung kennzeichnen per T117 (partial)

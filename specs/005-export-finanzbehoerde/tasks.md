---

description: "Aufgabenliste für Feature 005 Export an die Finanzbehörde"
---

# Tasks: Export an die Finanzbehörde

**Input**: Entwurfsdokumente in `specs/005-export-finanzbehoerde/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md),
[asvs-level2.md](asvs-level2.md), [checklists/security.md](checklists/security.md)

**Tests**: Pflicht. Constitution VI verlangt für jede Verhaltensänderung zuerst einen
fehlschlagenden Test. Testaufgaben stehen vor der zugehörigen Umsetzung und MÜSSEN vor ihr rot
sein. Testschichten nach Constitution VII. Integrationstests laufen mit fester Uhr
(`TestClock`, Europe/Berlin) und mit den echten Rollen aus `deploy/mongodb/`.

**Organization**: Aufgaben sind nach User Stories gruppiert. Reihenfolge nach plan.md
(Umsetzungsreihenfolge): US5 → US1 und US3 → US2 → US4 → US6. US1 und US3 gehören zusammen: Ein
Export DARF nicht ohne Verschlüsselung, Ablauf und Protokollierung in Betrieb gehen (spec.md US3).

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel ausführbar (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: zugehörige User Story (US1 bis US6 aus spec.md)
- Feldregeln stehen in [data-model.md](data-model.md); Aufgaben verweisen darauf als
  `data-model.md: Sammlung.feld` bzw. `data-model.md: Validierungsregeln` und wiederholen die
  Regeln nicht. Das Dateiformat steht in [contracts/export-format.md](contracts/export-format.md).

## Path Conventions

- Backend: `backend/src/main/java/de/vera/next/<modul>/` (öffentliche API im Wurzelpaket, Rest
  unter `internal/`); Tests unter `backend/src/test/java/de/vera/next/<modul>/`, Testdaten-Code
  unter `backend/src/localDev/`, Leistungstests unter `backend/src/performanceTest/`
- Abkürzungen: `…/export/` = `backend/src/main/java/de/vera/next/export/`,
  `…/mandate/`, `…/audit/`, `…/identity/`, `…/retention/` entsprechend;
  `…/test/export/` = `backend/src/test/java/de/vera/next/export/` (entsprechend für andere Module)
- Frontend: `frontend/src/`, Unit-Tests neben dem Code, E2E unter `frontend/e2e/`
- Vertrag: Die Ergänzung `contracts/openapi.yaml` wird in
  `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammengeführt (Quelle für
  `npm run generate:api`)

---

## Phase 1: Setup (gemeinsame Infrastruktur)

**Purpose**: Vertrag, Abhängigkeiten, Entscheidungsdokument, Restrisiko und Betriebspunkte

- [X] T001 [P] Vertrag zusammenführen: Pfade `/api/exports`, `/api/exports/{exportId}`, `/api/exports/{exportId}/file`, `/api/exports/options`, `/api/exports/trusted-persons`, Schemas (`ExportRequest`, `ExportScope`, `ExportAccepted`, `Export`), Problemcodes und die Erweiterung von `changeRoles` (Rolle `EXPORT`, bis zu drei Rollen) aus `specs/005-export-finanzbehoerde/contracts/openapi.yaml` in `specs/001-mandatsverwaltung/contracts/openapi.yaml` übernehmen (Version 1.5.0); Typen mit `npm --prefix frontend run generate:api` nach `frontend/src/shared/api/schema.d.ts` erzeugen; `check:api` muss grün sein
- [X] T002 [P] Abhängigkeiten in `backend/gradle/libs.versions.toml` und `backend/build.gradle.kts`: `net.lingala.zip4j:zip4j` (Implementierung) und ein JSON-Schema-Validator (nur `testImplementation`); vorher aktuelle Version, Lizenz, Pflege und bekannte Schwachstellen prüfen und das Ergebnis in ADR 0011 festhalten (plan.md, Neue Abhängigkeiten; research R4)
- [X] T003 [P] ADR `docs/adr/0011-export-an-die-finanzbehoerde.md` anlegen (Entscheidungen research R1 bis R14; Status „angenommen“; Begründung zip4j; Ablage außerhalb der Datenbank; Neustart beendet alle Exporte)
- [X] T004 [P] Restrisiko R-18 (plan.md, Restrisiken: Übernahme eines Kontos mit Rolle „Export“, Selbstvergabe durch Administratoren, kein Vier-Augen-Prinzip) als Entwurf in `docs/risk-acceptance.md` eintragen; in `docs/operations/production-readiness.md` P-05 auf R-01 bis R-18 erweitern, P-21 (gemeinsames, nicht gesichertes Exportverzeichnis oder eine Instanz, research R2) anlegen, P-12 um die Annahme „Behörde nimmt JSON an“ und die Rechtsgrundlage des Vollexports (Spec, Annahmen) ergänzen, P-17 um die Ereignisse zu Exporten und zur Rolle „Export“ (Spec FR-011) ergänzen

---

## Phase 2: Foundational (blockierende Voraussetzungen)

**Purpose**: Durchstich zur Verschlüsselung, Modul, Rolle, Ereignistypen, Schnittstellen, Rechte,
Indizes, Route. Keine Story beginnt vor Abschluss dieser Phase.

### Risikotest zuerst (plan.md, Umsetzungsreihenfolge Schritt 1)

- [X] T005 Test `…/test/export/EncryptedArchiveTest.java`: ein Archiv aus drei Einträgen wird als Datenstrom mit AES-256 (WinZip-AES) und Passwort geschrieben; Rücklesen mit zip4j liefert jeden Eintrag unverändert, jeder Eintrag meldet AES mit Schlüssellänge 256, ohne bzw. mit falschem Passwort ist kein Eintrag lesbar, ZipCrypto kommt nicht vor (Spec FR-012, research R4). Zusätzlich einmal von Hand mit 7-Zip öffnen und das Ergebnis in research R4 vermerken
  - **Umsetzung:** Test liegt in `…/test/export/internal/EncryptedArchiveTest.java` (Paketzugriff). 7-Zip 26.00 öffnet das Archiv mit Passwort (`AES-256 Deflate`) und lehnt ein falsches ab (research R4).
- [X] T006 `…/export/internal/EncryptedArchive.java` nach T005: schreibt Einträge als Datenstrom in eine Datei; einzige Klasse mit Bezug auf zip4j (contracts/modules.md, Architekturregeln)

### Modul und Architektur

- [X] T007 [P] Architekturtests zuerst: `…/test/export/ExportModuleTest.java` (Modul nutzt nur `shared`, `audit`, `identity`, `mandate`; niemand nutzt `export`) und in `backend/src/test/java/de/vera/next/architecture/ModuleStructureTest.java` die Regeln aus contracts/modules.md (nur `export` nutzt `MandateExport` und `AccountDirectory`, nur `mandate` nutzt `ChangeLogExport`, `export` hängt nicht von `protection` ab, zip4j nur in `export`)
- [X] T008 Modulgerüst nach T007: `…/export/package-info.java` (erlaubte Abhängigkeiten), `…/export/README.md` (Zweck, Sammlung, Endpunkte, Regeln)

### Rolle, Ereignisse, Mengen

- [X] T009 [P] `AccountRole.EXPORT` mit Authority `ROLE_EXPORT` in `…/identity/AccountRole.java` und `backend/src/main/java/de/vera/next/shared/Authorities.java` (data-model.md: accounts.roles)
- [X] T010 [P] Neue Werte in `…/audit/SecurityEventType.java` nach data-model.md: security_events (Tabelle neue Typen: `EXPORT_CREATED`, `EXPORT_DOWNLOADED`, `EXPORT_FAILED`, `EXPORT_REJECTED`) und Detailschlüssel in `…/audit/SecurityEvent.java`; `UsageKind.EXPORT` mit Grenze nach data-model.md: usage_limits in `backend/src/main/java/de/vera/next/shared/UsageKind.java` und der Konfiguration des `UsageLimiter`
  - **Umsetzung:** Export-ID und ggf. Konto der Vertrauensperson stehen in `subjectIds`; neue Detailschlüssel `historyCount`, `from`, `to` (Ziffern `JJJJMMTT`) und `sha256` (nur 64 Hex-Zeichen); keine Benutzerkennung im Ereignis (data-model.md angepasst).

### Schnittstellen zwischen Modulen

- [X] T011 [P] `…/mandate/MandateExport.java`, `ExportScope.java`, `ExportKind.java`, `ExportedMandate.java`, `ExportedChange.java` mit den Signaturen aus contracts/modules.md (`mandate`); Umsetzung als Gerüst in `…/mandate/internal/MandateExportService.java`
  - **Umsetzung:** Nur die veröffentlichten Typen; die Umsetzung folgt mit Tests in T039, T052, T062.
- [X] T012 [P] `…/audit/ChangeLogExport.java`, `ChangeLogEntryValues.java` nach contracts/modules.md (`audit`); Gerüst in `…/audit/internal/MongoChangeLog.java`
  - **Umsetzung:** Nur die Schnittstelle; Umsetzung mit Test in T051.
- [X] T013 [P] `…/identity/AccountDirectory.java`, `DirectoryAccount.java` nach contracts/modules.md (`identity`); Gerüst in `…/identity/internal/MongoAccountDirectory.java`
  - **Umsetzung:** Nur die Schnittstelle; Umsetzung mit Test in T040.

### Datenbank und Zugriff

- [X] T014 Rollentest zuerst: `backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java` um `exports` erweitern: `vera_app` darf `find`, `insert`, `update`, aber nicht `remove` (research R13)
- [X] T015 `deploy/mongodb/app-role.js` nach T014 um `exports` (`find`, `insert`, `update`); `deploy/mongodb/README.md` ergänzen
- [X] T016 [P] `…/export/internal/ExportIndexes.java`: eindeutiger Teilindex auf data-model.md: exports.status (`RUNNING`) und TTL-Index auf data-model.md: exports.removeAt; Test `…/test/export/ExportIndexesIT.java` zuerst (zweiter `RUNNING`-Auftrag scheitert am Index)
  - **Umsetzung:** Alle Bausteine des Moduls `export` sind `@ConditionalOnWebApplication`: Löschprozess und Wartungswerkzeug starten sie nicht (ihr Start würde sonst bereitliegende Exporte beenden).
- [X] T017 Zugriffsregel zuerst im Test: `backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java` um die fünf Export-Operationen (nur `EXPORT` mit beiden Faktoren; `ADMINISTRATOR` und `TRUSTED_PERSON` allein 403 mit `ACCESS_DENIED`); dann `…/identity/internal/SecurityConfiguration.java`: `/api/exports/**` mit `ROLE_EXPORT` vor der allgemeinen Regel für `/api/**` (research R5; Spec FR-001, FR-002)
  - **Umsetzung:** sechs Operationen (zusätzlich `getExportOptions`), Kontext „nur Rolle Export“ (`EXPORTER`).

### Oberfläche

- [X] T018 [P] Route `/export` nur für `EXPORT`, Navigation „Export“ und Startseite für Konten nur mit `EXPORT` (contracts/ui.md, Routen) in `frontend/src/app/Router.tsx` und `frontend/src/app/Layout.tsx`; Tests in `frontend/src/app/Router.test.tsx` und `frontend/src/app/Layout.test.tsx`; Seite zunächst leer

**Checkpoint**: Verschlüsselung trägt, Modul, Rolle, Ereignisse, Schnittstellen, Rechte und Zugriffsregel stehen.

---

## Phase 3: User Story 5 – Rolle „Export“ vergeben und kontrollieren (Priority: P1)

**Goal**: Administratoren vergeben und entziehen die Rolle, auch am eigenen Konto; die
Kontenübersicht zeigt sie.

**Independent Test**: Rolle vergeben, in der Übersicht sehen, Export möglich; Rolle entziehen,
Export abgewiesen (spec.md US5).

### Tests for User Story 5

- [X] T019 [P] [US5] Integrationstest `…/test/identity/RoleManagementIT.java` erweitern: `EXPORT` vergeben und entziehen mit erneuter Anmeldung und `ROLE_GRANTED`/`ROLE_REVOKED` (`role = EXPORT`); bis zu drei Rollen; Konto nur mit `EXPORT` zulässig; am eigenen Konto nur `EXPORT` änderbar, jede andere Änderung `403 OWN_ACCOUNT`; abgewiesene Versuche (fehlende erneute Anmeldung, `OWN_ACCOUNT`) als Sicherheitsereignis; Kontenübersicht zeigt `EXPORT` (Spec FR-018, FR-019; data-model.md: accounts.roles)
  - **Umsetzung:** neuer Ereignistyp `ROLE_CHANGE_REJECTED` mit Grund (`REAUTHENTICATION_REQUIRED`, `OWN_ACCOUNT`); data-model.md ergänzt.
- [X] T020 [P] [US5] Integrationstest `…/test/export/ExportRoleRevocationIT.java`: nach Entzug der Rolle bzw. Sperre des Kontos antwortet die nächste Anfrage an `/api/exports` mit 403 (Spec FR-020)
- [X] T021 [P] [US5] Frontend-Tests in `frontend/src/features/admin/AccountsPage.test.tsx`: dritte Rolle „Export“ in Anzeige und Auswahl, Rückfrage beim Vergeben, am eigenen Konto nur „Export“ änderbar mit Hinweis (contracts/ui.md, Seite „Konten und Rollen“)
- [X] T022 [P] [US5] E2E `frontend/e2e/us22-rolle-export.spec.ts`: Administrator gibt einer Vertrauensperson und sich selbst die Rolle „Export“, sieht sie in der Übersicht; die Person erreicht `/export`; nach Entzug nicht mehr (quickstart.md, Schritt 1 und 2)
  - **Umsetzung:** Testkonten `e2eadmin.15` und `e2e.81`; CI legt sie an (`ci.yml`). Ausgeführt mit T070.

### Implementation for User Story 5

- [X] T023 [US5] `…/identity/internal/registration/RoleManagementService.java` und `RoleManagementController.java`: bis zu drei Rollen, Ausnahme von `OWN_ACCOUNT` nur für das Hinzufügen oder Entfernen von `EXPORT` (data-model.md: accounts.roles), Ereignisse für abgewiesene Versuche
- [X] T024 [US5] `frontend/src/features/admin/AccountsPage.tsx`: Rolle „Export“, Rückfrage, Regel am eigenen Konto (contracts/ui.md)
  - **Umsetzung:** Am eigenen Konto ist nur „Export“ schaltbar, mit Hinweis und Schaltfläche „Rollen ändern“; bestehende Tests an das neue Verhalten angepasst.

**Checkpoint**: Die Rolle lässt sich vergeben und entziehen; ohne Rolle kein Zugriff auf `/api/exports/**`.

---

## Phase 4: User Story 1 und 3 – Export für die Finanzbehörde, Schutz und Nachvollziehbarkeit (Priority: P1) 🎯 MVP

**Goal**: Eine Person mit der Rolle „Export“ erzeugt einen verschlüsselten Export der
aufbewahrungspflichtigen Angaben im gewählten Umfang, lädt ihn innerhalb von 24 Stunden herunter;
jeder Schritt ist protokolliert.

**Independent Test**: Export erzeugen, mit dem Passwort öffnen, gegen `schema.json` prüfen,
Kontrollsummen und Felder prüfen, Ereignisse prüfen, nach 24 Stunden nicht mehr abrufbar
(spec.md US1, US3).

### Tests for User Story 1 und 3

- [X] T025 [P] [US1] Integrationstest `…/test/mandate/MandateExportIT.java`: `forEach` mit `TAX_AUDIT` liefert je Mandat genau die Felder aus contracts/export-format.md „Mandat (beide Arten)“, ohne nicht pflichtige Angaben und ohne `owner`; schließt Grabsteine, Fehlanlagen und widersprochene Mandate aus, schließt archivierte, reduzierte, eingeschränkte und gesperrte ein; Umfang `ALL`, `TRUSTED_PERSON` (nur aktuelle Zuständigkeit) und `PERIOD` nach research R7 mit Grenztagen; leerer Umfang und Vertrauensperson ohne Mandate liefern null Mandate (Spec FR-003 bis FR-005, FR-007; Randfälle „Leerer Umfang“, „Vertrauensperson ohne Mandate“)
  - **Umsetzung:** Steuerzeichen in Namen weist schon die Mandatsprüfung ab (001); getestet werden Umlaute, ß und Anführungszeichen (auch T029).
- [X] T026 [P] [US1] Integrationstest `…/test/identity/AccountDirectoryIT.java`: `trustedPersons()` liefert alle Konten mit der Rolle Vertrauensperson, auch gesperrte, nur ID und Benutzerkennung; `usernames()` zu IDs (contracts/modules.md, `identity`)
- [X] T027 [P] [US1] Unit-Tests `…/test/export/ExportPasswordsTest.java` (24 Zeichen aus dem Alphabet von research R4, `SecureRandom`, keine Wiederholung in 10.000 Ziehungen) und `…/test/export/ExportFormatContractTest.java` (erzeugtes `schema.json` deckt jedes Feld aus contracts/export-format.md ab; Beispielexport validiert; Beträge, Daten, Zeitpunkte nach Spec FR-010; die Liste `mandate` lässt sich ohne Nacharbeit in Zeilen und Spalten umsetzen, je Mandat eine Zeile mit festen Spalten nach `schema.json`, Spec SC-004)
  - **Umsetzung:** `ExportFormatContractTest` schreibt Beispielexporte beider Arten mit `ExportWriter` und validiert sie; die Zeilen-/Spaltenprüfung (SC-004) steht in `ExportContentIT.tabular`.
- [X] T028 [P] [US1] Integrationstest `…/test/export/ExportRequestIT.java`: ohne erneute Anmeldung 403 und `EXPORT_REJECTED`; Eingaben nach data-model.md: Validierungsregeln (`kind`, `scope.type`, `scope.accountId`, `scope.from`, `scope.to`, `purposeConfirmed` bei `TAX_AUDIT` verboten) mit 400/422; 202 mit Passwort und `Cache-Control: no-store`; das Passwort erscheint in keiner weiteren Antwort; zweiter Auftrag während `RUNNING` 409 `EXPORT_RUNNING` in der ganzen Instanz; elfter Export am Tag 429 (Spec FR-001, FR-007, FR-015; data-model.md: exports.status)
- [X] T029 [P] [US1] Integrationstest `…/test/export/ExportContentIT.java`: Export erzeugen, Status bis `READY` abfragen, herunterladen, mit dem Passwort öffnen; `export.json` validiert gegen `schema.json`; Kontrollsummen nach Spec FR-008 stimmen; Felder und Ausschlüsse wie T025; `LIESMICH.txt` vorhanden; Dateiname nach contracts/export-format.md ohne Inhalte; Namen und Anschriften mit Umlauten, ß, Anführungs- und Steuerzeichen kommen unverändert an; Mandate, Änderungsprotokoll, Löschsperren und Löschnachweise sind vor und nach dem Export gleich (Spec FR-003 bis FR-010, FR-012, FR-017; Randfall „Sonderzeichen“)
  - **Umsetzung:** Vergleich vor/nach dem Export über den Administratorzugang der Tests, da `veraApp` `deletion_records` nicht lesen darf.
- [X] T030 [P] [US3] Integrationstest `…/test/export/ExportAccessIT.java`: fremde, unbekannte, abgelaufene und formal ungültige Export-IDs antworten gleich mit 404; eine andere Person mit der Rolle „Export“ kann einen fremden Export weder sehen noch laden; der Pfad entsteht nur aus der UUID (Spec FR-013; data-model.md: Validierungsregeln, `exportId`)
- [X] T031 [P] [US3] Integrationstest `…/test/export/ExportCleanupIT.java`: Download bis data-model.md: exports.expiresAt beliebig oft, jeder mit `EXPORT_DOWNLOADED`; danach 404, Datei gelöscht, Status `EXPIRED`; Dokument nach data-model.md: exports.removeAt entfernt; Neustart: `RUNNING` → `FAILED`, `READY` → `EXPIRED`, alle Dateien gelöscht (Spec FR-013, FR-015; research R2, R9)
- [X] T032 [P] [US3] Integrationstest `…/test/export/ExportFailureIT.java`: Fehler während der Erzeugung (z. B. Entschlüsselung scheitert) führt zu `FAILED`, `EXPORT_FAILED` ohne Inhalt, keine abrufbare Teildatei (`.part`) (Spec Randfall „Abbruch“; plan T-E13)
- [X] T033 [P] [US3] Integrationstest `…/test/export/ExportEventsIT.java`: `EXPORT_CREATED` mit den Details aus data-model.md: security_events, Prüfwert gleich SHA-256 der Datei; `EXPORT_REJECTED` für jeden abgewiesenen Versuch (Spec FR-011, SC-005)
- [X] T034 [P] [US3] Sicherheitstests `…/test/export/ExportMarkerLeakIT.java` (Markerwerte aus Mandaten und das Passwort erscheinen in keinem Log, Ereignis, Fehler, Header, Dateinamen und in `exports`; Spec FR-014, SC-003) und `…/test/export/ExportCsrfIT.java` (ohne bzw. mit falschem CSRF-Token 403, nichts erzeugt; plan T-E11)
- [X] T035 [P] [US3] `backend/src/test/java/de/vera/next/retention/RestoreIT.java` erweitern: während einer Wiederherstellung antworten Erzeugen und Download unter `/api/exports/**` mit 503 `RESTORE_IN_PROGRESS` (Spec FR-015)
- [X] T036 [P] [US1] Frontend-Tests `frontend/src/features/export/ExportPage.test.tsx`: Auswahl von Art und Umfang, Liste der Vertrauenspersonen, Zeitraum mit Hinweis, erneute Anmeldung, Passwort einmal in Vierergruppen mit „Kopieren“ ohne Leerzeichen, nach „Passwort notiert“ und beim Verlassen weg, nie in `localStorage`/`sessionStorage`/URL, Liste der eigenen Exporte mit Status und Abfrage alle 5 Sekunden, Meldungen aus contracts/ui.md
- [X] T037 [P] [US1] E2E `frontend/e2e/us21-export.spec.ts`: Person mit der Rolle „Export“ (Testkonto aus T038) erzeugt einen Export für alle Mandate, sieht das Passwort einmal, lädt die Datei herunter (Größe > 0, Name nach contracts/export-format.md) (quickstart.md, Schritt 3)
  - **Umsetzung:** Testkonto `e2eexport.01` aus T038. Ausgeführt mit T070.

### Implementation for User Story 1 und 3

- [X] T038 [US1] Testdaten: `backend/src/localDev/java/de/vera/next/identity/localdev/LocalAccountSeeder.java` legt Konten aus `VERA_SEED_EXTRA_EXPORTERS` mit den Rollen Vertrauensperson und Export an; `backend/src/main/resources/application-local.yaml`, `compose.yaml` und `.github/workflows/ci.yml` ergänzen; `compose.yaml` bekommt ein `tmpfs` für `VERA_EXPORT_DIRECTORY`
  - **Umsetzung:** `VERA_SEED_EXTRA_EXPORTERS`, in der CI `e2eexport.01`–`05`; `VERA_EXPORT_DIRECTORY=/run/vera-exports` als `tmpfs`; Einstellungen `vera.export.*` in `application.yaml`.
- [X] T039 [US1] `…/mandate/internal/MandateExportService.java`: Cursor in Gruppen zu 100, Entschlüsselung, Feldwahl nach `RetentionFields`, Ausschlüsse und Umfang nach research R7 (ohne Verlauf; dieser folgt in US2)
- [X] T040 [US1] `…/identity/internal/MongoAccountDirectory.java` nach T026
- [X] T041 [P] [US1] `…/export/internal/ExportPasswords.java` nach T027
- [X] T042 [US1] `…/export/internal/ExportWriter.java`: `export.json` als Datenstrom (Kopf, `mandate`, Kontrollsummen), `schema.json` aus den Feldern von contracts/export-format.md, `LIESMICH.txt`; Formate nach Spec FR-010
  - **Umsetzung:** `ExportFormat` ist die einzige Feldtabelle für Datei und Schema. Der Verlauf wird bis zum Ende der Mandate in einer temporären, mit einem Schlüssel nur im Speicher (AES-CTR) verschlüsselten Datei gepuffert; `kontrollsummen` steht am Ende von `export.json`, weil die Summen erst dann feststehen.
- [X] T043 [US3] `…/export/internal/ExportStore.java`: Verzeichnis aus `vera.export.directory`, Schreiben in `.part` und Umbenennen, Löschen; Pfade nur aus UUID; `…/export/internal/ExportCleanup.java`: alle 15 Minuten Ablauf nach data-model.md: exports.expiresAt, beim Start alles beenden (research R2, R9)
- [X] T044 [US1] `…/export/internal/ExportService.java`: Prüfungen nach data-model.md: Validierungsregeln, erneute Anmeldung über `RecentReauthentication`, `UsageLimiter` (`UsageKind.EXPORT`), Auftrag in `exports` nach data-model.md: exports.kind, exports.scope, exports.requestedBy, exports.requestedAt, exports.status, exports.finishedAt, exports.expiresAt, exports.removeAt, exports.counts (Summe als Text mit zwei Nachkommastellen), exports.sha256 und exports.failure (nur Ausnahmeklasse), Hintergrundthread mit Pausen (`vera.export.pause`, research R10), Ereignisse nach data-model.md: security_events
  - **Umsetzung:** Hintergrundauftrag in `ExportJob` (ein Thread), Ereignisse in `ExportEvents`; abgewiesene Aufträge als `ExportService.Refused` mit eigenem Code.
- [X] T045 [US1] `…/export/internal/web/ExportController.java`: `GET /api/exports`, `POST /api/exports`, `GET /api/exports/{exportId}`, `GET /api/exports/{exportId}/file`, `GET /api/exports/trusted-persons` nach contracts/openapi.yaml; Header `no-store` und `Content-Disposition`
  - **Umsetzung:** `…/export/internal/ExportController.java` im selben Paket wie der Service (alles paketprivat) statt eines Unterpakets `web`.
- [X] T046 [US3] `…/retention/internal/web/RestoreFilter.java`: zusätzlich `/api/exports/**` (research R9)
  - **Umsetzung:** Gesperrt sind alle Pfade unter `/api/exports` (research R9).
- [X] T047 [US1] `frontend/src/features/export/exportApi.ts`, `ExportPage.tsx`, `PasswordNotice.tsx` nach contracts/ui.md
  - **Umsetzung:** Download über `apiDownload` (`shared/api/client.ts`) mit derselben Fehlerbehandlung wie `apiRequest`.

**Checkpoint**: MVP – Export für die Finanzbehörde mit Verschlüsselung, Ablauf und Ereignissen; quickstart.md Schritte 1 bis 4 und 7.

---

## Phase 5: User Story 2 – Verlauf der steuerrelevanten Angaben (Priority: P2)

**Goal**: Der Export enthält die Änderungen der pflichtigen Angaben mit Zeitpunkt.

**Independent Test**: Summen zweimal ändern, exportieren, Verlauf prüfen (spec.md US2).

### Tests for User Story 2

- [X] T048 [P] [US2] Integrationstest `…/test/audit/ChangeLogExportIT.java`: `entries` entschlüsselt die Werte mit dem übergebenen Datenschlüssel, nur Einträge bis `until`, sortiert nach Zeitpunkt; Einträge ohne Werte (nach 004 entfernt) werden als solche gekennzeichnet (contracts/modules.md, `audit`)
  - **Umsetzung:** Auch Einträge, die nie Werte hatten (Löschung, Widerspruch), gelten als „ohne Werte“.
- [X] T049 [P] [US2] `…/test/mandate/MandateExportIT.java` erweitern: Verlauf bei `TAX_AUDIT` nur zu pflichtigen Feldern, mit Vorgang, Feld, altem und neuem Wert; bei `PERIOD` bis Ende von `to`; Änderungen von Kontaktdaten fehlen (Spec FR-006, FR-007)
- [X] T050 [P] [US2] `…/test/export/ExportContentIT.java` erweitern: `verlauf` validiert gegen `schema.json`, Kontrollsumme der Verlaufseinträge stimmt (Spec FR-006, FR-008)

### Implementation for User Story 2

- [X] T051 [US2] `…/audit/internal/MongoChangeLog.java`: `ChangeLogExport.entries` nach T048
- [X] T052 [US2] `…/mandate/internal/MandateExportService.java`: Verlauf je Mandat über `ChangeLogExport`, Filter nach Feldklasse
- [X] T053 [US2] `…/export/internal/ExportWriter.java`: Liste `verlauf` und Kontrollsumme
  - **Umsetzung:** Vorgänge und Feldnamen werden in `ExportFormat` ins Deutsche umgesetzt (`ANGELEGT`, `GEAENDERT`, …; Feldpfade wie in `mandate`); Felder ohne Spalte im Mandat (`totalSumNew`, `totalSumPrevious`, `status`, `termination`, `receivedOn`, `mandateNumber`) haben eigene Namen; unbekannte Felder fehlen.

**Checkpoint**: Verlauf im Export; quickstart.md Schritt 5.

---

## Phase 6: User Story 4 – Einschränkung einschalten (Priority: P2)

**Goal**: Eingeschränkte Mandate bleiben im Export, während Vertrauenspersonen sie nicht sehen.

**Independent Test**: Einschränkung einschalten, Lauf, Mandat fehlt in der Liste, ist im Export
(spec.md US4).

- [X] T054 [P] [US4] Integrationstest `…/test/export/RestrictedExportIT.java`: ein nach 004 eingeschränktes Mandat ist im Export mit allen pflichtigen Angaben und `eingeschraenkt = true`, für die zuständige Vertrauensperson nicht sichtbar (Spec FR-016; 004 FR-010)
- [X] T055 [US4] Falls T054 rot: `…/mandate/internal/MandateExportService.java` liest eingeschränkte Mandate ausdrücklich ein (die Abfragen der Vertrauensperson schließen sie aus, 004)
  - **Umsetzung:** Nicht nötig; T054 war ohne Änderung grün, weil `MandateExportService` nach Status `ACTIVE`/`ARCHIVED` liest und die Einschränkung nur markiert.
- [X] T056 [US4] `docs/operations/maintenance.md` (Einstellung `vera.retention.restriction-enabled`): Voraussetzung „Export in Betrieb“ ist mit Feature 005 erfüllt; das Einschalten bleibt Entscheidung des Betreibers (Spec FR-016)

**Checkpoint**: Die Einschränkung aus 004 kann eingeschaltet werden.

---

## Phase 7: User Story 6 – Vollexport für einen Systemwechsel (Priority: P3)

**Goal**: Vollexport aller noch vorhandenen Angaben mit Zuständigkeit und Änderungsprotokoll,
nur nach Freigabe durch den Betreiber und Bestätigung des Zwecks.

**Independent Test**: Schalter an, Zweck bestätigen, Vollexport prüfen; Schalter aus, abgewiesen
(spec.md US6).

### Tests for User Story 6

- [X] T057 [P] [US6] `…/test/mandate/MandateExportIT.java` erweitern: `FULL` liefert alle vorhandenen Angaben einschließlich nicht pflichtiger und `owner`; nach 004 entfernte Angaben und Verlaufseinträge ohne Werte fehlen; Umfang nur `ALL` (Spec FR-021, FR-022)
- [X] T058 [P] [US6] `…/test/export/ExportRequestIT.java` erweitern: Vollexport bei `vera.export.full-enabled = false` 403 `FULL_EXPORT_DISABLED` mit `EXPORT_REJECTED`; eingeschaltet ohne `purposeConfirmed` 422 `PURPOSE_NOT_CONFIRMED`; `GET /api/exports/options` meldet den Schalter; Umfang außer `ALL` 422 (Spec FR-024, FR-025; data-model.md: Validierungsregeln, `kind = FULL`)
  - **Umsetzung:** Mit eingeschaltetem Schalter in `…/test/export/FullExportIT.java` (eigener Kontext); der ausgeschaltete Fall steht in `ExportRequestIT.fullDisabled`.
- [X] T059 [P] [US6] `…/test/export/ExportContentIT.java` erweitern: Vollexport mit Feldern aus contracts/export-format.md „Zusätzlich nur im Vollexport“, `zustaendig` als Benutzerkennung, keine Konto- oder Rollendaten; Ereignis mit Art `FULL` (Spec FR-021 bis FR-023)
  - **Umsetzung:** In `FullExportIT.content`.
- [X] T060 [P] [US6] `frontend/src/features/export/ExportPage.test.tsx` erweitern: Vollexport nur bei freigegebenem Schalter angeboten, Zwecktext und Pflicht-Kontrollkästchen, Umfang ausgeblendet (contracts/ui.md)
- [X] T061 [P] [US6] E2E `frontend/e2e/us23-vollexport.spec.ts` mit eingeschaltetem Schalter im Teststack (quickstart.md, Schritt 6)
  - **Umsetzung:** Testkonto `e2eexport.02`; `e2e/support/exports.ts` wiederholt das Erzeugen, solange ein anderer Test einen Export laufen hat (ein Export je Instanz). Ausgeführt mit T070.

### Implementation for User Story 6

- [X] T062 [US6] `…/mandate/internal/MandateExportService.java`: Zweig `FULL`
  - **Umsetzung:** Bereits mit T039/T052 umgesetzt.
- [X] T063 [US6] `…/export/internal/ExportService.java` und `web/ExportController.java`: Schalter `vera.export.full-enabled` (Standard `false`), `GET /api/exports/options`, Zweckbestätigung, `usernames()` für `zustaendig`; `…/export/internal/ExportWriter.java`: Felder des Vollexports
  - **Umsetzung:** Bereits mit T044/T045 umgesetzt; Controller in `…/export/internal/ExportController.java`.
- [X] T064 [US6] `frontend/src/features/export/ExportPage.tsx`: Vollexport nach contracts/ui.md; `compose.yaml` und `.github/workflows/ci.yml`: `VERA_EXPORT_FULL_ENABLED` nur im Teststack

**Checkpoint**: Alle User Stories umgesetzt.

---

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T065 [P] Leistungstest `backend/src/performanceTest/java/de/vera/next/export/ExportPerformanceTest.java`: 10.000 Mandate mit je etwa 20 Verlaufseinträgen in unter 10 Minuten; parallel Liste und Ansicht nach 001 SC-004 innerhalb ihrer Grenze (Spec SC-001, research R10)
  - **Ergebnis (2026-12-09, lokal):** 10.000 Mandate mit je 20 Einträgen in 17 s; während des Exports Liste p95 = 32 ms, Ansicht p95 = 17 ms (326 Aufrufe).
  - **Neu gemessen (2026-12-25, lokal, Issue #126):** 11.000 Mandate mit abgeschlossener Version 1 (020 FR-015) und je 20 Einträgen in 26 s; während des Exports Liste p95 = 41 ms, Ansicht p95 = 25 ms (je 446 Aufrufe). Seit 020 fehlte den Testmandaten die abgeschlossene Version, der Export war leer; der Test prüft jetzt auch die Versionen in der Datei.
- [X] T066 [P] Dokumentation Betrieb: `docs/operations/maintenance.md` (Einstellungen `vera.export.directory`, `vera.export.full-enabled`, `vera.export.pause`; Freigabe des Vollexports auf Anweisung des Verantwortlichen, Spec FR-025); `docs/release-notes.md` (Abschnitt Feature 005: Rolle, Exportverzeichnis, Neustart beendet Exporte, Vollexport aus)
  - **Umsetzung:** Abschnitt „Export an die Finanzbehörde“ in maintenance.md; Feature 005 in release-notes.md.
- [X] T067 [P] `docs/data-retention.md` (Exporte höchstens 24 Stunden, Metadaten weitere 24 Stunden, Ereignisse 2 Jahre) und `docs/operations/security-inventory.md` (Exportdatei, Passwort, Rolle `EXPORT`, Sammlung `exports`, Verbindung Anwendung → Exportverzeichnis, Kryptoinventar AES-256 WinZip-AES, ressourcenintensive Funktion Export); in `specs/005-export-finanzbehoerde/asvs-level2.md` je Zeile den tatsächlichen Test nennen
- [X] T068 [P] Modul-READMEs `…/mandate/README.md`, `…/audit/README.md`, `…/identity/README.md` um die neuen Schnittstellen; `specs/001-mandatsverwaltung/contracts/modules.md` um die Ergänzungen aus contracts/modules.md
  - **Umsetzung:** Zusätzlich `…/export/README.md` und `…/retention/README.md`; Signaturen in contracts/modules.md an die Umsetzung angeglichen.
- [X] T069 Ausdrückliche Sicherheitsprüfung (Constitution I: neue Rolle, neue Zugriffsregel, Weg zum Abzug aller Mandatsdaten) gegen `specs/005-export-finanzbehoerde/checklists/security.md` und plan.md §Threat Model; Ergebnis in `specs/005-export-finanzbehoerde/security-review.md`
  - **Ergebnis:** Zwei Lücken gefunden und behoben (Aufräumen beim Start löschte jede Datei des Verzeichnisses; Rechte eines vorhandenen Verzeichnisses wurden geändert); Bestätigung durch einen menschlichen Prüfer steht aus.
- [X] T070 `./gradlew -p backend check`, `npm --prefix frontend run check`, `npm --prefix frontend run e2e` und die manuelle Abnahme aus `specs/005-export-finanzbehoerde/quickstart.md` (einschließlich Öffnen mit 7-Zip) durchlaufen; je Schritt den abdeckenden Test in quickstart.md eintragen; dabei SC-001 bis SC-006 prüfen
  - **Ergebnis (2026-12-09):** Backend-`check` und Frontend-`check` grün. E2E auf frischem Stack: 57 bestanden, 1 übersprungen. Rot blieb nur us1 Szenario 5 (Zurück nach dem Abmelden); allein ausgeführt sind alle 11 Tests von us1 grün, der Fehler hängt von der Last paralleler Tests ab und nicht von 005. Die E2E-Läufe deckten auf, dass `/export` (und `/verwaltung/aufbewahrung` aus 004) beim Neuladen nicht ausgeliefert wurde; behoben, Nachweis `HttpSurfaceIT`. 7-Zip 26.00 öffnet ein mit `ExportWriter` erzeugtes Archiv nur mit dem Passwort, alle Einträge „AES-256 Deflate“. Leistungstest SC-001 siehe T065. SC-002 bis SC-006 durch die in quickstart.md genannten Tests belegt.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sofort; T002 vor T005
- **Foundational (Phase 2)**: nach Phase 1; T005 zuerst (Risikotest, rot bis T006); T007 vor T008; T014 vor T015; blockiert alle Stories
- **US5 (Phase 3)**: nach Phase 2; Voraussetzung für die E2E der übrigen Stories
- **US1 und US3 (Phase 4)**: nach Phase 2; T037 braucht T038
- **US2 (Phase 5)**: nach US1 (T052 nach T039, T053 nach T042)
- **US4 (Phase 6)**: nach US1
- **US6 (Phase 7)**: nach US2 (Verlauf mit allen Feldern) und US1
- **Polish (Phase 8)**: nach den gewünschten Stories; T069 und T070 zuletzt

### Within Each User Story

- Tests zuerst und rot, dann `mandate`/`audit`/`identity`, dann `export`, dann Controller, dann Oberfläche
- `MandateExportService.java` in T011, T039, T052, T055, T062 nacheinander
- `ExportWriter.java` in T042, T053, T063 nacheinander
- `ExportService.java` und `ExportController.java` in T044/T045, T063 nacheinander
- `MandateExportIT.java` in T025, T049, T057 nacheinander; `ExportContentIT.java` in T029, T050, T059; `ExportRequestIT.java` in T028, T058
- `ExportPage.tsx` und `ExportPage.test.tsx` in T036/T047, T060/T064 nacheinander
- `compose.yaml` und `ci.yml` in T038, T064 nacheinander

### Parallel Opportunities

- Phase 1: T001 bis T004 parallel
- Phase 2: T007, T009, T010, T011, T012, T013, T016, T018 parallel; T005/T006, T014/T015, T017 nacheinander
- US4 kann parallel zu US2 laufen
- In jeder Story die Testaufgaben mit [P] parallel, soweit sie nicht dieselbe Datei ändern
- Phase 8: T065 bis T068 parallel

---

## Parallel Example: User Story 1 und 3

```bash
# Tests gemeinsam starten (alle müssen zunächst fehlschlagen):
Task: "T025 mandate/MandateExportIT.java"
Task: "T026 identity/AccountDirectoryIT.java"
Task: "T027 export/ExportPasswordsTest.java, ExportFormatContractTest.java"
Task: "T028 export/ExportRequestIT.java"
Task: "T029 export/ExportContentIT.java"
Task: "T030 export/ExportAccessIT.java"
Task: "T031 export/ExportCleanupIT.java"
Task: "T033 export/ExportEventsIT.java"
Task: "T034 export/ExportMarkerLeakIT.java, ExportCsrfIT.java"
Task: "T036 ExportPage.test.tsx"

# Unabhängige Bausteine danach parallel:
Task: "T039 MandateExportService"
Task: "T040 MongoAccountDirectory"
Task: "T041 ExportPasswords"
Task: "T043 ExportStore, ExportCleanup"
```

---

## Implementation Strategy

### MVP First

1. Phase 1 und 2; scheitert T005 (zip4j schreibt kein lesbares AES-256-Archiv), zuerst einen
   Ausweichweg in research R4 festlegen
2. US5: Rolle vergeben
3. US1 und US3 zusammen: Export mit Verschlüsselung, Ablauf und Ereignissen – erst beide zusammen
   sind das MVP
4. **Anhalten und prüfen** mit quickstart.md, Schritte 1 bis 4 und 7, einschließlich Öffnen mit
   7-Zip

### Incremental Delivery

1. US2: Verlauf
2. US4: Einschränkung (Prüfung und Doku)
3. US6: Vollexport (bleibt im Betrieb ausgeschaltet bis zur Freigabe)
4. Phase 8 vor jedem Produktivbetrieb

Vor dem Produktivbetrieb außerdem nötig: Entscheidung zu R-18 in docs/risk-acceptance.md,
Bestätigung der Annahme „Behörde nimmt JSON an“ und der Rechtsgrundlage des Vollexports (P-12),
Exportverzeichnis (P-21), Aufnahme der Exportereignisse in die Protokollauswertung (P-17).

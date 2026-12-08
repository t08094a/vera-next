---

description: "Aufgabenliste für Feature 004 Aufbewahrung und Löschung"
---

# Tasks: Aufbewahrung und Löschung

**Input**: Entwurfsdokumente in `specs/004-aufbewahrung-loeschung/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md),
[asvs-level2.md](asvs-level2.md), [checklists/security.md](checklists/security.md)

**Tests**: Pflicht. Constitution VI verlangt für jede Verhaltensänderung zuerst einen
fehlschlagenden Test. Testaufgaben stehen vor der zugehörigen Umsetzung und MÜSSEN vor ihr rot
sein. Testschichten nach Constitution VII. Integrationstests laufen mit fester Uhr
(`TestClock`, Europe/Berlin) und mit den echten Rollen aus `deploy/mongodb/`.

**Organization**: Aufgaben sind nach User Stories gruppiert. Reihenfolge nach plan.md
(Umsetzungsreihenfolge): US4 → US1 → US2 → US3 → US5. US1 und US2 gehören zusammen: US1 DARF
nicht ohne US2 in Betrieb gehen (spec.md US2). Der Löschlauf beachtet Löschsperren schon in US1
(Tests legen Sperren dort direkt in `deletion_holds` an); Verwaltung, Aufhebung und
Nebenläufigkeit folgen in US2.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel ausführbar (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: zugehörige User Story (US1 bis US5 aus spec.md)
- Feldregeln stehen in [data-model.md](data-model.md); Aufgaben verweisen darauf als
  `data-model.md: Sammlung.feld` und wiederholen die Regeln nicht.

## Path Conventions

- Backend: `backend/src/main/java/de/vera/next/<modul>/` (öffentliche API im Wurzelpaket, Rest
  unter `internal/`); Tests unter `backend/src/test/java/de/vera/next/<modul>/`, Testdaten-Code
  unter `backend/src/localDev/`
- Abkürzungen: `…/retention/` = `backend/src/main/java/de/vera/next/retention/`,
  `…/mandate/` = `backend/src/main/java/de/vera/next/mandate/`,
  `…/audit/` = `backend/src/main/java/de/vera/next/audit/`,
  `…/test/retention/` = `backend/src/test/java/de/vera/next/retention/` (entsprechend für andere Module)
- Frontend: `frontend/src/`, Unit-Tests neben dem Code, E2E unter `frontend/e2e/`
- Vertrag: Die Ergänzung `contracts/openapi.yaml` wird in
  `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammengeführt (Quelle für
  `npm run generate:api`)

---

## Phase 1: Setup (gemeinsame Infrastruktur)

**Purpose**: Vertrag, Entscheidungsdokumente, Restrisiko und Betriebspunkte

- [X] T001 [P] Vertrag zusammenführen: Pfade `/api/admin/retention/**`, Schemas (`HoldInput`, `Hold`, `Approval` mit `counts.mandates` und `counts.restrict`, `RestoreState`, `RetentionOverview`), Problemcodes und `503 RESTORE_IN_PROGRESS` an `/api/mandates/**` sowie `retentionReduced` in `MandateResponse` aus `specs/004-aufbewahrung-loeschung/contracts/openapi.yaml` in `specs/001-mandatsverwaltung/contracts/openapi.yaml` übernehmen (Version 1.4.0); Typen mit `npm --prefix frontend run generate:api` nach `frontend/src/shared/api/schema.d.ts` erzeugen; `check:api` muss grün sein
- [X] T002 [P] ADR `docs/adr/0010-aufbewahrung-und-loeschung.md` anlegen (Entscheidungen research R1–R14, R17; Status „angenommen“; einmaliges Entfernen alter Ereignisse beim ersten Anlegen des TTL-Index nennen) und in `docs/adr/0006-consistency-and-database-roles.md` auf die Rolle `veraRetention` verweisen
- [X] T003 [P] Restrisiko R-17 (Spec FR-020: vorgetäuschte Freigabe oder Bestätigung) als Entwurf in `docs/risk-acceptance.md` eintragen; in `docs/operations/production-readiness.md` P-05 auf R-01 bis R-17 erweitern, P-19 (täglicher Zeitplaner, research R1) und P-20 (Sicherungen höchstens 35 Tage, Spec FR-015, research R17) anlegen, P-12 um Feldklassen (Spec FR-002), 2-Jahres-Frist und die Lücke zu Art. 17 vor X+4 (Spec, Annahmen) ergänzen, P-16 um die Datenschutzhinweise nach Spec FR-021 ergänzen

---

## Phase 2: Foundational (blockierende Voraussetzungen)

**Purpose**: Risikotest, Rollen, Modul, Fristen, Feldklassen, Schnittstellen, Ereignistypen,
Einstieg des Löschlaufs. Keine Story beginnt vor Abschluss dieser Phase.

### Risikotest zuerst (plan.md, Umsetzungsreihenfolge Schritt 1)

- [X] T004 Integrationstest `…/test/retention/RetentionTransactionSpikeIT.java`: eine Transaktion als `vera_retention` macht ein archiviertes Mandat zum Grabstein nach data-model.md: mandates.erased (Grabstein), entfernt seine `change_log`-Einträge, schreibt einen Löschnachweis nach data-model.md: deletion_records und erhöht data-model.md: retention_state.guard.seq; ein gleichzeitiges Setzen einer Sperre als `vera_app` mit Erhöhung desselben Wächters führt zum Schreibkonflikt, die unterlegene Transaktion wird mit `TransactionRetries` wiederholt und sieht danach den neuen Stand (research R5a, plan T-L2). Der Test ist rot, bis T006 umgesetzt ist; scheitert er aus einem anderen Grund (z. B. kein Schreibkonflikt), vor Phase 3 einen Ausweichweg in research R5a festhalten

### Datenbankrollen

- [X] T005 Rollentest zuerst: `backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java` um die Tabelle aus research R2 erweitern: `vera_app` darf auf `mandates`, `change_log`, `security_events`, `deletion_holds`, `deletion_records` nichts entfernen, `deletion_records` nicht lesen, `retention_state` nur mit `holdsConfirmed*` ändern, `retention_approvals` nicht anlegen; `vera_retention` darf nur die Rechte aus R2, insbesondere kein `remove` auf `mandates` und `security_events`, keinen Zugriff auf `accounts` und Sitzungen (Spec FR-014, plan T-L1)
- [X] T006 Rollen nach T005: neues Skript `deploy/mongodb/retention-role.js` (Rolle `veraRetention`, Benutzer `vera_retention`, Passwort lokal aus `MONGO_RETENTION_PASSWORD`, produktiv X.509 wie `maintenance-role.js`); `deploy/mongodb/app-role.js` um die neuen Sammlungen; Aufruf in `deploy/mongodb/entrypoint.sh` und `deploy/mongodb/init-replica-set.js`; Variable in `compose.yaml`; Beschreibung in `deploy/mongodb/README.md`; `backend/src/test/java/de/vera/next/support/MongoTestSupport.java` bindet `retention-role.js` ein und bietet die Verbindung als `vera_retention` an

### Modul `retention` und Architekturregeln

- [X] T007 [P] Architekturtests zuerst: `backend/src/test/java/de/vera/next/retention/RetentionModuleTest.java` (Modul nutzt nur `shared`, `audit`, `identity`, `mandate`) und Regeln aus contracts/modules.md (Architekturregeln) in `backend/src/test/java/de/vera/next/architecture/ModuleStructureTest.java`: nur `retention` nutzt `MandateRetention`, nur `mandate` nutzt `ChangeLogRetention`, `retention.internal.web` hängt nicht von `MandateRetention` ab, `mandate` und `audit` kennen `retention` nicht, Klassen des Löschlaufs sind in der Webanwendung nicht geladen (plan T-L6)
- [X] T008 Modulgerüst nach T007: `…/retention/package-info.java` (erlaubte Abhängigkeiten), `…/retention/README.md` (Zweck, Sammlungen, Befehle, Tests; vervollständigt in T072), Pakete `internal/run`, `internal/web`, `internal/monitor`

### Fristen und Feldklassen (`mandate`)

- [X] T009 [P] Unit-Test zuerst `…/test/mandate/DueDatesTest.java`: Regeln `REDUCE`, `RESTRICT`, `ERASE`, `ERASE_RESIDUE` und `RECORD_EXPIRY` nach research R3 (Tabelle) an den Grenztagen 31.12./1.1. in Europe/Berlin (1.1. 00:00 Ortszeit, nicht UTC), Kündigung zum 31.12. und Ausschluss im Jahr (US1-3), aktive und gekündigte Mandate nie fällig (Spec FR-004), Ausschluss nach Kündigung (Edge Case, 001 FR-069); dann `…/mandate/internal/DueDates.java` (Spec FR-001, plan T-L5)
- [X] T010 [P] Unit-Test zuerst `…/test/mandate/RetentionFieldsTest.java`: jedes Feld von `MandateContent.values()` und jedes Dokumentfeld gehört genau einer Klasse nach data-model.md: Feldklassen an (Spec FR-002, FR-003, plan T-L13); dann `…/mandate/internal/RetentionFields.java`

### Felder, Indizes und Sammlungen

- [X] T011 `…/mandate/internal/MandateDocument.java` und `…/mandate/internal/MandateRepository.java` um data-model.md: mandates.retention.reducedAt, mandates.retention.restrictedAt und mandates.erased; neue Indizes nach data-model.md: mandates (Neue Indizes) in `…/mandate/internal/MandateIndexes.java`; Test in `…/test/mandate/MandateIntegrationTest.java` ergänzen (Indizes vorhanden, bestehende Abfragen unverändert)
- [X] T012 [P] Neue Werte in `…/audit/SecurityEventType.java` nach data-model.md: security_events (Tabelle neue Typen), einschließlich `RETENTION_ACTION_REJECTED` und `RETENTION_RESTRICTION_ENABLED`; Details nur nach dem bestehenden Muster (research R19); Test zuerst in `…/test/audit/SecurityEventLogIT.java` (keine freien Texte in Details)
- [X] T013 [P] Sammlungen des Moduls (**Umsetzung:** Namen in `…/retention/internal/RetentionCollections.java`, Wächterdokument beim Start, Index der Läufe in der Webanwendung und der Nachweise im Löschprozess; die Dokumentklassen entstehen mit ihren Stories, damit kein ungenutzter Code entsteht; Test in `HoldGuardIT`): Dokumentklassen für data-model.md: deletion_holds, retention_state, retention_observations, retention_approvals, retention_runs, deletion_records in `…/retention/internal/` (`DeletionHold.java`, `RetentionState.java`, `RetentionApproval.java`, `RetentionRunRecord.java`, `DeletionRecord.java`) und Indizes (`deletion_records.deleteFrom`, eindeutige `_id` der Sperren) in `…/retention/internal/RetentionIndexes.java`; Test zuerst in `…/test/retention/RetentionIndexesIT.java`
- [X] T014 Wächter `…/retention/internal/run/HoldGuard.java`: erhöht data-model.md: retention_state.guard.seq in der laufenden Transaktion und prüft wirksame Sperren (Instanz oder data-model.md: deletion_holds._id `M-<Nummer>`) für eine Mandatsnummer (research R5a); Test in `…/test/retention/HoldGuardIT.java`

### Veröffentlichte Schnittstellen

- [X] T015 [P] `…/mandate/MandateRetention.java`, `…/mandate/DueMandate.java`, `…/mandate/DueRule.java` mit den Signaturen aus contracts/modules.md (`mandate`); Umsetzung als Gerüst in `…/mandate/internal/MandateRetentionService.java` (`findDue` mit `DueDates`, ändernde Methoden folgen in US1 und US3); Test zuerst in `…/test/mandate/MandateRetentionFindDueIT.java` (liefert nur ID, Nummer, Version, Regel; keine Inhalte)
- [X] T016 [P] `…/audit/ChangeLogRetention.java` mit den Signaturen aus contracts/modules.md (`audit`); Umsetzung als Gerüst in `…/audit/internal/MongoChangeLog.java` (Methoden folgen in US1 und US3) — **Umsetzung:** `removeAll` umgesetzt (Test mit T022), `stripValues` folgt mit T055
- [X] T017 [P] `backend/src/main/java/de/vera/next/identity/RecentReauthentication.java` mit Umsetzung auf `…/identity/internal/Reauthentication.java` (research R15); Test zuerst in `backend/src/test/java/de/vera/next/identity/RecentReauthenticationIT.java` (beide Faktoren höchstens 5 Minuten)

### Einstieg des Löschlaufs

- [X] T018 Test zuerst (**Umsetzung:** `RetentionApplicationTest`, `RetentionProcessIT`; der Löschprozess startet den Kontext ohne die Migrationen der Konten, `vera.identity.migrations.enabled=false`, und `veraRetention` hat auf die Sammlungen von `identity` und `web` nur Indexrechte) `…/test/retention/RetentionApplicationTest.java`: ohne `VERA_RETENTION_MONGODB_URI` Abbruch mit Code 2 und Hinweis; unbekannter Befehl Abbruch; Befehle `run`, `status`, `restored` werden erkannt; die Webanwendung lädt keine Klasse des Löschlaufs (`@ConditionalOnProperty vera.retention.process`); dann `…/retention/RetentionApplication.java` und `…/retention/internal/RetentionCommand.java` nach dem Muster von `backend/src/main/java/de/vera/next/maintenance/MaintenanceApplication.java` (ohne Web-Server, Rückgabecode 0/1, contracts/modules.md `retention`)

### Frontend-Grundlagen

- [X] T019 [P] Route `/verwaltung/aufbewahrung` nur für `ADMINISTRATOR` (contracts/ui.md, Routen) in `frontend/src/app/Router.tsx` und Eintrag „Aufbewahrung“ in `frontend/src/features/admin/AdminNav.tsx`; leere Seite `frontend/src/features/admin/RetentionPage.tsx` und `frontend/src/features/admin/retentionApi.ts`; Tests zuerst in `frontend/src/app/Router.test.tsx` und `frontend/src/features/admin/AdminNav.test.tsx`

**Checkpoint**: Rollen, Modul, Fristen, Feldklassen und Einstieg stehen; Stories können beginnen.

---

## Phase 3: User Story 4 – Löschung von Sicherheitsereignissen und Lesezugriffen (Priority: P2)

**Goal**: Sicherheitsereignisse und Lesezugriffe verschwinden 731 Tage nach ihrem Entstehen,
kürzere Fristen bleiben, Löschsperren gelten nicht.

**Independent Test**: Einträge knapp vor und nach der 2-Jahres-Grenze anlegen; genau die älteren
verschwinden, kürzere Fristen unverändert (spec.md US4).

### Tests for User Story 4 ⚠️

- [X] T020 [P] [US4] Integrationstest `…/test/audit/SecurityEventTtlIT.java`: TTL-Index nach data-model.md: security_events (Index `occurredAt`, 731 Tage) vorhanden, Index auf `expiresAt` bleibt; ein Eintrag mit `occurredAt` vor 732 Tagen verschwindet, einer vor 729 Tagen bleibt (der TTL-Monitor ist in den Tests ausgeschaltet; geprüft werden Index und Datumsfeld); `MANDATE_READ` und `MANDATE_LIST_READ` betroffen; Sperre der Instanz ändert nichts (US4-3); geänderte Dauer ersetzt den Index per `collMod` beim Start (plan, Risiken); Einträge zu gelöschten Mandaten bleiben bis zu ihrer Frist (Spec FR-013)

### Implementation for User Story 4

- [X] T021 [US4] TTL-Index nach data-model.md: security_events (Index `occurredAt`, TTL 731 Tage) beim Start anlegen in `…/audit/internal/AuditIndexes.java` (research R9) — **Umsetzung:** feste Dauer statt Konfiguration, weil eine Änderung `collMod` bräuchte (plan, Risiken)

**Checkpoint**: Ereignisse und Lesezugriffe haben eine wirksame Frist.

---

## Phase 4: User Story 1 – Automatische Löschung nach Ablauf der Aufbewahrungsfrist (Priority: P1) 🎯 MVP

**Goal**: Der tägliche Löschlauf löscht Mandate ab X+11 und Reste nach FR-012 vollständig,
schreibt Löschnachweise, verlangt beim ersten Lauf und ab 100 Mandaten eine Freigabe und meldet
Ausfälle.

**Independent Test**: Archivierte Mandate mit verschiedenen Vertragsenden; Uhr auf 31.12. X+10
und 1.1. X+11; genau die fälligen samt Protokoll gelöscht, Nachweis vorhanden, Nummer nicht neu
vergeben (spec.md US1).

### Tests for User Story 1 ⚠️

- [X] T022 [P] [US1] Integrationstest `…/test/mandate/EraseIT.java` (**Umsetzung:** `…/test/retention/internal/run/EraseIT.java` im Löschprozess, weil nur `veraRetention` Protokolleinträge entfernen darf; das Verhalten des Grabsteins für Vertrauenspersonen folgt aus 001 FR-013, weil ihm `ownerId` fehlt): `MandateRetention.erase` als `vera_retention` macht das Mandat zum Grabstein nach data-model.md: mandates.erased (nur `_id`, `mandateNumber`, `status`, `erased`, `version`; kein `deletedAt`, kein Datenschlüssel), entfernt alle `change_log`-Einträge über `ChangeLogRetention.removeAll`; veraltete Version → `false`; Fehlerinjektion nach dem Entfernen des Protokolls → nichts geändert (Spec FR-006, plan T-L7); Grabstein verhält sich für Vertrauensperson und Administrator wie ein nie vorhandenes Mandat (US1-5); `MandateNumberAllocator` vergibt die Nummer nie neu (Spec FR-007, SC-003)
- [X] T023 [P] [US1] Integrationstest `…/test/mandate/ResidueIT.java` (**Umsetzung:** in `EraseIT.residue` und `RetentionRunIT.holdsKeepEverything`): Fehlanlage und Widerspruch (001 FR-066 bis FR-068) mit `deletedAt` im Jahr J: am 31.12. J+3 nichts, am 1.1. J+4 alle Protokolleinträge entfernt und Grabstein ohne data-model.md: mandates (Feld `deletedAt`) (Spec FR-012, research R7)
- [X] T024 [P] [US1] Integrationstest `…/test/retention/RetentionRunIT.java` (**Umsetzung:** `…/test/retention/internal/run/RetentionRunIT.java` mit Basis `RetentionProcessTest`; Fehlerinjektion je Mandat in `EraseIT.failureRollsBack`): Lauf mit `TestClock` an den Grenztagen (US1-1, US1-2, US1-3, US1-4); Löschsperre für `M-<Nummer>` bzw. `INSTANCE` (direkt angelegt) verhindert Löschung samt Resten (US2-1, US2-2, Spec FR-012); ausgefallene Läufe nachgeholt (Spec FR-005); Abbruch mitten im Lauf → bereits gelöschte bleiben, nächster Lauf führt den Rest aus (Spec FR-005); Lauf schreibt data-model.md: retention_runs (alle Felder) ohne Inhalte; Pause von 200 ms je 100 Mandate (research R16); gesperrtes Konto der Vertrauensperson ändert nichts (Spec FR-018)
- [X] T025 [P] [US1] Integrationstest `…/test/retention/DeletionRecordIT.java`: Nachweis je Löschung nach data-model.md: deletion_records.mandateNumber, deletion_records.kind, deletion_records.rule, deletion_records.occurredAt, deletion_records.deleteFrom, ohne Vertrauensperson und Inhalt (Spec FR-008, SC-004); `RECORD_EXPIRY` entfernt Nachweise ab `deleteFrom`, nicht bei Sperre ihres Umfangs; ohne Freigabe; keine Schnittstelle der Webanwendung liefert Nachweise
- [X] T026 [P] [US1] Integrationstest `…/test/retention/RetentionApprovalIT.java` (**Umsetzung:** Lauf in `RetentionRunIT`, Webteil in `…/test/retention/RetentionAdministrationIT.java`): erster Lauf (data-model.md: retention_observations.firstApprovalAt fehlt) und Lauf mit mehr als 100 Mandaten nach data-model.md: retention_approvals.counts (`mandates` zählt jedes Mandat einmal) → `WAITING_FOR_APPROVAL`, nichts gelöscht, `RETENTION_APPROVAL_REQUESTED`; `GET /api/admin/retention` zeigt nur Zahlen, nie data-model.md: retention_approvals.mandateIds; Lauf als eigener Prozess mit `vera_retention`; Freigabe ohne erneute Anmeldung → `403 REAUTHENTICATION_REQUIRED` und `RETENTION_ACTION_REJECTED`; Freigabe setzt data-model.md: retention_approvals.status `APPROVED`, retention_approvals.approvedBy, retention_approvals.approvedAt, `RETENTION_APPROVED`; nächster Lauf führt genau die freigegebenen aus, überspringt inzwischen gesperrte, wird `EXECUTED`; Abbruch → bleibt `APPROVED`, nächster Lauf setzt fort; neuer Lauf mit anderer Menge → `SUPERSEDED`; neu fällige über der Schwelle → neue Freigabe; Freigabe älter als 7 Tage erscheint in `status`; Pfad nach data-model.md: Validierungsregeln `approvalId`, nicht `PENDING` → `409 APPROVAL_NOT_PENDING` (Spec FR-005a, US1-6, US1-7, plan T-L5)
- [X] T027 [P] [US1] Integrationstest `…/test/retention/RunMonitorIT.java` (**Umsetzung:** `RetentionAdministrationIT.missedRun`; vor dem ersten Lauf zählt `retention_state.state.monitorSince`): letzter erfolgreicher oder wartender Lauf älter als 36 Stunden → `RETENTION_RUN_MISSED` höchstens einmal je Kalendertag (data-model.md: retention_state.state.lastMissedReportOn) und ERROR-Log; fehlgeschlagener Lauf → `RETENTION_RUN_FAILED`, Rückgabecode 1 (Spec FR-009, plan T-L9)
- [X] T028 [P] [US1] Test `…/test/retention/RetentionStatusIT.java` (**Umsetzung:** `RetentionRunIT.overviewWithoutNumbersOrNotes`): `RetentionApplication status` zeigt die Angaben aus Spec FR-009 (letzter Lauf, Zahlen, offene Freigabe mit Alter, Sperren als Instanzsperre ja/nein, Zahl der Einzelsperren je Art, Alter der ältesten, angesetzte Aufhebungen, ausstehende Einschränkungen, Wiederherstellungszustand), ohne Mandatsnummern, Vermerke und Inhalte (SC-004); keinen Befehl, der eine Freigabe erteilt oder umgeht (Spec FR-005a)
- [X] T029 [P] [US1] Frontend-Test `frontend/src/features/admin/RetentionPage.test.tsx`: Abschnitt „Freigabe“ nach contracts/ui.md (Texte mit und ohne `firstRun`, Zahlen, Zeile „Einschränkung“ nur bei `restrict` > 0, keine Mandatsnummern, Rückfrage, erneute Anmeldung bei `REAUTHENTICATION_REQUIRED`); Hinweispunkt in `frontend/src/features/admin/AdminNav.test.tsx`
- [X] T030 [P] [US1] E2E `frontend/e2e/us19-freigabe.spec.ts` (US1-7: erster Lauf wartet, Freigabe, nächster Lauf löscht; Lauf über `frontend/e2e/support/retention.mjs` aus T039)

### Implementation for User Story 1

- [X] T031 [US1] `MandateRetentionService.erase` und `eraseResidue` (eine `MANDATORY`-Transaktion, bedingt auf Version, Grabstein nach data-model.md: mandates.erased, Datenschlüssel und `deletedAt` entfernt) in `…/mandate/internal/MandateRetentionService.java` und `…/mandate/internal/MandateRepository.java`; `ChangeLogRetention.removeAll` in `…/audit/internal/MongoChangeLog.java` (research R6, R7)
- [X] T032 [US1] Löschnachweise `…/retention/internal/run/DeletionRecords.java`: schreiben nach data-model.md: deletion_records.mandateNumber, deletion_records.kind, deletion_records.rule, deletion_records.occurredAt, deletion_records.deleteFrom, `RECORD_EXPIRY` mit Prüfung der Sperre (research R8)
- [X] T033 [US1] Freigaben `…/retention/internal/run/RetentionApprovals.java` (**Umsetzung:** `firstApprovalAt` in `…/run/Observations.java`): data-model.md: retention_observations.firstApprovalAt, retention_approvals.status, retention_approvals.createdAt, retention_approvals.counts, retention_approvals.mandateIds, retention_approvals.firstRun; Ersetzen, Ausführen, Entfernen nach 400 Tagen; Zählung je Mandat (research R11)
- [X] T034 [US1] Lauf `…/retention/internal/run/RetentionRun.java` und `…/retention/internal/run/RunRecorder.java`: Fälligkeiten über `MandateRetention.findDue`, Freigabe prüfen, je Mandat eine Transaktion mit `HoldGuard` und `TransactionRetries`, Löschnachweis, Pause je 100 Mandate, data-model.md: retention_runs.startedAt, retention_runs.finishedAt, retention_runs.outcome, retention_runs.counts, retention_runs.deferredByHold, retention_runs.errorCode (Entfernen nach 400 Tagen), `RETENTION_RUN_FAILED`; Befehl `run` in `…/retention/internal/RetentionCommand.java`
- [X] T035 [US1] Befehl `status` in `…/retention/internal/RetentionCommand.java` (Ausgabe nach T028)
- [X] T036 [US1] `RunMonitor` (stündlich in der Webanwendung) in `…/retention/internal/monitor/RunMonitor.java` mit data-model.md: retention_state.state.lastMissedReportOn (research R13)
- [X] T037 [US1] `GET /api/admin/retention` (Übersicht mit `approval`) und `POST /api/admin/retention/approvals/{approvalId}` mit `RecentReauthentication`, Pfadprüfung nach data-model.md: Validierungsregeln `approvalId`, `RETENTION_ACTION_REJECTED` bei Abweisungen in `…/retention/internal/web/RetentionController.java`; Schreibzugriff der Webanwendung nur auf data-model.md: retention_approvals.status, retention_approvals.approvedBy, retention_approvals.approvedAt; Wächter erhöhen
- [X] T038 [US1] Abschnitt „Freigabe“ und Hinweispunkt in `frontend/src/features/admin/RetentionPage.tsx`, `frontend/src/features/admin/retentionApi.ts` und `frontend/src/features/admin/AdminNav.tsx` (contracts/ui.md)
- [X] T039 [US1] Lokaler Start des Löschlaufs für E2E: npm-Skript `retention:run` in `frontend/package.json` und Hilfe `frontend/e2e/support/retention.mjs` starten `RetentionApplication run` als eigenen Prozess mit `VERA_RETENTION_MONGODB_URI` für `vera_retention` (Passwort aus `MONGO_RETENTION_PASSWORD`); kein Auslöser in der Webanwendung (contracts/modules.md, Architekturregeln). Testdaten mit archivierten Mandaten (Vertragsende relativ zum laufenden Jahr J: J−12, J−5, J−1) und einer Fehlanlage von J−5 in `backend/src/localDev/java/de/vera/next/mandate/localdev/LocalRetentionSeeder.java` (quickstart.md, Voraussetzungen); Architekturtest: nicht im Produktionsartefakt (001 FR-059)
  - **Umsetzung:** Der Seeder legt die Mandate über `MandateService.create` mit einer lokalen Anmeldung des Eigentümers an (Inhalt echt verschlüsselt) und datiert danach nur Status, Kündigung und Zeiten zurück. Er läuft nur in der Webanwendung (`@ConditionalOnWebApplication`), nicht im Lösch- oder Wartungsprozess, und nur für die Konten aus `VERA_SEED_RETENTION_OWNERS`, die noch keine Mandate haben. Der Löschprozess wird mit `VERA_SEED=none` gestartet. Architekturtest in `StartupSafetyTest.retentionTestDataNotOnClassPath`.

**Checkpoint**: Der Löschlauf löscht fällige Mandate nach Freigabe und beachtet Sperren. Nicht in
Betrieb nehmen vor Phase 5.

---

## Phase 5: User Story 2 – Löschsperre bei Hinderungsgrund (Priority: P1)

**Goal**: Administratoren setzen Löschsperren per Mandatsnummer oder für die Instanz, ohne den
Bestand zu erfahren; Aufhebungen wirken frühestens nach 7 Tagen und erst nach Beobachtung durch
den Lauf.

**Independent Test**: Sperre für ein fälliges Mandat und für die Instanz setzen, Lauf löscht
nichts; aufheben, vor 7 Tagen nichts, danach Löschung beim nächsten Lauf; alles protokolliert
(spec.md US2).

### Tests for User Story 2 ⚠️

- [X] T040 [P] [US2] Integrationstest `…/test/retention/DeletionHoldIT.java`: Setzen mit erneuter Anmeldung nach data-model.md: Validierungsregeln (`scope`, `mandateNumber`, `reasonKind`, `note`, unbekannte Felder `400`); `sameAnswerForUnknownNumber`: vorhandene, nie vergebene und gelöschte Nummer gleiche Antwort und gleiche Liste, ohne Lesen von `mandates` (Spec FR-011a, US2-5, plan T-L6); formal ungültige Nummer abgewiesen; zweite Sperre auf dieselbe Nummer → `409 HOLD_EXISTS`; Instanz- und Einzelsperre nebeneinander (Spec FR-011); Liste mit data-model.md: deletion_holds.scope, deletion_holds.mandateNumber, deletion_holds.reasonKind, deletion_holds.note, deletion_holds.setBy, deletion_holds.setAt; `DELETION_HOLD_SET` ohne Vermerk; jede Abweisung im Controller (ungültige Eingabe, bestehende Sperre, fehlende erneute Anmeldung) → `RETENTION_ACTION_REJECTED`; fehlende Rolle → `ACCESS_DENIED` der Filterkette (T043) (Spec FR-011a, US2-4, US2-7, US2-9)
  - **Umsetzung:** Eingabe wird vor der erneuten Anmeldung geprüft (422 auch ohne erneute Anmeldung; so bleibt die Matrix-Prüfung feindlicher Eingaben bei 400/422). Unlesbare Körper (unbekannte Felder, falsche Typen) weist der Konverter mit `400` ab, bevor der Controller läuft; dafür gilt `INPUT_REJECTED`, nicht `RETENTION_ACTION_REJECTED`. „Ohne Lesen von `mandates`“ sichert `ModuleStructureTest.retentionWebPartKnowsNoMandates`. Gemeinsame Basis `RetentionWebTest`.
- [X] T041 [P] [US2] Integrationstest `…/test/retention/HoldLiftIT.java`: Aufheben setzt data-model.md: deletion_holds.liftRequestedBy, deletion_holds.liftRequestedAt, deletion_holds.liftEffectiveAt, `DELETION_HOLD_LIFT_REQUESTED`; Rücknahme durch einen anderen Administrator entfernt sie, `DELETION_HOLD_LIFT_REVOKED` (US2-8); Lauf vor 7 Tagen löscht nichts; Lauf trägt data-model.md: retention_observations.liftObservations ein; nach 7 Tagen und eigener Beobachtung entfernt er die Sperre samt Vermerk, `DELETION_HOLD_LIFTED`, und holt fällige Löschungen nach (US2-3); `forgedEffectiveDateIgnored`: von der Webanwendung vorverlegtes `liftEffectiveAt` ändert nichts (plan T-L4); angesetzte Aufhebungen erkennt die Übersicht an `holds[].liftEffectiveAt` (contracts/openapi.yaml: Hold)
  - **Umsetzung:** Aufgeteilt, weil Webanwendung und Löschprozess verschiedene Kontexte brauchen: `retention/HoldLiftIT` (Ansetzen, Rücknahme, `LIFT_ALREADY_REQUESTED`, `NO_LIFT_REQUESTED`, 404) und `retention/internal/run/HoldLiftRunIT` (7 Tage eigene Beobachtung, vorverlegte Zeiten, neu angesetzte Aufhebung beginnt von vorn).
- [X] T042 [P] [US2] Nebenläufigkeitstest `…/test/retention/HoldRaceIT.java`: Sperre wird gesetzt, während der Lauf dasselbe Mandat bearbeitet → nach bestätigtem Setzen keine Löschung; vorher abgeschlossene Löschung bleibt (Edge Case „Löschsperre während eines Laufs“, SC-002, plan T-L2)
  - **Umsetzung:** In `retention/internal/run/HoldRaceIT` (Kontext des Löschprozesses). Die Sperre wird deterministisch zwischen den Transaktionen zweier Mandate gesetzt, über einen Haken an `HoldGuard.touch()`; den Fall der offenen Transaktion deckt `RetentionTransactionSpikeIT`.
- [X] T043 [P] [US2] Matrixtest `backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java` und CSRF-Test `…/test/retention/RetentionCsrfIT.java`: `/api/admin/retention/**` nur `ADMINISTRATOR` mit beiden Faktoren, Vertrauensperson → `403` mit `ACCESS_DENIED`; ohne CSRF-Token abgewiesen (US2-6, plan T-L11, T-L12); Wartungswerkzeug ohne Befehl für Sperren in `backend/src/test/java/de/vera/next/maintenance/MaintenanceCommandTest.java`
  - **Umsetzung:** Matrix um fünf Operationen der Aufbewahrung erweitert, `deletion_holds` zählt zu „nichts geändert“. CSRF mit Administrator nach erneuter Anmeldung in `retention/RetentionCsrfIT`.
- [X] T044 [P] [US2] Frontend-Tests `frontend/src/features/admin/RetentionPage.test.tsx`: Liste der Sperren (Umfang, Grund, Vermerk, „gesetzt am … von …“, Zustand „frühestens wirksam am …“, Hinweis über der Tabelle bei angesetzter Aufhebung, leere Liste), Formular (5 Ziffern, `inputmode="numeric"`, Vermerk mit Zähler und Hinweis, gleiche Erfolgsmeldung für jede Nummer, `HOLD_EXISTS`), Rückfragen für Aufheben und Rücknahme; Hinweispunkt bei angesetzter Aufhebung in `frontend/src/features/admin/AdminNav.test.tsx` (contracts/ui.md)
- [X] T045 [P] [US2] E2E `frontend/e2e/us18-loeschsperre.spec.ts` (US2-Szenarien 4, 5, 7, 8, 9)
  - **Umsetzung:** Sperren nur auf Nummern, die die Testdaten von US1 nie bekommen (99997, 99998, neu angelegtes aktives Mandat), damit `us19` nicht gesperrt wird. Administratoren `e2eadmin.05`, `.13`, `.14`; die CI legt jetzt 14 an.

### Implementation for User Story 2

- [X] T046 [US2] `DeletionHolds` (Setzen, Aufheben, Rücknahme, Liste) in `…/retention/internal/web/DeletionHolds.java`: Eingabeprüfung nach data-model.md: Validierungsregeln, data-model.md: deletion_holds._id als Umfang, Felder data-model.md: deletion_holds.scope, deletion_holds.mandateNumber, deletion_holds.reasonKind, deletion_holds.note, deletion_holds.setBy, deletion_holds.setAt, deletion_holds.liftRequestedBy, deletion_holds.liftRequestedAt, deletion_holds.liftEffectiveAt, keine Abfrage von `mandates`, Wächter erhöhen, Ereignisse mit `requireInTransaction`
  - **Umsetzung:** Wiederholung nach Schreibkonflikt mit dem Lauf (höchstens 5 Versuche), nie nach doppelter Sperre. Weitere Abweisungsgründe `LIFT_ALREADY_REQUESTED`, `NO_LIFT_REQUESTED` in data-model.md ergänzt.
- [X] T047 [US2] Endpunkte `POST /api/admin/retention/holds`, `POST` und `DELETE /api/admin/retention/holds/{holdId}/lift` (Pfad nach data-model.md: Validierungsregeln `holdId`) und `holds` in der Übersicht in `…/retention/internal/web/RetentionController.java` (nach T037)
- [X] T048 [US2] Wirksamwerden von Aufhebungen im Lauf in `…/retention/internal/run/RetentionRun.java`: Beobachtung in data-model.md: retention_observations.liftObservations, Entfernen nach `liftEffectiveAt` und 7 Tagen eigener Beobachtung, `DELETION_HOLD_LIFTED`, ohne Freigabe (research R10; nach T034)
  - **Umsetzung:** Eigene Klasse `HoldLifts` vor der Auswahl der Mandate. `liftObservations` speichert je Sperre `requestedAt` und `firstSeenAt`, sodass eine zurückgenommene und neu angesetzte Aufhebung von vorn beginnt, auch wenn kein Lauf die Rücknahme sah. Entfernen nur, wenn `liftRequestedAt` noch der beobachtete Antrag ist; Ereignis mit `RetentionEvents.systemInTransaction`.
- [X] T049 [US2] Liste, Formular, Aufheben und Rücknahme in `frontend/src/features/admin/RetentionPage.tsx` und `frontend/src/features/admin/retentionApi.ts`; Hinweispunkt bei angesetzter Aufhebung in `frontend/src/features/admin/AdminNav.tsx` (nach T038)

**Checkpoint**: US1 und US2 zusammen sind betriebsfähig (Voraussetzung für den Produktivbetrieb
der Löschung).

---

## Phase 6: User Story 3 – Einschränkung und Löschung nicht aufbewahrungspflichtiger Angaben (Priority: P2)

**Goal**: Ab X+4 entfallen die nicht pflichtigen Angaben aus Mandat und Protokollwerten; die
Einschränkung ist umgesetzt und bleibt bis zur Inbetriebnahme des Exports ausgeschaltet.

**Independent Test**: Archiviertes Mandat, Uhr auf 1.1. X+4: nicht pflichtige Angaben weg,
pflichtige erhalten; mit eingeschalteter Einschränkung unsichtbar, sonst sichtbar (spec.md US3).

### Tests for User Story 3 ⚠️

- [X] T050 [P] [US3] Integrationstest `…/test/audit/ChangeLogRetentionIT.java`: `stripValues` entfernt nur Änderungen der übergebenen Felder, verschlüsselt den Rest mit demselben Schlüssel neu, Gleichheitsprüfung wie `reencryptValues`; Akteur, Zeitpunkt, Art und Feldnamen bleiben; Eintrag ohne verbleibende Änderung ohne `changes` (Spec FR-003, data-model.md: change_log)
- [X] T051 [P] [US3] Integrationstest `…/test/mandate/ReduceIT.java`: am 1.1. X+4 nicht pflichtige Angaben nach data-model.md: Feldklassen aus Inhalt und Protokoll entfernt, data-model.md: mandates.retention.reducedAt gesetzt, pflichtige Angaben unverändert bis X+11 (US3-1); vor X+4 unverändert (US3-3); Löschnachweis `REDUCED`; Sperre → Mandat nicht reduziert, nach wirksamer Aufhebung beim nächsten Lauf (US3-5); kein Eintrag im Änderungsprotokoll (Spec FR-019); zählt für die Freigabe (Spec FR-005a); veraltete Version → `false`
  - **Umsetzung:** In `retention/internal/run/ReduceIT` (Kontext des Löschprozesses). Die Testhilfe `archived()` legt jetzt echt verschlüsselte Mandate und Protokollwerte an (`mandate/internal/RetentionTestMandates`). Fällig ist `REDUCE` am 1.1. X+4 nach `DueDates` (Vertragsende 31.12.2030 → 1.1.2034).
- [X] T052 [P] [US3] Integrationstest `…/test/mandate/RestrictedMandateIT.java`: mit `vera.retention.restriction-enabled=true` setzt der Lauf data-model.md: mandates.retention.restrictedAt, Liste und Detail verhalten sich wie für ein nicht vorhandenes Mandat (US3-2), auch bei Sperre (Edge Case), Löschnachweis `RESTRICTED`, erster Lauf mit Schalter setzt data-model.md: retention_observations.restrictionEnabledAt und protokolliert `RETENTION_RESTRICTION_ENABLED` einmal; mit `false` bleibt das Mandat sichtbar und data-model.md: retention_runs.pendingRestrictions zählt (US3-6, Spec FR-010a); data-model.md: retention_runs.restrictionEnabled je Lauf; gleichzeitiges Öffnen liefert nie einen Teilstand (Edge Case)
  - **Umsetzung:** Aufgeteilt in `retention/internal/run/RestrictIT` (Lauf mit Schalter) und `mandate/RestrictedMandateIT` (Liste und Abruf wie nicht vorhanden, `retentionReduced`). Kein Teilstand: Reduktion und Einschränkung ändern das Mandatsdokument in einem Schreibvorgang.
- [X] T053 [P] [US3] Frontend-Test `frontend/src/features/mandates/MandateDetailPage.test.tsx`: Hinweis bei `retentionReduced`, gelöschte Felder fehlen statt leer angezeigt (contracts/ui.md, Mandate)
- [X] T054 [P] [US3] E2E `frontend/e2e/us20-reduzierte-angaben.spec.ts` (US3-1 und US3-6 mit Testdaten und Lauf aus T039)
  - **Umsetzung:** Eigentümer `e2e.78`; der Seeder nimmt dafür eine Liste (`VERA_SEED_RETENTION_OWNERS`). Erste Freigabe und Lauf geschehen in `us19`, das Playwright vorher ausführt.

### Implementation for User Story 3

- [X] T055 [US3] `ChangeLogRetention.stripValues` in `…/audit/internal/MongoChangeLog.java` (nach T031)
- [X] T056 [US3] `MandateRetentionService.reduce` und `restrict` in `…/mandate/internal/MandateRetentionService.java` (Inhalt neu verschlüsseln mit demselben Schlüssel, `documentsHandedOverOn` entfernen, data-model.md: mandates.retention.reducedAt, mandates.retention.restrictedAt; research R5, R14); eingeschränkte Mandate in `…/mandate/internal/EffectiveStatus.java` und den Abfragen von `…/mandate/internal/MandateService.java` wie nicht vorhanden
  - **Umsetzung:** Gleichheitsprüfung des neu verschlüsselten Inhalts vor dem Schreiben. Eingeschränkte Mandate: `EffectiveStatus` liefert `DELETED`, `findOwn` und die Archivliste schließen `retention.restrictedAt` aus.
- [X] T057 [US3] `retentionReduced` in `…/mandate/internal/web/MandateResponse.java`; gelöschte Felder fehlen in der Antwort
- [X] T058 [US3] Regeln `REDUCE` und `RESTRICT` im Lauf, Schalter `vera.retention.restriction-enabled` (Standard `false`), data-model.md: retention_observations.restrictionEnabledAt, retention_runs.pendingRestrictions, retention_runs.restrictionEnabled, `RETENTION_RESTRICTION_ENABLED` in `…/retention/internal/run/RetentionRun.java` (nach T048)
  - **Umsetzung:** Eine Löschsperre hält `REDUCE` und `ERASE` zurück, nicht `RESTRICT` (US3-5, Edge Case „Löschsperre auf ein eingeschränktes Mandat“). Folgen `REDUCE` und `RESTRICT` desselben Mandats im selben Lauf, nutzt der zweite Schritt die neue Version.
- [X] T059 [US3] Hinweis „… nach Ablauf der Aufbewahrungsfrist gelöscht“ in `frontend/src/features/mandates/MandateDetailPage.tsx` (contracts/ui.md)

**Checkpoint**: Gestaffelte Löschung vollständig; Einschränkung bereit für das Export-Feature.

---

## Phase 7: User Story 5 – Fällige Löschungen nach Wiederherstellung einer Sicherung (Priority: P3)

**Goal**: Nach einer Wiederherstellung gibt VERA keine Mandate aus, bis ein Administrator die
Löschsperren bestätigt hat und der Lauf die fälligen Löschungen nachgeholt hat.

**Independent Test**: Bestand mit fälligen, nicht gelöschten Mandaten einspielen, `restored`
ausführen; Mandate erst nach Bestätigung und Lauf wieder verfügbar, fällige Daten gelöscht
(spec.md US5).

### Tests for User Story 5 ⚠️

- [X] T060 [P] [US5] Integrationstest `…/test/retention/RestoreIT.java`: `restored` setzt data-model.md: retention_state.state.restore (`startedAt`), `RETENTION_RESTORE_STARTED`; `/api/mandates/**` antwortet spätestens nach 10 s mit `503 RESTORE_IN_PROGRESS`, Anmeldung und Verwaltung erreichbar; ohne Bestätigung führt der Lauf weder `REDUCE`, `ERASE`, `ERASE_RESIDUE`, `RECORD_EXPIRY` noch Aufhebungen aus, `RESTRICT` und TTL laufen (Spec FR-016), Ergebnis `WAITING_FOR_HOLD_CONFIRMATION`; Bestätigung mit erneuter Anmeldung setzt `holdsConfirmedAt`/`holdsConfirmedBy`, `RETENTION_HOLDS_CONFIRMED`, ohne erneute Anmeldung `RETENTION_ACTION_REJECTED`; Lauf löscht alle fälligen (bei mehr als 100 nach neuer Freigabe), schreibt neue Löschnachweise, entfernt `restore`, `RETENTION_RESTORE_COMPLETED`; danach `/api/mandates` wieder erreichbar (US5-1, US5-2, SC-006, plan T-L8)
  - **Umsetzung:** Aufgeteilt in `retention/RestoreIT` (Webanwendung: 503 nach höchstens 10 s, 401 für Anonyme, Bestätigung, `ALREADY_CONFIRMED`, `NO_RESTORE_IN_PROGRESS`) und `retention/internal/run/RestoreRunIT` (Befehl `restored`, ausgesetzte Regeln, Nachholen, Abschluss, neue Freigabe). Die abgewiesenen Bestätigungen werden mit den Gründen `ALREADY_CONFIRMED` und `NO_RESTORE_IN_PROGRESS` protokolliert (data-model.md ergänzt). `holdsAtRun` aus research R8 steht nicht im Datenmodell und ist nicht umgesetzt.
- [X] T061 [P] [US5] Frontend-Tests: Abschnitt „Wiederherstellung“ mit Bestätigung in `frontend/src/features/admin/RetentionPage.test.tsx`; Meldung bei `503 RESTORE_IN_PROGRESS` in `frontend/src/features/mandates/MandateListPage.test.tsx` und `frontend/src/features/mandates/MandateDetailPage.test.tsx` (contracts/ui.md)
  - **Umsetzung:** Den Hinweispunkt prüft `RetentionPage.test.tsx` über den Navigationseintrag; `needsAttention` berücksichtigte die unbestätigte Wiederherstellung schon.

### Implementation for User Story 5

- [X] T062 [US5] Befehl `restored` (setzt data-model.md: retention_state.state.restore) in `…/retention/internal/RetentionCommand.java`; Aussetzen der sperrbaren Regeln und Abschluss in `…/retention/internal/run/RetentionRun.java` (research R12; nach T058)
  - **Umsetzung:** Gemeinsamer Zustand in `retention/internal/RestoreState`. Ein erneutes `restored` setzt den Beginn neu und verlangt eine neue Bestätigung. Ohne Bestätigung führt der Lauf nur `RESTRICT` aus, ohne Aufhebungen und ohne `RECORD_EXPIRY`. Abschluss nur bei Ergebnis `SUCCEEDED` und wenn nach dem Lauf nur noch gesperrte Löschungen fällig sind; `restore` wird nur entfernt, wenn `startedAt` unverändert ist.
- [X] T063 [US5] `RestoreFilter` (Zustand höchstens 10 s zwischengespeichert) für `/api/mandates/**` in `…/retention/internal/web/RestoreFilter.java`, Einbindung ohne Abhängigkeit von `mandate` zu `retention`; Bestätigung `POST /api/admin/retention/restore/confirmation` mit `RecentReauthentication` (schreibt nur `holdsConfirmedAt`, `holdsConfirmedBy` in data-model.md: retention_state.state.restore) und `restore` in der Übersicht in `…/retention/internal/web/RetentionController.java` (nach T047)
  - **Umsetzung:** `RestoreFilter` läuft nach der Filterkette von Spring Security (Anonyme erhalten weiter 401) und nur in der Webanwendung (`@ConditionalOnWebApplication`). Geht die Uhr zurück, liest er den Zustand neu. Bestätigung in `RetentionAdministration.confirmHolds`; Matrix (`AuthorizationMatrixIT`) und CSRF-Test ergänzt.
- [X] T064 [US5] Abschnitt „Wiederherstellung“ und Hinweispunkt in `frontend/src/features/admin/RetentionPage.tsx` und `frontend/src/features/admin/AdminNav.tsx`; Meldung `RESTORE_IN_PROGRESS` in `frontend/src/features/mandates/MandateListPage.tsx` und `frontend/src/features/mandates/MandateDetailPage.tsx` (nach T049, T059)
  - **Umsetzung:** Die Meldung `RESTORE_IN_PROGRESS` steht in `features/mandates/restoreProblem.ts` und gilt auch für Anlage, Bearbeitung und Kündigung.
- [X] T065 [US5] Wiederherstellungsverfahren in `docs/operations/backup-restore.md`: Aufbewahrung mindestens und höchstens 35 Tage (Spec FR-015), Prüfliste mit Schritt `restored` vor dem Start der Anwendung, Abgleich der Löschsperren mit der Liste des Verantwortlichen, Hinweis an Vertrauenspersonen zu verlorenen Mandaten und erneut vergebbaren Nummern (Spec, Annahmen; research R12)
  - **Umsetzung:** Prüfliste als Tabelle; Befehle des Löschlaufs folgen in `maintenance.md` mit T068.

**Checkpoint**: Alle User Stories umgesetzt.

---

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T066 [P] Leistungstest `…/test/retention/RetentionPerformanceTest.java`: 10.000 fällige Mandate mit je etwa 20 Protokolleinträgen in einem Lauf unter 15 Minuten; parallel der Leistungstest aus 001 SC-004 innerhalb seiner Grenze (Spec SC-005, research R16)
  - **Umsetzung:** Im Quellset `performanceTest` (`backend/src/performanceTest/java/de/vera/next/retention/RetentionPerformanceTest.java`), weil der Test nicht Teil von `check` sein soll. Der Löschprozess startet als eigener Kontext wie `RetentionApplication run`; parallel misst die Webanwendung Liste und Ansicht. Ergebnis lokal: 10.000 Mandate (9.000 vollständig gelöscht, 1.000 reduziert) in 171 s, p95 Liste 57 ms, Ansicht 37 ms.
- [X] T067 [P] Markerwert-Test `backend/src/test/java/de/vera/next/security/MarkerValueLeakIT.java` erweitern: Vermerk einer Sperre und Mandatsinhalte erscheinen nie in Ereignissen, Logs, `status`, `retention_runs` oder Löschnachweisen (Spec SC-004, plan T-L10)
  - **Umsetzung:** Statt `MarkerValueLeakIT` zu erweitern, zwei Tests im jeweiligen Kontext: `retention/HoldNoteLeakIT` (Webanwendung) und `retention/internal/run/RetentionMarkerLeakIT` (Löschprozess).
- [X] T068 [P] Dokumentation Betrieb: Befehle `run`, `status`, `restored`, Aufruf mit `VERA_RETENTION_MONGODB_URI`, Beispiele für den täglichen Zeitplaner (02:30 Europe/Berlin) und die Einstellung `vera.retention.restriction-enabled` (nur mit dem Export, Spec FR-010a) in `docs/operations/maintenance.md`; `docs/operations/production-readiness.md` P-13 als erfüllt markieren
  - **Umsetzung:** P-13 nicht vollständig erfüllt, weil Organisation und Export noch fehlen; vermerkt ist, dass Aufbewahrung und Löschung mit 004 umgesetzt sind.
- [X] T069 [P] `docs/data-retention.md` um Feldklassen (Spec FR-002, FR-003, data-model.md: Feldklassen), Löschnachweise, Grabstein und die 731 Tage ergänzen
- [X] T070 [P] Entwurf der Datenschutzhinweise (Speicherdauer: X+4, X+11, Einschränkung, Löschnachweise, Lesezugriffe; Spec FR-021) in `specs/004-aufbewahrung-loeschung/drafts/datenschutzhinweise-speicherdauer.entwurf.md` (research R18); Freigabe wie P-16
- [X] T071 [P] Sicherheitsinventar und ASVS-Nachweis: `docs/operations/security-inventory.md` um Rolle `veraRetention`, neue Sammlungen, Endpunkte und Prozess ergänzen; in `specs/004-aufbewahrung-loeschung/asvs-level2.md` je Zeile den abdeckenden Test nennen
- [X] T072 [P] `…/retention/README.md` vervollständigen; in `specs/001-mandatsverwaltung/spec.md` bei FR-028, FR-029 und FR-035 je einen Verweis auf 004 FR-019; `specs/001-mandatsverwaltung/contracts/modules.md` um die Ergänzungen aus contracts/modules.md; Modul-READMEs `…/mandate/README.md`, `…/audit/README.md` und `backend/src/main/java/de/vera/next/identity/README.md` um die neuen Schnittstellen
- [X] T073 Ausdrückliche Sicherheitsprüfung (Constitution I: neue Datenbankrolle, neue Prozessart mit Entfernrechten, Zugriffsregeln für `/api/mandates/**`) gegen `specs/004-aufbewahrung-loeschung/checklists/security.md` und plan.md §Threat Model; Ergebnis in `specs/004-aufbewahrung-loeschung/security-review.md`
  - **Umsetzung:** Dabei gefunden und behoben: `RestoreFilter` ließ sich mit kodiertem Pfad (`/api/%6Dandates`) umgehen; er vergleicht jetzt den dekodierten Pfad. Bestätigung durch einen menschlichen Prüfer offen.
- [ ] T074 `./gradlew -p backend check`, `npm --prefix frontend run check`, `npm --prefix frontend run e2e` und die manuelle Abnahme aus `specs/004-aufbewahrung-loeschung/quickstart.md` durchlaufen; je Schritt den abdeckenden Test in quickstart.md eintragen; dabei SC-001 bis SC-006 prüfen
  - **Stand 2026-12-08:** Backend- und Frontend-Prüfung grün; E2E 55 bestanden, `e2e:setup` auf leerer Instanz bestanden (lokal auf Port 18080). Dabei gefunden und behoben: Verbindung des Löschprozesses (`RetentionApplicationStartIT`), Passwort in Fehlermeldungen der E2E-Hilfen, Schreibkonflikt von `setup-code` direkt nach dem Start (`SetupCodeRetryTest`). Abgedeckte Tests je Schritt in quickstart.md. Offen: manuelle Abnahme nach quickstart.md durch den Verantwortlichen.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sofort
- **Foundational (Phase 2)**: nach Phase 1; T004 zuerst schreiben (Risikotest, rot bis T006); T005 vor T006; blockiert alle Stories
- **US4 (Phase 3)**: nach Phase 2; unabhängig von den anderen Stories
- **US1 (Phase 4)**: nach Phase 2
- **US2 (Phase 5)**: nach US1 (Controller, Lauf und Seite bauen auf T034, T037, T038 auf)
- **US3 (Phase 6)**: nach US2 (T058 nach T048)
- **US5 (Phase 7)**: nach US3 (T062 nach T058, T063 nach T047, T064 nach T049 und T059)
- **Polish (Phase 8)**: nach den gewünschten Stories; T073 und T074 zuletzt

### Within Each User Story

- Tests zuerst und rot, dann `mandate`/`audit`, dann Lauf, dann Controller, dann Oberfläche
- `RetentionRun.java` in T034, T048, T058, T062 nacheinander
- `RetentionController.java` in T037, T047, T063 nacheinander
- `RetentionCommand.java` in T018, T034, T035, T062 nacheinander
- `MandateRetentionService.java` in T015, T031, T056 nacheinander
- `MongoChangeLog.java` in T016, T031, T055 nacheinander
- `RetentionPage.tsx`, `RetentionPage.test.tsx`, `AdminNav.tsx` in T019, T029/T038, T044/T049, T061/T064 nacheinander
- `MandateDetailPage.tsx` und `MandateDetailPage.test.tsx` in T053/T059, T061/T064 nacheinander

### Parallel Opportunities

- Phase 1: T001 bis T003 parallel
- Phase 2: T007, T009, T010, T012, T013, T015, T016, T017, T019 parallel; T004 bis T006 und T011, T014, T018 nacheinander
- US4 kann parallel zu US1 laufen
- In jeder Story die Testaufgaben mit [P] parallel, soweit sie nicht dieselbe Datei ändern (siehe oben)
- Phase 8: T066 bis T072 parallel

---

## Parallel Example: User Story 1

```bash
# Tests für US1 gemeinsam starten (alle müssen zunächst fehlschlagen):
Task: "T022 mandate/EraseIT.java"
Task: "T023 mandate/ResidueIT.java"
Task: "T024 retention/RetentionRunIT.java"
Task: "T025 retention/DeletionRecordIT.java"
Task: "T026 retention/RetentionApprovalIT.java"
Task: "T027 retention/RunMonitorIT.java"
Task: "T028 retention/RetentionStatusIT.java"
Task: "T029 RetentionPage.test.tsx"
Task: "T030 e2e/us19-freigabe.spec.ts"

# Unabhängige Bausteine danach parallel:
Task: "T031 MandateRetentionService.erase/eraseResidue"
Task: "T032 DeletionRecords.java"
Task: "T033 RetentionApprovals.java"
Task: "T036 RunMonitor.java"
```

---

## Implementation Strategy

### MVP First

1. Phase 1 und 2; scheitert T004 aus einem anderen Grund als fehlender Umsetzung, zuerst den
   Ausweichweg festlegen
2. US4: TTL der Ereignisse – klein, sofort wirksam
3. US1 und US2 zusammen: Löschung mit Freigabe und Löschsperren – erst beide zusammen sind das
   MVP, weil US1 nicht ohne US2 in Betrieb gehen darf
4. **Anhalten und prüfen** mit quickstart.md, Schritte 1 bis 4 und 6

### Incremental Delivery

1. US3: Löschung nicht pflichtiger Angaben ab X+4, Einschränkung hinter dem Schalter
2. US5: Wiederherstellung
3. Phase 8 vor jedem Produktivbetrieb

Vor dem Produktivbetrieb außerdem nötig: Unterschrift zu R-17 in docs/risk-acceptance.md (Spec
FR-020), Freigabe der Datenschutzhinweise (Spec FR-021, T070), Bestätigung der Fristen und
Feldklassen (P-12), Zeitplaner (P-19) und Backup-Policy (P-20).

---

## Notes

- [P] = andere Dateien, keine Abhängigkeit von offenen Aufgaben
- Jede Aufgabe beginnt mit einem fehlschlagenden Test; Umsetzungsaufgaben ohne eigene
  Testnennung werden durch die vorangehenden Testaufgaben ihrer Phase abgedeckt
- Nach jeder Aufgabe oder logischen Gruppe committen
- Datenbankrollen, Löschung und Autorisierung brauchen eine ausdrückliche Sicherheitsprüfung
  (Constitution I, T073)

---

## Phase 9: Convergence

- [X] T075 Release-Hinweise für Feature 004 anlegen (z. B. `docs/release-notes.md`): einmaliges Entfernen aller Sicherheitsereignisse und Lesezugriffe älter als 731 Tage beim ersten Anlegen des TTL-Index, neue Rolle `veraRetention` mit eigenem Zertifikat und `VERA_RETENTION_MONGODB_URI`, täglicher Zeitplaner für `RetentionApplication run` (P-19), Sicherungen höchstens 35 Tage (P-20), Schalter `vera.retention.restriction-enabled` standardmäßig aus, erster Lauf wartet auf Freigabe; Verweis aus `docs/adr/0010-aufbewahrung-und-loeschung.md` per plan: Risiken (TTL-Index „in den Release-Hinweisen nennen“) (missing)
- [X] T076 Zustandsdiagramm von data-model.md: retention_approvals um den Übergang `APPROVED ──kein Paar mehr mit derselben Regel fällig──▶ SUPERSEDED (neue PENDING)` ergänzen, passend zur Regel in data-model.md: retention_approvals.items, per FR-005a (partial)

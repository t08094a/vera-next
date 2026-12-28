# Tasks: Monitoring mit Dashboard, Alarmen und Protokollweiterleitung

**Input**: Design documents from `/specs/035-monitoring/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/metrics.md, quickstart.md

**Issue**: [#65](https://github.com/t08094a/vera-next/issues/65)

**Tests**: Pflicht nach Constitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BV` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`,
`DM` = `deploy/monitoring`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Zustand auf einen Blick, US2 Messwerte bleiben intern, US3 Alarm, US4 Splunk

## Phase 1: Setup

- [X] T001 Abhängigkeiten `spring-boot-starter-actuator` und `micrometer-registry-prometheus` in backend/gradle/libs.versions.toml und backend/build.gradle.kts; Prüfsummen in backend/gradle/verification-metadata.xml nach docs/operations/dependency-updates.md (research R1).

## Phase 2: Foundational

- [X] T002 Modul `monitoring` in BT/architecture/ModuleStructureTest.java eintragen (abhängig nur von `shared`, Test schlägt fehl), dann BV/monitoring/package-info.java, BV/monitoring/internal/package-info.java und BV/monitoring/README.md.
- [X] T003 Positivliste der Messwerte, Stufen der Antwortzeiten, Port und Freigabe nur von `prometheus` in backend/src/main/resources/application.yaml (FR-004, FR-005, FR-009; research R2, R5, R6; Regel in data-model.md `management.server.port`).

**Checkpoint**: Die Anwendung startet unverändert, ohne weiteren Anschluss.

## Phase 3: User Story 2 - Messwerte bleiben intern (Priority: P1)

**Goal**: Der Endpunkt antwortet nur am eigenen Anschluss und nur mit Token.

**Independent Test**: `MetricsEndpointIT`, `MonitoringDisabledIT` und `MonitoringSettingsTest`.

US2 steht vor US1: Kein Messwert soll abrufbar sein, bevor der Zugang geschützt ist.

- [X] T004 [P] [US2] Test `MonitoringSettingsTest` in BT/monitoring/internal/MonitoringSettingsTest.java: aus ohne Token; an mit gültigem Token; ohne, mit 31 Zeichen, mit Leer- oder Sonderzeichen kein Start; gleicher und fehlender Anschluss kein Start; weder Fehlertext noch `toString` nennt das Token (FR-007, FR-008).
- [X] T005 [P] [US2] Test `MonitoringDisabledIT` in BT/monitoring/MonitoringDisabledIT.java: ohne Einstellung kein Anschluss, `/actuator/prometheus` am Anschluss der Anwendung ohne Messwerte (FR-005); `/actuator/prometheus` in BT/security/HttpSurfaceIT.java ergänzen (angemeldete Person).
- [X] T006 [P] [US2] Test `MetricsEndpointIT` in BT/monitoring/MetricsEndpointIT.java nach contracts/metrics.md, Tabelle der Fälle, mit zwei echten Anschlüssen: 200 mit Token; 401 ohne, mit falschem, mit leerem Token und mit Basic; andere Endpunkte und Pfade ohne Inhalt; der Anschluss der Anwendung auch mit Token ohne Messwerte (FR-006, FR-007, FR-009, SC-004).
- [X] T007 [US2] `MonitoringSettings` in BV/monitoring/internal/MonitoringSettings.java mit der Regel aus data-model.md `vera.monitoring.token` und `MetricsAccessConfiguration` in BV/monitoring/internal/MetricsAccessConfiguration.java, bis T004 bis T006 grün sind.

**Checkpoint**: Messwerte der Bibliotheken sind geschützt abrufbar.

## Phase 4: User Story 1 - Zustand von VERA auf einen Blick (Priority: P1) 🎯 MVP

**Goal**: Alle Messwerte aus FR-001 bis FR-003 und das Dashboard.

**Independent Test**: quickstart.md, Schritte 1 bis 4.

- [X] T008 [P] [US1] Test `SecurityEventMetricsTest` in BT/audit/internal/SecurityEventMetricsTest.java: jede Art ab Start mit 0 (data-model.md `vera_security_events_total`), Zählen nach dem Speichern, bei Transaktion erst nach dem Commit, nicht gespeicherte Ereignisse (data-model.md `vera_security_events_unrecorded_total`, FR-003).
- [X] T009 [US1] `SecurityEventMetrics` in BV/audit/internal/SecurityEventMetrics.java, Aufruf in BV/audit/internal/MongoSecurityEventLog.java, bis T008 grün ist.
- [X] T010 [P] [US1] Tests der Ergebnisse je Abruf in BT/banking/internal/download/BankDirectoryUpdateTest.java und BT/reference/internal/ReferenceUpdateIT.java: übernommen, nichts Neues, abgelehnt, nicht erreichbar, abgebrochen, nicht eingerichtet (FR-002).
- [X] T011 [US1] `DownloadMonitor` in BV/shared/DownloadMonitor.java und `DownloadCounters` in BV/monitoring/internal/DownloadCounters.java nach data-model.md `vera_downloads_total` (Test DownloadCountersTest), Aufrufe in BV/banking/internal/download/BankDirectoryUpdate.java und BV/reference/internal/ReferenceUpdate.java, bis T010 grün ist.
- [X] T012 [US1] `MetricsEndpointIT` erweitern: jeder genutzte Messwert aus contracts/metrics.md mit seinen Bezeichnungen; Markerwerte aus Mandat, Anmeldung und Pfad fehlen; unbekannte Pfade nur als `UNKNOWN` (FR-001, FR-004, SC-003).
- [X] T013 [US1] Aufbau in DM/compose.yaml, DM/prometheus/prometheus.yaml, DM/grafana/datasource.yaml und DM/grafana/dashboards.yaml (FR-012, research R10).
- [X] T014 [US1] Dashboard in DM/grafana/vera-next.json: Verfügbarkeit, Antwortzeiten, Fehlerraten, Anmeldungen und Fehlversuche, Aufgaben, MongoDB, offene Alarme, JVM (FR-010).

**Checkpoint**: Dashboard zeigt Werte aus einem laufenden VERA.

## Phase 5: User Story 3 - Alarm bei kritischen Zuständen (Priority: P2)

**Goal**: Geprüfte Regeln für jeden Zustand aus FR-011.

**Independent Test**: DM/check.sh.

- [X] T015 [US3] Test je Regel in DM/prometheus/alerts.test.yaml: auslösender und ruhiger Verlauf, dazu Neustart, mehrere Instanzen und ausgeschaltete Abrufe (SC-006, Edge Cases).
- [X] T016 [US3] Regeln in DM/prometheus/alerts.yaml mit Stufe, Text und Verweis auf docs/operations/monitoring.md, bis T015 grün ist (FR-011, FR-013).
- [X] T017 [US3] DM/check.sh: `promtool` für Konfiguration, Regeln und Tests; Dashboard und Regeln nutzen nur Messwerte aus contracts/metrics.md; jede Regel hat einen Test und einen Abschnitt in docs/operations/monitoring.md; Aufruf in .github/workflows/ci.yml.

## Phase 6: User Story 4 - Fehler in Splunk nachvollziehen (Priority: P2)

**Goal**: Das JSON-Log erreicht einen Empfänger mit der Schnittstelle von Splunk unverändert.

**Independent Test**: quickstart.md, Schritt 8, gegen einen nachgestellten Empfänger.

- [X] T018 [P] [US4] Test `StructuredLogIT` in BT/web/StructuredLogIT.java: Zeile eines Sicherheitsereignisses im Produktivformat ist eine JSON-Zeile mit Zeitpunkt, Stufe und Korrelations-ID wie in der Antwort; Sitzungs-ID, Kennwort und Markerwerte fehlen in der ganzen Ausgabe (FR-014, FR-017).
- [X] T026 [US4] Konto-ID aus allen Logzeilen entfernen (FR-017, nachträglich aus `/speckit-clarify`): zuerst Tests in BT/web/StructuredLogIT.java und BT/trustedperson/TrustedPersonDetailsIT.java, dann BV/audit/internal/MongoSecurityEventLog.java, BV/identity/internal/registration/ApprovalService.java, BV/trustedperson/internal/UnreadableDetails.java, DetailsKeyMaintenance.java und AccountContacts.java.
- [X] T019 [US4] Weiterleitung in DM/splunk/compose.yaml und Gegenseite in DM/splunk/indexes.conf und DM/splunk/props.conf (FR-015, FR-016; research R11, R12); nur `https`-Adressen, abgelehnt sonst schon beim Start der Weiterleitung oder, wo Compose das nicht prüfen kann, in der Doku als Pflicht genannt.
- [X] T020 [US4] Probe gegen einen nachgestellten Empfänger: Zeile kommt unverändert an; ohne Empfänger startet und antwortet VERA. Ergebnis in research.md R11 festhalten.
- [X] T027 [US4] Stacktraces im Log begrenzen (Fund aus T020: Docker teilt Zeilen ab 16 KiB): Test in BT/web/StructuredLogIT.java, dann `logging.structured.json.stacktrace` in backend/src/main/resources/application.yaml (FR-014).

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T021 [P] docs/adr/0032-monitoring.md und docs/operations/monitoring.md (Einrichtung, Zugang, Messwerte, Alarme mit Handlung, Empfänger der Alarme, Splunk, Aufbewahrung; FR-018).
- [X] T022 [P] docs/operations/security-inventory.md (Token, Verbindungen, Protokollinventar), docs/operations/production-readiness.md (P-03, neuer Punkt), specs/001-mandatsverwaltung/contracts/modules.md, READMEs von `audit`, `banking`, `reference` und `shared`.
- [X] T023 [P] docs/release-notes.md (kurz), .github/dependabot.yml und docs/operations/dependency-updates.md für die Images des Aufbaus.
- [X] T024 quickstart.md im Ganzen durchführen (Schritt 2 mit dem lokal gebauten JAR statt `--build`, Schritt 8 gegen einen nachgestellten Empfänger).
- [X] T025 `./gradlew -p backend check`, DM/check.sh und `.github/scripts/new-coverage.py`.

## Dependencies & Execution Order

- Phase 1 → Phase 2 → US2 → US1 → US3; US4 hängt nur von Phase 1 ab.
- US3 braucht die Namen aus T012; T017 braucht die Abschnitte aus T021.

## Parallel Example

- T004, T005 und T006 gleichzeitig; ebenso T008, T010 und T018.

## Implementation Strategy

1. MVP: Phase 1 bis 4, geschützte Messwerte mit Dashboard.
2. Dann Alarme (US3) und Splunk (US4).
3. Ein Pull Request: Issue #65 ist ein Anliegen, und die Teile sind einzeln klein.

## Phase 8: Convergence

- [X] T028 Abbruch eines Referenzwerte-Abrufs aus anderem Grund, zum Beispiel wegen der Datenbank, als `failed` statt `unreachable` zählen; Test in BT/reference/internal/ReferenceUpdateIT.java, dann BV/reference/internal/ReferenceUpdate.java per FR-002 (partial)

## Phase 9: User Story 5 - Log direkt im Dashboard (Priority: P3)

**Goal**: Das Log steht im Dashboard (nachträglicher Wunsch von Jochen, FR-019).

**Independent Test**: quickstart.md, Schritt 9.

- [X] T029 [US5] `DM/loki/loki.yaml` und `DM/alloy/config.alloy`, beide Dienste und der Log-Treiber von `app` in `DM/compose.yaml`, Datenquelle in `DM/grafana/datasource.yaml` (FR-019, research R13).
- [X] T030 [US5] Bereich „Log“ mit Filter nach Stufe und Korrelations-ID in `DM/grafana/vera-next.json`.
- [X] T031 [US5] `DM/check.sh` prüft auch die Konfiguration von Loki und Alloy.
- [X] T032 [US5] Probe mit laufendem VERA: Zeile im Dashboard, Suche nach Korrelations-ID, Neustart von VERA ohne Alloy; Ergebnis in research.md R13.
- [X] T033 [P] [US5] docs/operations/monitoring.md, docs/adr/0032-monitoring.md, docs/operations/security-inventory.md, docs/operations/dependency-updates.md und docs/release-notes.md.

# Implementation Plan: Monitoring mit Dashboard, Alarmen und Protokollweiterleitung

**Branch**: `035-monitoring` | **Date**: 2026-12-27 | **Spec**: [spec.md](spec.md) |
**Issue**: [#65](https://github.com/t08094a/vera-next/issues/65)

**Input**: Feature specification from `/specs/035-monitoring/spec.md`

## Summary

VERA stellt Messwerte über Spring Boot Actuator bereit: auf einem eigenen Anschluss, ohne Einstellung aus, nur mit Token und nur
nach Positivliste (research R1 bis R5). Zwei eigene Zähler ergänzen, was Bibliotheken nicht wissen: Sicherheitsereignisse je Art
und Ergebnisse der Abrufe (R7, R8). Eine zusätzliche Compose-Datei startet Prometheus und Grafana mit fertigem Dashboard und
geprüften Alarmregeln (R9, R10). Sie sammelt auch das Log mit Loki und zeigt es im
Dashboard (R13, nachträglich). Eine zweite leitet das vorhandene JSON-Log an Splunk weiter (R11, R12).

## Technical Context

**Language/Version**: unverändert: Java 25, Spring Boot 4.2

**Primary Dependencies**: neu `spring-boot-starter-actuator`, `micrometer-registry-prometheus` (Versionen aus der Stückliste);
nur im Aufbau: Prometheus 3.17.0, Grafana 13.4.1

**Storage**: keine Änderung

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt: V13 (Konfiguration, Überwachungsendpunkte nicht öffentlich), V11 (Vergleich
in gleicher Zeit), V14 und V16 (keine schutzwürdigen Daten in Messwerten und Logs, Übertragung an getrenntes System)

**Testing**:

- **JUnit:** `MonitoringSettingsTest` (Regeln der Einstellungen), `BankDirectoryUpdateTest`, `SecurityEventMetricsTest`
- **Integration:** `MetricsEndpointIT` mit echten Anschlüssen (Token, Trennung, Positivliste, Namen aus dem Vertrag, Markerwerte),
  `MonitoringDisabledIT` (Voreinstellung aus), `StructuredLogIT` (JSON-Zeile mit Korrelations-ID, keine Sitzungs-ID),
  `ReferenceUpdateIT`, `ModuleStructureTest`
- **Aufbau:** `deploy/monitoring/check.sh`: `promtool check config`, `check rules`, `test rules` und Abgleich, dass Dashboard
  und Regeln nur Messwerte des Vertrags nutzen; in der CI

**Target Platform**: wie 001

**Project Type**: Webanwendung; betroffen sind `monitoring` (neu), `audit`, `banking`, `reference`, `deploy`, `docs/operations`

**Performance Goals**: kein messbarer Einfluss; Abruf alle 15 s

**Constraints**: `mandate`, `organisation`, `contribution` und `openapi.yaml` bleiben unverändert (parallele Arbeit an #132, #163)

**Scale/Scope**: 1 Modul, 2 Abhängigkeiten, 3 eigene Zähler, 1 Dashboard, 0 Sammlungen, ADR 0032

## Threat Model

| # | Bedrohung | Anforderung | Maßnahme | Nachweis |
|---|-----------|-------------|----------|----------|
| T-M1 | Messwerte öffentlich abrufbar | FR-005, FR-006, FR-008 | eigener Anschluss, ohne Einstellung aus; gleicher Anschluss verhindert den Start | `MetricsEndpointIT`, `MonitoringDisabledIT`, `MonitoringSettingsTest` |
| T-M2 | Zugriff aus dem internen Netz | FR-007 | Token mit mindestens 32 Zeichen, Vergleich in gleicher Zeit, 401 ohne Angaben | `MetricsEndpointIT` |
| T-M3 | Actuator öffnet weitere Endpunkte (Umgebung, Speicherabzug) | FR-009 | nur `prometheus` freigegeben | `MetricsEndpointIT`, `HttpSurfaceIT` |
| T-M4 | Personenbezogene Daten in Messwerten | FR-004 | Positivliste; nur Aufzählungen als eigene Bezeichnungen; Adressmuster statt Pfad | `MetricsEndpointIT` mit Markerwerten |
| T-M5 | Angreifer erzeugt beliebig viele Messreihen | FR-004, Edge Cases | unbekannte Pfade sammeln sich in `UNKNOWN` | `MetricsEndpointIT` |
| T-M6 | Token im Log oder Repository | FR-007, FR-008 | nur aus der Umgebung; `toString` ohne Wert; Fehlertext ohne Wert | `MonitoringSettingsTest`, gitleaks |
| T-M7 | Log-Empfänger fällt aus und hält VERA an | FR-015 | `mode: non-blocking`, keine Prüfung beim Start | Probe gegen einen Empfänger, quickstart |
| T-M8 | Log verrät in Splunk, wer was getan hat, oder bleibt zu lange dort | FR-016, FR-017 | keine Konto-ID im Log (Entscheidung von Jochen); eigener Index, 90 Tage, Tages-Buckets | `StructuredLogIT`, `TrustedPersonDetailsIT`, `indexes.conf` |
| T-M9 | Grafana oder Prometheus offen im Netz | FR-012 | nur `127.0.0.1`, Grafana mit Kennwort aus der Umgebung, keine Anmeldung ohne Konto | Compose-Datei |
| T-M10 | Log in Loki offen im Netz oder Sammler mit Zugriff auf Docker | FR-019 | Loki ohne Anschluss nach außen, Lesen nur über Grafana; Alloy ohne Docker-Socket, ohne root, Empfang nur auf `127.0.0.1` | Compose-Datei, Probe R13 |
| T-M11 | Log oder Token wird auf dem Weg zu Splunk mitgelesen | FR-015 | Adresse immer `https`, Zertifikat immer geprüft, Token aus der Umgebung und nur für den Index `vera` | `deploy/monitoring/splunk/compose.yaml`, Betriebsdoku |
| T-M12 | Alarmtexte tragen Daten nach außen | FR-011 | nur feste Bezeichnungen und der Name der Instanz | `alerts.yaml`, Betriebsdoku |

**Restrisiko**: Bei Ausfall des Empfängers gehen Logzeilen verloren, sobald der Puffer voll ist. Sicherheitsereignisse bleiben in der
Datenbank.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | T-M1 bis T-M12; aus als Voreinstellung; Token zusätzlich zum Netz | ✅ | ✅ |
| II Eingabeprüfung | einzige Eingabe ist das Token im Kopf; Einstellungen beim Start geprüft | ✅ | ✅ |
| III Modulith | eigenes Modul `monitoring`, abhängig nur von `shared`; andere Module kennen es nicht | ✅ | ✅ |
| IV Lesbarkeit | kleine Klassen, Namen der Messwerte als Konstanten | ✅ | ✅ |
| V Dokumentation | ADR 0032, README `monitoring`, `audit`, `banking`, `reference`, `docs/operations/monitoring.md`, Inventar, Freigabeliste, Release-Hinweise | ✅ | ✅ |
| VI Test-First | Einstellungen, Endpunkt und Zähler zuerst als Tests; Alarmregeln mit `promtool` | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Sicherheit, Regeln; keine Oberfläche, daher kein E2E | ✅ | ✅ |
| VIII Einfachheit | Bordmittel von Spring Boot; zwei begründete Abhängigkeiten; kein Tracing, kein Alertmanager | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
backend/src/main/java/de/vera/next/monitoring/
├── package-info.java, README.md
└── internal/{MonitoringSettings,MetricsAccessConfiguration,DownloadCounters}.java
backend/src/main/java/de/vera/next/audit/internal/{MongoSecurityEventLog,SecurityEventMetrics}.java
backend/src/main/java/de/vera/next/banking/internal/download/BankDirectoryUpdate.java
backend/src/main/java/de/vera/next/reference/internal/ReferenceUpdate.java
backend/src/main/java/de/vera/next/shared/DownloadMonitor.java
backend/src/main/resources/application.yaml
deploy/monitoring/
├── compose.yaml, check.sh
├── loki/loki.yaml, alloy/config.alloy
├── prometheus/{prometheus.yaml,alerts.yaml,alerts.test.yaml}
├── grafana/{datasource.yaml,dashboards.yaml,vera-next.json}
└── splunk/{compose.yaml,indexes.conf,props.conf}
docs/adr/0032-monitoring.md, docs/operations/monitoring.md
.github/workflows/ci.yml, .github/dependabot.yml
```

**Structure Decision**: Der Zugang bekommt ein eigenes Modul, weil er mit Anmeldung und Benutzern (`identity`) nichts teilt.
`DownloadMonitor` liegt als Schnittstelle in `shared`, damit `banking` und `reference` weder `monitoring` noch einander kennen.

## Complexity Tracking

Keine Abweichungen von der Constitution.

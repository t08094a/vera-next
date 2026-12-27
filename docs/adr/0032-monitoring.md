# ADR 0032: Monitoring mit Prometheus, Grafana und Splunk

**Status**: Angenommen (2026-12-27, Jochen; Grundlage research R1 bis R12 in `specs/035-monitoring`, Issue #65).

## Kontext

Ausfälle, langsame Antworten und gescheiterte Aufgaben fallen heute erst beim Lesen des Logs auf. 001 FR-061 verlangt außerdem, das Log an
ein getrenntes System zu übertragen. Fest stehen dabei:

- Es gibt noch keine Grafana- oder Splunk-Instanz und keine Zielumgebung.
- Jeder Endpunkt verlangt Anmeldung und Berechtigung (Constitution I); Messwerte dürfen nicht öffentlich sein.
- Weder Messwerte noch Logs dürfen personenbezogene Daten enthalten (Issue #65).

## Entscheidung

- **Messwerte über Spring Boot Actuator und Micrometer** im Format von Prometheus. Eigene Zähler nur für Sicherheitsereignisse je Art und
  für die Ergebnisse der Abrufe.
- **Eigener Anschluss, ohne Einstellung aus, nur mit Token.** Fehlt das Token oder ist es der Anschluss der Anwendung, startet VERA nicht.
- **Positivliste der Messwerte**: Eine neue Version einer Bibliothek bringt keine Messwerte mit, über die niemand entschieden hat.
- **Alarme als Regeln für Prometheus**, mit Tests je Regel in der CI. Grafana zeigt sie nur an.
- **Prometheus und Grafana als zusätzliche Compose-Datei**; der normale Stack bleibt unverändert.
- **Splunk über den Log-Treiber von Docker**: VERA schreibt weiter nur auf die Standardausgabe und kennt weder Adresse noch Token.
- **Keine Konto-ID im Log.** Die Korrelations-ID führt zum Ereignis in der Datenbank.
- **90 Tage Aufbewahrung in Splunk**; Nachweis der Sicherheitsereignisse bleibt die Datenbank (2 Jahre).

## Neue Abhängigkeiten

| Paket | Zweck | Lizenz |
|---|---|---|
| `spring-boot-starter-actuator` | Messwerte und Endpunkt; Version mit Spring Boot | Apache-2.0 |
| `micrometer-registry-prometheus` | Textformat von Prometheus; Version mit Spring Boot | Apache-2.0 |

Nur im optionalen Aufbau, nicht im Image von VERA: Prometheus (Apache-2.0) und Grafana (AGPL-3.0, unverändert betrieben).

## Verworfene Alternativen

- **Messwerte auf dem Anschluss der Anwendung**, im Load Balancer gesperrt: Ein Fehler dort machte sie öffentlich.
- **Alarme in Grafana**: ohne laufende Instanz nicht prüfbar.
- **OpenTelemetry mit Collector**: ein Dienst mehr; Ablaufverfolgung über mehrere Dienste braucht VERA nicht.
- **Log-Versand aus VERA an Splunk**: Netzverbindung und Token in der Anwendung, Ausfall des Empfängers träfe VERA.
- **Konto-ID im Log behalten**: Ein Vorfall wäre allein in Splunk zuzuordnen, das Log aber personenbezogen.

## Folgen

- Zwei neue Einstellungen (`VERA_MONITORING_PORT`, `VERA_MONITORING_TOKEN`); ohne sie ändert sich nichts.
- Wer hinter einem Ereignis steht, lässt sich nur mit Zugriff auf die Datenbank klären. Ist die Datenbank verloren, fehlt auch dieser Bezug.
- Ist Splunk länger nicht erreichbar, gehen Logzeilen verloren.
- Offen bis zur Zielumgebung: Empfänger der Alarme (P-22) und der Nachweis mit einer echten Splunk-Instanz (P-03).

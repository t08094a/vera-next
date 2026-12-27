# Research: Monitoring

**Feature**: [spec.md](spec.md) · **Date**: 2026-12-27

Die Namen der Messwerte und die Bezeichnungen (Labels) wurden mit einem Probelauf gegen die Testdatenbank
ermittelt, nicht aus der Dokumentation übernommen.

## R1 – Messwerte mit Spring Boot Actuator und Micrometer

- **Decision**: `spring-boot-starter-actuator` und `micrometer-registry-prometheus`, Versionen aus der
  Spring-Boot-Stückliste.
- **Rationale**: Misst Anfragen, geplante Aufgaben (`@Scheduled`), MongoDB-Treiber, Log und JVM ohne eigenen Code. Die
  Module `mandate`, `organisation` und `contribution` bleiben unberührt. Apache-2.0, gepflegt mit Spring Boot; eine neue
  Abhängigkeit in der Laufzeit außerhalb von Spring ist nur der Prometheus-Client.
- **Alternatives considered**: eigener Endpunkt mit eigenen Zählern (viel Code, keine Treiberwerte); OpenTelemetry mit
  Collector (Senden nach außen, ein Dienst mehr, Tracing wird nicht gebraucht); JMX (kein Zugriff durch Prometheus).

## R2 – Eigener Anschluss, standardmäßig aus

- **Decision**: `management.server.port=${VERA_MONITORING_PORT:-1}`. `-1` schaltet den Webzugang von Actuator ab.
  Freigegeben ist nur `prometheus`.
- **Rationale**: Die Plattform veröffentlicht nur 8080. Ein eigener Port ist im Netz trennbar und antwortet auf 8080 nie.
- **Alternatives considered**: Pfad auf 8080 mit Regel im Load Balancer (ein Fehler dort macht die Messwerte öffentlich);
  nur `127.0.0.1` (Prometheus läuft in einem anderen Container).

## R3 – Token zusätzlich zum Anschluss

- **Decision**: `Authorization: Bearer <VERA_MONITORING_TOKEN>`, mindestens 32 Zeichen, Vergleich der SHA-256-Werte mit
  `MessageDigest.isEqual`. Eigene Filterkette nur für Actuator-Endpunkte, ohne Sitzung. Alles andere an diesem Anschluss
  fällt auf die bestehende Kette von `identity` und wird verweigert.
- **Rationale**: Constitution I verlangt Anmeldung und Berechtigung an jedem Endpunkt; das Netz allein reicht nicht.
  Prometheus kann das Token aus einer Datei lesen (`authorization.credentials_file`).
- **Alternatives considered**: Basic Auth (Benutzername ohne Nutzen); mTLS (stärker, aber Zertifikate für einen internen
  Abruf; später möglich).

## R4 – Falsche Einstellung verhindert den Start

- **Decision**: Prüfung beim Start im Modul `monitoring`: Anschluss an → Token Pflicht; gleicher Anschluss wie die
  Anwendung → kein Start. Gilt in allen Profilen.
- **Rationale**: Wie `StartupSafetyChecks`: unsicher eingestellt heißt nicht gestartet.

## R5 – Positivliste der Messwerte

- **Decision**: `management.metrics.enable.all=false`, danach einzeln `http.server.requests`, `tasks.scheduled`,
  `mongodb.driver`, `logback`, `jvm`, `process`, `system`, `vera`. Beobachtungen von Spring Security sind aus
  (`management.observations.enable.spring.security=false`).
- **Rationale**: Ohne Positivliste kamen im Probelauf rund 40 Messreihen zu den Filtern von Spring Security dazu; eine neue
  Bibliotheksversion könnte unbemerkt neue Bezeichnungen einführen.
- **Befund**: `http.server.requests` nennt nur das Adressmuster (`/api/mandates/{mandateId}`), unbekannte Pfade erscheinen
  als `UNKNOWN`. MongoDB nennt Sammlung und Befehl, nie den Filter.

## R6 – Antwortzeiten als Stufen

- **Decision**: feste Stufen (50 ms bis 10 s) für `http.server.requests`, Berechnung von Median und 95 % in Prometheus.
- **Rationale**: Wenige Messreihen, über mehrere Instanzen zusammenrechenbar.
- **Alternatives considered**: vollständiges Histogramm (rund 70 Stufen je Adresse); Perzentile in VERA (nicht über Instanzen
  zusammenrechenbar).

## R7 – Sicherheitsereignisse zählen

- **Decision**: `vera.security.events` mit Bezeichnung `type` (Aufzählung `SecurityEventType`), gezählt in
  `MongoSecurityEventLog` an derselben Stelle wie die Logzeile, also nach dem Commit. Alle Arten werden beim Start mit 0
  angelegt. `vera.security.events.unrecorded` zählt Ereignisse, die nicht gespeichert werden konnten.
- **Rationale**: Eine Stelle für alle Anmeldungen, Fehlversuche, Angriffe und Ablehnungen. Ein Zähler, der erst mit dem ersten
  Ereignis entsteht, zeigt in Prometheus keinen Zuwachs für dieses erste Ereignis.
- **Alternatives considered**: Zählen in `identity` (nur Anmeldungen, zweite Stelle); Messwerte aus der Datenbank (Last).

## R8 – Ergebnisse der Abrufe

- **Decision**: `vera.downloads` mit `source` (`bank_directory`, `reference_yields`, `reference_prices`) und `outcome`
  (`adopted`, `unchanged`, `rejected`, `unreachable`, `failed`, `not_configured`). `BankDirectoryUpdate` und `ReferenceUpdate` melden
  das Ergebnis über die Schnittstelle `DownloadMonitor` in `shared`; gezählt wird im Modul `monitoring`.
- **Rationale**: Beide fangen Fehler ab, damit die Fassung im Gebrauch bleibt. `tasks.scheduled.execution` meldet deshalb
  immer Erfolg.
- **Alternatives considered**: nur `…_REJECTED` aus R7 (nicht erreichbar bliebe unsichtbar).

## R9 – Alarme als Prometheus-Regeln

- **Decision**: `deploy/monitoring/prometheus/alerts.yaml`, geprüft mit `promtool test rules` (auslösender und ruhiger Verlauf
  je Regel). Grafana zeigt sie im Dashboard an.
- **Rationale**: Prüfbar ohne laufende Dienste, unabhängig von Grafana. Schwellen stehen in der Datei, nicht im Programm
  (FR-013).
- **Alternatives considered**: Alarme in Grafana (keine Tests ohne laufende Instanz).
- **Offen für den Betrieb**: Der Empfänger. Anschluss eines Alertmanagers steht in der Doku.

## R10 – Aufbau mit eigener Compose-Datei

- **Decision**: `deploy/monitoring/compose.yaml`, mit `-f compose.yaml -f deploy/monitoring/compose.yaml` dazugenommen.
  Prometheus 3.17.0 und Grafana 13.4.1 mit Digest; Ports nur auf `127.0.0.1`; Token und Kennwort für Grafana aus `.env`.
- **Rationale**: `compose.yaml` und die CI bleiben unverändert; ohne die zweite Datei ändert sich nichts.
- **Alternatives considered**: Profil in `compose.yaml` (Pflichtvariablen gälten auch ohne Monitoring).

## R11 – Weiterleitung an Splunk

- **Decision**: Log-Treiber `splunk` von Docker (HTTP Event Collector), `splunk-format: raw` mit leerem `tag`,
  `mode: non-blocking`, `splunk-verify-connection: false`; dazu `props.conf` und `indexes.conf` für die Splunk-Seite.
- **Rationale**: Kein weiterer Dienst, VERA schreibt weiter nur auf die Standardausgabe (001 FR-061). `raw` ohne `tag`
  überträgt die JSON-Zeile unverändert. `non-blocking` und die abgeschaltete Prüfung erfüllen FR-015.
- **Alternatives considered**: Universal Forwarder (Dienst und Logdateien auf dem Server); Appender in VERA (Netzverbindung
  und Token in der Anwendung). Für Kubernetes ist der Collector von Splunk (OpenTelemetry) der übliche Weg; die Doku nennt ihn.
- **Quelle**: Docker, „Splunk logging driver“.
- **Probe (2026-12-27)** gegen einen nachgestellten Empfänger mit TLS und eigenem Zertifikat, keine echte Splunk-Instanz: Die Zeile
  eines Fehlversuchs kam mit derselben Korrelations-ID an wie in der Antwort, als unveränderte JSON-Zeile mit Token, Index, Quelle
  und Quelltyp. Ohne Empfänger startete VERA und antwortete nach 0,1 s mit 200. Eine Zeile mit 40 000 Zeichen kam in drei
  Teilen zu höchstens 16 384 an; deshalb begrenzt `application.yaml` Stacktraces auf 8 000 Zeichen (`StructuredLogIT`).

## R12 – Aufbewahrung in Splunk

- **Decision**: eigener Index `vera` mit `frozenTimePeriodInSecs = 7776000` und `maxHotSpanSecs = 86400`, ohne Archiv.
- **Rationale**: Splunk löscht einen Bucket erst, wenn sein neuester Eintrag alt genug ist. Tages-Buckets begrenzen den Verzug
  auf einen Tag; ohne sie bliebe ein Eintrag deutlich länger.
- **Quelle**: Splunk, `indexes.conf` (10.4).

## R13 – Log im Dashboard mit Loki

- **Decision**: Loki (eine Instanz, Dateien in einem Volume, 90 Tage) und Alloy als Sammler im optionalen Aufbau. Docker sendet das Log
  mit dem Treiber `syslog` über UDP an Alloy auf `127.0.0.1`. Der Aufbau stellt VERA auf JSON um wie im Produktivbetrieb.
- **Rationale**: Alloy braucht so keinen Zugriff auf Docker; mit dem Docker-Socket könnte es alle Container steuern und deren Geheimnisse
  lesen. Mit UDP startet VERA auch ohne Empfänger. Nur die Stufe wird Label, die Korrelations-ID bleibt im Inhalt, sonst entstünde je
  Anfrage ein eigener Datenstrom. Loki hat keine Anmeldung und deshalb keinen Anschluss nach außen; gelesen wird über Grafana.
- **Grenze**: Docker kennt je Container nur einen Log-Treiber. Kommt die Vorlage für Splunk dazu, geht das Log nur an Splunk. Beides
  zugleich braucht einen Verteiler; das entscheidet sich mit der Zielumgebung.
- **Alternatives considered**: Promtail (von Grafana durch Alloy abgelöst); Treiber-Plugin von Loki (Installation von Hand auf jedem
  Rechner); Alloy mit Docker-Socket (siehe oben); Versand aus VERA (Netzverbindung in der Anwendung).
- **Probe (2026-12-27)** mit laufendem VERA: Fehlversuche standen im Dashboard, die Suche nach einer Korrelations-ID fand genau ihre
  Zeile. Ohne Alloy startete VERA neu und antwortete nach 0,1 s mit 200. `docker compose logs app` zeigt das Log weiter.
- **Quelle**: Grafana, „loki.source.syslog“ und Konfiguration von Loki 3.7; Docker, „Syslog logging driver“.

# Monitoring: Messwerte, Dashboard, Alarme, Loki und Splunk

**Gilt für**: Überwachung einer VERA-Instanz (035, ADR 0032) · **Dateien**: `deploy/monitoring`

VERA stellt Messwerte für Prometheus bereit und schreibt sein Log als JSON auf die Standardausgabe. Beides ist getrennt:
Messwerte zeigen, **dass** etwas nicht stimmt, das Log zeigt, **was** passiert ist.

| Frage | Ort |
|---|---|
| Läuft VERA, und wie schnell? Gelingen Anmeldungen und Aufgaben? | Grafana, Dashboard „VERA next“ |
| Was geschah bei der Anfrage mit dieser Korrelations-ID? | Grafana, Bereich „Log“ (lokaler Aufbau), oder Splunk |
| Wer war es? | nur in der Datenbank, `security_events` |

## Lokal starten

1. Lokalen Stack einrichten (specs/001-mandatsverwaltung/quickstart.md).
2. Zwei Geheimnisse in `.env` ergänzen, jeweils mit einem eigenen Wert aus `openssl rand -hex 32`:

   ```bash
   VERA_MONITORING_TOKEN=…
   GRAFANA_ADMIN_PASSWORD=…
   ```

3. Starten:

   ```bash
   docker compose -f compose.yaml -f deploy/monitoring/compose.yaml --profile app up --build -d
   ```

4. <http://127.0.0.1:3000> öffnen, als `admin` anmelden. Das Dashboard ist die Startseite. Prometheus steht unter
   <http://127.0.0.1:9090>, die Alarme dort unter „Alerts“.

Grafana und Prometheus sind nur auf dem eigenen Rechner erreichbar. Sind die Ports belegt: `GRAFANA_PORT`,
`PROMETHEUS_PORT`, `LOKI_SYSLOG_PORT`.
Grafana übernimmt `GRAFANA_ADMIN_PASSWORD` nur beim ersten Start; später ändert man es in Grafana.

Prometheus hebt Messwerte 90 Tage auf. Sie enthalten keine personenbezogenen Daten.

## Log im Dashboard

Der Aufbau sammelt das Log von VERA in Loki. Im Dashboard ganz unten steht der Bereich „Log“; oben filtern „Log: Stufe“ und
„Log: Korrelations-ID“. Eigene Suchen gehen in Grafana unter „Explore“ mit der Datenquelle „VERA Loki“:

```logql
{service_name="vera-next"} | json | correlationId="UVvBsSRwAHrv56vakyn53Q"
{service_name="vera-next", level="ERROR"}
```

- **Weg**: Docker sendet jede Zeile an Alloy auf dem eigenen Rechner, Alloy schreibt sie nach Loki. Beide haben keinen Zugriff auf Docker.
  Läuft Alloy nicht, arbeitet VERA weiter; die Zeilen dieser Zeit fehlen in Loki. `docker compose logs app` zeigt sie weiter.
- **Zugang**: Loki hat keine Anmeldung und deshalb keinen Anschluss nach außen. Gelesen wird nur über Grafana; Konten dort nur für
  Personen, die VERA betreiben.
- **Aufbewahrung**: 90 Tage wie in Splunk (`retention_period` in `deploy/monitoring/loki/loki.yaml`).
- Mit diesem Aufbau schreibt VERA auch lokal JSON statt lesbarem Text.
- **Loki oder Splunk**: Docker kennt je Container nur ein Ziel. Kommt `splunk/compose.yaml` dazu, geht das Log an Splunk und nicht mehr an
  Loki.

## Messwerte einer Instanz freigeben

| Einstellung | Standard | Regel |
|---|---|---|
| `VERA_MONITORING_PORT` | aus | eigener Anschluss, nie der Anschluss der Anwendung |
| `VERA_MONITORING_TOKEN` | – | Pflicht, sobald der Anschluss gesetzt ist: mindestens 32 druckbare ASCII-Zeichen ohne Leerzeichen; aus dem Secret-Dienst |

- Ist eine Regel verletzt, startet VERA nicht und nennt den Grund.
- **Den Anschluss nie veröffentlichen**: nicht im Load Balancer, nicht unter `ports`. Er bleibt im internen Netz, erreichbar nur für
  Prometheus. Das Token ist die zweite Hürde, nicht der Ersatz dafür.
- **Verschlüsselung**: Der Anschluss spricht HTTP. Verläuft der Abruf nicht allein im internen Netz des Betriebs, gehört TLS davor,
  zum Beispiel über das Service-Mesh der Plattform.
- Abruf: `GET /actuator/prometheus` mit `Authorization: Bearer <Token>`. Alles andere wird abgewiesen.
- **Token wechseln**: neuen Wert setzen, VERA neu starten, denselben Wert bei Prometheus hinterlegen (`credentials_file`, wird ohne
  Neustart gelesen; im mitgelieferten Aufbau beide Container neu erzeugen). Nach einem Verdacht sofort.
- Die Regeln erwarten in Prometheus den Namen `job_name: vera-next`. Bei mehreren Instanzen jede einzeln als Ziel eintragen, nicht den
  Load Balancer.

Welche Messwerte es gibt, legt die Positivliste in `application.yaml` fest (`management.metrics.enable`). Namen und Bezeichnungen, auf
die sich Dashboard und Alarme verlassen: specs/035-monitoring/contracts/metrics.md. Messwerte nennen nie Benutzer, Quelladressen,
Mandate, tatsächliche Pfade oder Eingaben.

Löschlauf und Wartungswerkzeug sind kurze Prozesse ohne Anschluss. Bleibt der Löschlauf aus, meldet das die Webanwendung
(`VeraLoeschlaufAusgeblieben`). Bricht er ab, steht `RETENTION_RUN_FAILED` im Log und in der Datenbank.

## Alarme

Die Regeln stehen in `deploy/monitoring/prometheus/alerts.yaml`. Schwellen dort ändern, danach `deploy/monitoring/check.sh`
ausführen und Prometheus neu starten. Zähler beginnen nach einem Neustart von VERA bei 0; die Regeln rechnen deshalb mit Zuwächsen.

`critical` heißt sofort handeln, `warning` am selben Arbeitstag.

### VeraNichtErreichbar

Seit 5 Minuten antwortet keine Instanz auf den Abruf der Messwerte (`critical`).

1. VERA im Browser öffnen. Antwortet es, liegt es am Abruf: Token, Anschluss oder Netz prüfen (Prometheus, „Target health“).
2. Sonst Zustand und letzte Logzeilen des Containers ansehen. Eine unsichere Einstellung verhindert den Start und steht im Log.
3. Datenbank erreichbar? Ohne sie startet VERA nicht.

### VeraServerfehler

Mehr als 5 % der Anfragen enden mit einem Serverfehler, mindestens 5 in 10 Minuten (`critical`).

1. Im Dashboard unter „MongoDB“ nachsehen, ob Befehle scheitern.
2. Im Log nach `log.level` `ERROR` suchen, dann mit der `correlationId` alle Zeilen der Anfrage.
3. Begann es mit einer neuen Version: vorherige Version einspielen.

### VeraLangsameAntworten

5 % der Anfragen dauern länger als 2 Sekunden (001 SC-004), bei mindestens 20 Anfragen in 10 Minuten (`warning`).

1. „Langsamste Adressen“ im Dashboard zeigt, ob es eine Funktion oder alles betrifft.
2. Bei allen Adressen: Dauer der Datenbankbefehle, Prozessor und Speicher ansehen.

### VeraVieleFehlversuche

Mindestens 30 gescheiterte, gebremste oder an gesperrten Konten abgewiesene Anmeldungen in 15 Minuten (`warning`).

1. In `security_events` nach `LOGIN_FAILED`, `LOGIN_THROTTLED` und `LOGIN_REFUSED_LOCKED` prüfen: ein Konto oder viele, eine
   Quelladresse oder viele?
2. Viele Konten oder Adressen deuten auf einen Angriff: Quelladressen an der Plattform sperren (P-01), betroffene Konten beobachten.

### VeraAngriffEinladungscodes

VERA hat in einer Stunde 10.000 falsche oder gebremste Code-Eingaben abgewiesen (002 FR-022, `critical`).

Meldepflichtig: Geschäftsführer nach dem Verfahren zur Protokollauswertung informieren (P-17). Quelladressen an der Plattform sperren.

### VeraEreignisNichtGespeichert

Die Datenbank hat ein Sicherheitsereignis nicht angenommen (`critical`). Der Nachweis hat eine Lücke.

1. Im Log `security_event_not_recorded` suchen: Art, Korrelations-ID und Ursache.
2. Datenbank und Rechte der Rolle `veraApp` auf `security_events` prüfen (deploy/mongodb/README.md).
3. Zeitraum und Art ins Betriebsbuch eintragen.

### VeraLoeschlaufAusgeblieben

Seit mehr als 36 Stunden ist kein Löschlauf gelungen (004 FR-009, `critical`).

Zeitplaner und Protokoll des Löschlaufs prüfen, dann den Lauf nachholen (`docs/operations/maintenance.md`).

### VeraArchivierungOhneErfolg

Die stündliche Archivierung ist seit 3 Stunden nicht gelungen (`warning`).

„Geplante Aufgaben“ im Dashboard zeigt, ob sie scheitert oder gar nicht läuft. Im Log zur fünften Minute der Stunde suchen. Nach der
Behebung holt der nächste Lauf alles nach.

### VeraBankverzeichnisOhneErfolg

Der tägliche Abruf bei der Bundesbank ist mindestens zweimal gescheitert, ohne Erfolg innerhalb von 3 Tagen (`warning`). VERA arbeitet
mit der letzten Fassung weiter.

1. Im Log `Bank directory download` suchen. `UNREACHABLE`: ausgehende Verbindung zu `www.bundesbank.de` prüfen.
2. Andere Gründe heißen, dass sich Seite oder Datei geändert hat: VERA muss angepasst werden. Die Fassung im Gebrauch gilt bis zu ihrem
   Ablauf.

### VeraReferenzwerteAbgelehnt

Neue Erträge oder Preise haben die Prüfung nicht bestanden (014, `warning`). Die bisherigen Werte gelten weiter.

Grund auf der Seite „Prüfgrenzen“ der Verwaltung ansehen. Hat die Quelle ihr Format geändert, muss VERA angepasst werden.

### VeraDatenbankfehler

In 10 Minuten scheiterten mindestens 10 Befehle oder Verbindungen, oder Anfragen warten seit 5 Minuten auf eine Verbindung
(`critical`).

1. Zustand des MongoDB-Clusters prüfen: Wahl eines neuen Primärknotens, Wartung, Auslastung.
2. Zertifikat des Datenbankbenutzers abgelaufen? Rechte nach einem Update nachgezogen?

### VeraFehlerImLog

VERA hat in den letzten 15 Minuten mindestens eine Fehlerzeile geschrieben (`warning`).

Nach `log.level` `ERROR` suchen. Jede Fehlerzeile verdient eine Erklärung; bekannte, harmlose Zeilen sind ein Fehler in VERA und gehören
in ein Issue.

### VeraSpeicherKnapp

Eine Instanz nutzt seit 15 Minuten mehr als 90 % ihres Heaps (`warning`).

Instanz neu starten, bevor sie sich selbst beendet. Wiederholt es sich: Speicher des Containers erhöhen und die Ursache suchen.

## Empfänger der Alarme

**Noch nicht eingerichtet** (Entscheidung von Jochen, 2026-12-27): Bis es eine Zielumgebung gibt, stehen Alarme nur im Dashboard und in
Prometheus. Niemand wird benachrichtigt. Freigabepunkt P-22.

Anschluss, sobald die Zielumgebung steht:

1. Alertmanager bereitstellen (oder den Dienst der Plattform) und dort den Empfänger eintragen, zum Beispiel ein Postfach.
2. In `prometheus.yaml` ergänzen:

   ```yaml
   alerting:
     alertmanagers:
       - static_configs:
           - targets: ["alertmanager:9093"]
   ```

3. Mit einem echten Ausfall prüfen: VERA in der Testumgebung stoppen, nach 5 Minuten muss die Meldung ankommen.
4. Prometheus selbst von außen überwachen. Fällt es mit VERA zusammen aus, meldet sich sonst niemand.

Die Texte der Alarme enthalten nur feste Bezeichnungen, `VeraSpeicherKnapp` auch den Namen der Instanz. Das ist ohne eigene Angabe ihre
interne Adresse. Soll sie das interne Netz nicht verlassen, in `prometheus.yaml` am Ziel das Label `instance` mit einem neutralen Namen
setzen.

## Log an Splunk weiterleiten

VERA schreibt im Produktivbetrieb je Eintrag eine JSON-Zeile (Elastic Common Schema). Docker sendet sie an den HTTP Event Collector (HEC)
von Splunk; VERA selbst kennt Splunk nicht.

### In Splunk

1. Index und Quelltyp aus `deploy/monitoring/splunk/indexes.conf` und `props.conf` übernehmen: `indexes.conf` auf den Indexern,
   `props.conf` auf dem Search Head. In Splunk Cloud den Index `vera` mit 90 Tagen in der Oberfläche anlegen.
2. HEC einschalten, nur mit TLS. Ein Token nur für VERA anlegen, das nur in den Index `vera` schreiben darf.
3. Leserechte auf den Index nur an Personen vergeben, die VERA betreiben.
4. Betreibt ein Dienstleister Splunk (auch Splunk Cloud): vorher Vertrag zur Auftragsverarbeitung und Ort der Verarbeitung klären.

### In VERA

`SPLUNK_HEC_HOST` (Name und Port, ohne `https://`) und `SPLUNK_HEC_TOKEN` in `.env` ergänzen, dann:

```bash
docker compose -f compose.yaml -f deploy/monitoring/splunk/compose.yaml --profile app up -d
```

- Die Verbindung ist immer verschlüsselt, das Zertifikat wird immer geprüft. Bei einer eigenen Zertifizierungsstelle
  `splunk-capath` mit dem Pfad ihres Zertifikats auf dem Docker-Rechner ergänzen. Die Prüfung nie abschalten.
- Ist Splunk nicht erreichbar, läuft VERA weiter. Docker puffert; ist der Puffer voll, gehen Zeilen verloren. Sicherheitsereignisse
  stehen weiter vollständig in der Datenbank.
- Docker teilt Zeilen ab 16 KB. VERA kürzt deshalb Stacktraces auf 8 000 Zeichen, die Ursache steht vorn (`application.yaml`).
- Das Token steht in der Konfiguration des Containers (`docker inspect`). Zugriff auf Docker haben deshalb nur Personen des Betriebs.
- Lokal schreibt VERA ohne `deploy/monitoring/compose.yaml` lesbaren Text statt JSON (`application-local.yaml`).
- Auf Kubernetes übernimmt der Collector von Splunk (OpenTelemetry) die Aufgabe von Docker; Index, Quelltyp und Aufbewahrung bleiben.

### Suchen

```spl
index=vera correlationId="UVvBsSRwAHrv56vakyn53Q"
index=vera "log.level"=ERROR
index=vera "log.logger"="vera.security" | stats count by event.type
```

Die Korrelations-ID steht in jeder Antwort (`X-Correlation-Id`) und in jeder Fehlermeldung von VERA.

### Aufbewahrung

- **90 Tage** (Entscheidung von Jochen, 2026-12-27). Splunk löscht ganze Tagesblöcke; ein Eintrag bleibt höchstens 91 Tage.
- `maxTotalDataSizeMB` begrenzt die Größe des Index. Ist sie erreicht, löscht Splunk früher; den Wert der eigenen Instanz prüfen.
- Nachweis der Sicherheitsereignisse ist nicht Splunk, sondern `security_events` mit 731 Tagen (004 FR-013).

### Was nie im Log steht

Konto-ID, Benutzerkennung, Quelladresse, IBAN, Mandatsinhalte, Angaben der Vertrauenspersonen, Sitzungs-ID, Kennwörter, Codes und Tokens
(035 FR-017; `StructuredLogIT`, `MarkerValueLeakIT`, `TrustedPersonDetailsIT`). Die zufällige Mandats-ID steht nur in Zeilen über einen
technischen Fehler an diesem Mandat.

Wer hinter einem Ereignis steht, zeigt die Datenbank über die Korrelations-ID:

```js
db.security_events.find({ correlationId: "UVvBsSRwAHrv56vakyn53Q" })
```

## Prüfen

- `deploy/monitoring/check.sh`: Konfiguration (auch von Loki und Alloy), Regeln und ihre Tests; Dashboard und Regeln nutzen nur
  vereinbarte Messwerte. Läuft in der CI, bei Pull Requests nur nach Änderungen am Monitoring (Abruflimit von Docker Hub).
- `MetricsEndpointIT`: VERA liefert diese Messwerte, nur mit Token und ohne Markerwerte.
- Durchlauf von Hand: specs/035-monitoring/quickstart.md.

# Quickstart: Monitoring prüfen

Voraussetzung: lokaler Stack nach 001 quickstart.md. Einrichtung im Einzelnen: `docs/operations/monitoring.md`.

1. In `.env` ergänzen (Werte erzeugen mit `openssl rand -hex 32`): `VERA_MONITORING_TOKEN`, `GRAFANA_ADMIN_PASSWORD`.
2. `docker compose -f compose.yaml -f deploy/monitoring/compose.yaml --profile app up --build -d`
3. `http://127.0.0.1:3000` öffnen, anmelden (`admin`), Dashboard „VERA next“: jede Kachel zeigt Werte (US1).
4. Falsch anmelden: „Fehlversuche“ steigt innerhalb einer Minute.
5. `curl -i http://127.0.0.1:8080/actuator/prometheus` → abgewiesen (US2).
6. `docker compose stop app`: Nach 5 Minuten steht `VeraNichtErreichbar` auf „Firing“ (US3).
7. Regeln prüfen: `deploy/monitoring/check.sh`.
8. Splunk (US4): `deploy/monitoring/splunk/compose.yaml` mit `SPLUNK_HEC_HOST` und `SPLUNK_HEC_TOKEN` dazunehmen, eine Anfrage
   stellen, `X-Correlation-Id` aus der Antwort in Splunk suchen.
9. Log (US5): Falsch anmelden, `X-Correlation-Id` der Antwort im Dashboard oben eingeben: Der Bereich „Log“ zeigt nur diese Zeile.

Automatisch: `./gradlew -p backend check`, `deploy/monitoring/check.sh`.

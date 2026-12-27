# Modul `monitoring`

Messwerte für den Betrieb (Feature 035; ADR 0032; docs/operations/monitoring.md).

**Nutzt**: `shared`. Kein anderes Modul.

**Veröffentlicht**: nichts. Setzt `shared.DownloadMonitor` um, über das `banking` und `reference` das Ergebnis ihrer Abrufe melden.

**Endpunkt**: `GET /actuator/prometheus` am eigenen Anschluss `VERA_MONITORING_PORT` mit `Authorization: Bearer`
`VERA_MONITORING_TOKEN`; ohne Einstellung aus. Vertrag: specs/035-monitoring/contracts/metrics.md.

**Regeln**

- `MonitoringSettings` verhindert den Start bei fehlendem oder kurzem Token und beim Anschluss der Anwendung.
- `MetricsAccessConfiguration` prüft nur das Token; Sitzungen und Rollen öffnen die Messwerte nie. Der
  CSRF-Schutz bleibt an und gibt kein Token aus: Jede schreibende Anfrage endet mit 401, ohne Sitzung oder Cookie. Alles andere am Anschluss verweigert die
  Filterkette von `identity`.
- Messwerte tragen nur Zahlen und feste Bezeichnungen. Neue Messwerte brauchen einen Eintrag in der Positivliste
  (`management.metrics.enable` in `application.yaml`) und im Vertrag.
- Zähler legen alle Bezeichnungen beim Start mit 0 an, sonst fehlt der erste Zuwachs in Prometheus.

**Tests**: `MonitoringSettingsTest`, `DownloadCountersTest`, `MetricsEndpointIT`, `MonitoringDisabledIT`, `HttpSurfaceIT`. Dashboard und Alarme:
`deploy/monitoring/check.sh`.

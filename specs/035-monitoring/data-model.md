# Data Model: Monitoring

Keine Sammlung, kein Index und keine Datenbankrolle ändern sich. Messwerte stehen nur im Speicher der Anwendung.

## Eigene Messwerte

| Name (Prometheus) | Art | Bezeichnungen | Werte |
|---|---|---|---|
| `vera_security_events_total` | Zähler | `type` | jede Konstante aus `SecurityEventType`; ab Start mit 0 vorhanden |
| `vera_security_events_unrecorded_total` | Zähler | – | nicht gespeicherte Ereignisse |
| `vera_downloads_total` | Zähler | `source`, `outcome` | Quellen und Ergebnisse nach research R8; ab Start mit 0 vorhanden |

## Einstellungen

| Einstellung | Umgebung | Standard | Regel |
|---|---|---|---|
| `management.server.port` | `VERA_MONITORING_PORT` | `-1` (aus) | nie der Anschluss der Anwendung |
| `vera.monitoring.token` | `VERA_MONITORING_TOKEN` | leer | Pflicht bei eingeschaltetem Anschluss; mindestens 32 Zeichen; druckbares ASCII ohne Leerzeichen |

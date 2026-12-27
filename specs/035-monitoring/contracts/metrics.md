# Contract: Endpunkt der Messwerte

`GET http://<intern>:<VERA_MONITORING_PORT>/actuator/prometheus`

| Fall | Antwort |
|---|---|
| `Authorization: Bearer <Token>` richtig | 200, Textformat von Prometheus |
| Token fehlt, falsch, anderes Verfahren | 401, `WWW-Authenticate: Bearer`, leerer Rumpf |
| schreibende Anfrage (z. B. `POST`), auch mit richtigem Token | 401, leerer Rumpf, weder Sitzung noch Cookie |
| jeder andere Pfad an diesem Anschluss | 401, 403 oder 404, kein Inhalt |
| derselbe Pfad am Anschluss der Anwendung | wie jeder unbekannte Pfad: 401 oder 403 |

Der Endpunkt gehört nicht zu `openapi.yaml`: Er ist keine Schnittstelle für die Oberfläche.

## Genutzte Messwerte

Dashboard und Alarme verlassen sich auf diese Namen und Bezeichnungen; `MetricsEndpointIT` prüft sie.

| Messwert | Bezeichnungen |
|---|---|
| `http_server_requests_seconds_bucket`, `http_server_requests_seconds_count` | `uri` (Muster), `method`, `status`, `outcome` |
| `tasks_scheduled_execution_seconds_count` | `code_namespace` (Klasse), `code_function`, `outcome` |
| `mongodb_driver_commands_seconds_count`, `mongodb_driver_commands_seconds_sum` | `collection`, `command`, `status` |
| `mongodb_driver_pool_size`, `mongodb_driver_pool_checkedout`, `mongodb_driver_pool_waitqueuesize`, `mongodb_driver_pool_checkoutfailed_total` | `server_address` |
| `logback_events_total` | `level` |
| `jvm_memory_used_bytes`, `jvm_memory_max_bytes` | `area`, `id` |
| `jvm_threads_live_threads`, `process_cpu_usage` | – |
| `vera_security_events_total` | `type` |
| `vera_security_events_unrecorded_total` | – |
| `vera_downloads_total` | `source`, `outcome` |

Bedeutung der eigenen Messwerte: [data-model.md](../data-model.md).

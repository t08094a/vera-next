# Contract: API (OpenAPI 1.49.0)

Maßgeblich ist `specs/001-mandatsverwaltung/contracts/openapi.yaml`. Beide Pfade verlangen `OFFICE_MANAGER` oder `OFFICE_CLERK` mit
beiden Faktoren; Antworten `no-store`. Fehler überall: 400 falsch geformt, 401, 403, 429 `USAGE_LIMIT_EXCEEDED`, 503 ohne Protokoll und
503 `RESTORE_IN_PROGRESS`.

| Anfrage | Operation | Antwort und eigene Fehler |
|---------|-----------|---------------------------|
| `POST /api/office/checks` mit `{ "code": "10001.2.0011…" }` | `checkCertificate` | `CertificateCheck`; 422 `code` `INVALID_FORMAT`; 409 `CHECK_NOT_POSSIBLE`, wenn sich die Version nicht lesen lässt |
| `POST /api/office/legacy-checks` mit `{ "totalSum": 417000, "positionCount": 12, "code": "…" }` | `checkLegacyCertificate` | `LegacyCertificateCheck`; 422 `totalSum`, `positionCount` `OUT_OF_RANGE`, `code` `INVALID_FORMAT`; 409 `LEGACY_CHECK_UNAVAILABLE` ohne Geheimnis |

`CertificateCheck`: `result` = `GENUINE` oder `NOT_GENUINE`; nur bei `GENUINE` `certificate` mit den Feldern von `CheckedCertificate`
ohne `mandateId`. `NOT_GENUINE` hat in jedem Fall denselben Rumpf. `LegacyCertificateCheck`: nur `result`.

Beide sind `POST`, damit Prüfdaten nie in einer Adresse stehen; sie ändern nichts.

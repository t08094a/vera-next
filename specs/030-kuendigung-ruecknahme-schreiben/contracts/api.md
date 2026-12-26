# Contract: Schnittstelle

Maßgeblich wird `specs/001-mandatsverwaltung/contracts/openapi.yaml` (nächste freie Version, research R12). Alle Pfade: nur Rolle Vertrauensperson, nur
eigene Mandate; fremd und unbekannt antworten gleich mit `404`. Während einer Wiederherstellung `503`.

## Geändert

### `POST /api/mandates/{mandateId}/termination/revocation`

Body `{ version, receivedOn }`, beide Pflicht. Ohne `receivedOn` keine Rücknahme (FR-001).

| Status | Code | Wann |
|---|---|---|
| 200 | – | Mandat ohne geltende Kündigung |
| 400 | `MALFORMED_REQUEST` | Termin nicht im Format `JJJJ-MM-TT` (Prüfung an der Grenze, wie bei der Kündigung) |
| 422 | `receivedOn: REQUIRED, FORMAT, DATE_RANGE, BEFORE_TERMINATION` | Termin fehlt, kein Kalendertag (31.2.), in der Zukunft, vor der Kündigung |
| 409 | `ARCHIVED`, `STALE_VERSION`, `NOT_TERMINATED` | wie bisher |
| 429 | `USAGE_LIMIT_EXCEEDED` | 20 Änderungen je Tag |

Ein Body mit unbekannten oder falsch getippten Feldern ergibt wie überall `400`.

### Schema `Mandate`

- `termination` zusätzlich: `number`, `letter` (`Letter` oder null).
- neu `pastTerminations`: Liste aus `number`, `kind`, `receivedOn`, `endsOn`, `letter`, `end` (`REVOKED`, `EXCLUDED`), `revokedOn`,
  `revocationLetter`.
- neu `revocationUndo`: null oder `{ archivesImmediately }`; gesetzt, wenn sich die letzte Rücknahme aufheben lässt (FR-008).
- neu `lettersAddable`: ob sich fehlende Schreiben ergänzen lassen (FR-013, FR-014).
- `Letter`: `mediaType`, `bytes`, `storedAt`, `removableUntil` (Zeitpunkt, nur bei nachgereichten Schreiben an archivierten
  Mandaten); keine Kennung und kein Dateiname.

## Neu

### `POST /api/mandates/{mandateId}/termination/error`

„Kündigung irrtümlich erfasst“. Body `{ version, confirmed: true }`. 200 Mandat; 409 `ARCHIVED`, `STALE_VERSION`,
`NOT_TERMINATED`; 429.

### `POST /api/mandates/{mandateId}/termination/revocation/error`

„Rücknahme irrtümlich erfasst“. Body `{ version, confirmed: true, archivesImmediately }`; `archivesImmediately` sagt, ob die
Nachfrage vor der sofortigen Archivierung gewarnt hat (Wert aus `revocationUndo`). 200 Mandat, gegebenenfalls archiviert; 409
`ARCHIVED`, `STALE_VERSION`, `NOT_REVOKED` (keine Rücknahme als letzter Vorgang oder erneut gekündigt), `WOULD_ARCHIVE` (das
Mandat würde archiviert, ohne dass davor gewarnt wurde, etwa bei einer Bestätigung kurz nach dem Jahreswechsel; nichts
geändert); 429.

### `/api/mandates/{mandateId}/terminations/{number}/letters/{kind}`

`number` 1 bis 9999, `kind` `termination` oder `revocation`.

| Methode | Anfrage | Antwort |
|---|---|---|
| `PUT ?version=&confirmed=` | Rohdaten `application/pdf`, `image/jpeg`, `image/png`, höchstens 10 MB; legt ab oder ersetzt | 200 Mandat |
| `DELETE ?version=` | – | 200 Mandat |
| `GET` | – | 200 Datei, `Content-Disposition: attachment`, `no-store` |

| Status | Code | Wann |
|---|---|---|
| 404 | – | Mandat, Kündigung oder (bei `GET`, `DELETE`) Schreiben nicht vorhanden oder fremd |
| 409 | `ARCHIVED` | archiviert und: Ersetzen, Ablegen nach dem 31.12. X+3, Entfernen eines nicht nachgereichten Schreibens oder nach 24 Stunden |
| 409 | `STALE_VERSION`, `LETTER_NOT_POSSIBLE` | veraltet; Ausschluss oder keine Rücknahme an dieser Kündigung |
| 413 | `PAYLOAD_TOO_LARGE` | über 10 MB; vor dem Lesen abgewiesen, ohne Ereignis und Zählung |
| 415 | – | anderer Medientyp; mit Ereignis, ohne Zählung |
| 422 | `letter: SIZE, FORMAT, UNREADABLE, DIMENSIONS, PAGES, PASSWORD, ACTIVE_CONTENT` | Inhalt abgewiesen |
| 422 | `confirmed: REQUIRED` | archiviert und nicht bestätigt |
| 429 | `USAGE_LIMIT_EXCEEDED` | über 100 je Tag bzw. 300 Lesezugriffe je 10 Minuten |

Dateiname beim Herunterladen: `Kuendigung-<Mandatsnummer>-<Eingang>.pdf|jpg` bzw. `Ruecknahme-…`.

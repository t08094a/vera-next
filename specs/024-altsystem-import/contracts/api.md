# API: Übernahme aus dem Altsystem (OpenAPI 1.27.0)

Alle Endpunkte verlangen eine vollständige Anmeldung; deny-by-default. Inhalte der Dateien
erscheinen nie in Fehlern, Logs oder Ereignissen.

## `GET /api/legacy-import/status`

Nur Rolle Vertrauensperson. `200 { "enabled": true|false }`. Ohne Einstellung oder Schlüssel
`false`.

## `POST /api/legacy-import/preview`

Nur Rolle Vertrauensperson. `multipart/form-data`, Teil `file` (`application/zip` oder `.vera`),
höchstens 25 MB, und optional Teil `assignments` (`application/json`, Liste `{ entryId,
mandateNumber }`) mit den eingegebenen Nummern für Dateien ohne gültige Nummer; die Vorschau prüft
sie dann wie Nummern aus der Datei (eigen offen, eigen abgeschlossen, fremd vergeben). Prüft
Einstellung, Briefkopf (021) und Angaben der Vertrauensperson (023) wie beim Anlegen.

| Antwort | Wann |
|---|---|
| `200 { "entries": [LegacyPreviewEntry], "skipped": ["vera.pref", …] }` | Vorschau; nichts gespeichert |
| `403 IMPORT_DISABLED` | Import aus |
| `409 SETTINGS_INCOMPLETE`, `TRUSTED_PERSON_INCOMPLETE` | wie beim Anlegen |
| `413` | Anfrage größer als 25 MB |
| `422 PACKAGE_REJECTED` mit Grund `TOO_MANY_ENTRIES`, `TOO_LARGE_UNPACKED`, `SUSPICIOUS_RATIO`, `NOT_A_ZIP`, `NO_VERA_FILES` | Paket abgelehnt, nichts gelesen |
| `429 USAGE_LIMIT_EXCEEDED` | mehr als 30 Importe in der Stunde |

## `POST /api/legacy-import`

Nur Rolle Vertrauensperson. `multipart/form-data`, Teile `file` (dieselbe Datei) und `decisions`
(`application/json`, Liste von `LegacyDecision`). Prüft alles erneut; jede Datei eine eigene
Transaktion.

| Antwort | Wann |
|---|---|
| `200 { "results": [{ "entryId", "outcome": "IMPORTED"|"REPLACED"|"SKIPPED"|"REJECTED", "mandateId"?, "errors"? }] }` | je Datei das Ergebnis |
| `422 VALIDATION_FAILED` | Entscheidung ohne passenden Eintrag, `REPLACE` unzulässig, `validFrom` fehlt oder ungültig, weder `mandateNumber` noch `newNumber` bei fehlender Nummer, beides zugleich |
| übrige wie `preview` | |

## `PUT /api/admin/organisation/legacy-import`

Nur Administratoren, erneute Anmeldung ≤ 5 min. Body `{ "enabled": bool, "version": n }`.
`200` mit Stand; `409 STALE_VERSION`; `409 KEY_MISSING` beim Einschalten ohne Schlüssel.
`GET /api/admin/organisation/legacy-import` liefert `{ enabled, keyConfigured, version,
lastChangedAt, lastChangedBy }`.

## Geändert

- `MandatePosition` und Vorschau der offenen Version: `importReview` (boolean).
- Verlaufsfeld `LEGACY_IMPORT`; Ereignistypen `LEGACY_IMPORT_PERFORMED`, `LEGACY_IMPORT_REJECTED`.

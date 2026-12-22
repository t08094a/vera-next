# API-Delta 021 (openapi.yaml 1.22.0 → 1.23.0)

| Methode und Pfad | Zweck | Antworten |
|---|---|---|
| `GET /api/mandates/{id}/versions/{number}/document` | gespeichertes PDF der abgeschlossenen Version (US1, US3) | 200 `application/pdf`, Anhang `Versicherungsschein-<Nummer>-V<n>.pdf`, `no-store`; 404; 429 |
| `GET /api/admin/organisation/letterhead` | Briefkopf und Texte mit Version (US4) | 200 `AdminLetterhead` |
| `PUT /api/admin/organisation/letterhead` | ändern; erneute Anmeldung, Version | 200; 403 `REAUTHENTICATION_REQUIRED`; 409 `STALE_VERSION`; 422 Feldfehler |

Geändert:

- `closeVersion` (020): zusätzlich `409 DOCUMENT_FAILED`, wenn das Dokument nicht erzeugt oder
  gespeichert werden kann oder größer als 5 MB wäre; nichts gespeichert, Version bleibt offen.
- `Mandate`: neu `letterheadIncomplete` (boolean, nur bei offener Version): Briefkopf noch nicht
  gepflegt (Webadresse, Geschäftsstelle oder Vorstand leer), für den Hinweis an der Versionsleiste.

- `SumLimits`/`AdminSumLimits`/`SumLimitsChange`: `tractorValueLimit` (Betrag als Text, fehlt in
  der Änderung: bleibt).
- `MachineType`: neu `COMBINE_HARVESTER`.
- Verlaufsfelder der Organisation: neu `LETTERHEAD`, `DOCUMENT_TEXTS`, `TRACTOR_VALUE_LIMIT`.
- Export (005): `maschinenart` neu `MAEHDRESCHER`.

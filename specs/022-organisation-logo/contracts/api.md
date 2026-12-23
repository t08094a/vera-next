# API-Delta 022 (openapi.yaml 1.24.0 → 1.25.0)

`{usage}` ist genau `program` oder `certificate`; andere Werte ergeben 404.

| Methode und Pfad | Zweck | Antworten |
|---|---|---|
| `GET /api/organisation/logo` | Programm-Logo, ohne Anmeldung (US2, FR-007) | 200 `image/png`/`image/svg+xml`, `inline`, `no-cache`, `ETag`, `nosniff`, CSP `sandbox`; 304; 404 ohne Logo |
| `GET /api/admin/organisation/logos` | beide Logos (Typ, Abmessungen, Größe, Prüfsumme, Version, letzte Änderung) und Höchstgröße mit Version | 200 `AdminLogos`; 403 |
| `GET /api/admin/organisation/logos/{usage}` | gespeichertes Bild für die Seite „Organisation“ | 200 Bild wie oben; 404 |
| `POST /api/admin/organisation/logos/{usage}/check` | ausgewählte Datei prüfen, nichts speichern (FR-001, FR-002 bis FR-006) | 200 `LogoCheck` (Typ, Breite, Höhe, Größe); 413 `PAYLOAD_TOO_LARGE` über 2 MB; 422 Feldfehler `logo`; 429 |
| `PUT /api/admin/organisation/logos/{usage}?version=n` | Datei prüfen und speichern | 200 `AdminLogos`; 403 `REAUTHENTICATION_REQUIRED`; 409 `STALE_VERSION`; 413; 422; 429 |
| `DELETE /api/admin/organisation/logos/{usage}?version=n` | Logo entfernen | 200 `AdminLogos`; 403 `REAUTHENTICATION_REQUIRED`; 409 `STALE_VERSION` |
| `PUT /api/admin/organisation/logo-settings` | Höchstgröße ändern (FR-008), Body `{maxBytes, version}` | 200 `AdminLogos`; 403; 409; 422 `maxBytes` |

Rohe Datei als Body mit `Content-Type: image/png` oder `image/svg+xml` (kein `multipart`). Ein
anderer `Content-Type` ergibt 415; der Typ wird trotzdem am Inhalt geprüft.

Feldfehler `logo`: `TOO_LARGE` (die Oberfläche nennt die Höchstgröße aus `AdminLogos.settings`), `UNSUPPORTED_TYPE`, `FORBIDDEN_CONTENT`,
`TEXT_NOT_ALLOWED`, `UNREADABLE`, `TOO_LONG_FOR_DOCUMENT` (nur `certificate`).

Geändert:

- `GET /api/organisation` (`PublicOrganisation`): neu `programLogo` (Prüfsumme oder fehlt).
- `POST /api/admin/organisation/letterhead/sample` (021): neu optional `certificateLogo`
  `{type: PNG|SVG, content: Base64}`; wird wie `check` geprüft (422 Feldfehler
  `certificateLogo`); ohne Feld das gespeicherte Logo. Grenze der Anfrage 3 MB.
- `PUT /api/admin/organisation/letterhead` und `PUT /api/admin/organisation` (Name): Passung des
  Kopfes mit dem gespeicherten Logo (`TOO_LONG_FOR_DOCUMENT` wie bisher).
- Verlaufsfelder: neu `PROGRAM_LOGO`, `CERTIFICATE_LOGO`, `LOGO_MAX_BYTES`.

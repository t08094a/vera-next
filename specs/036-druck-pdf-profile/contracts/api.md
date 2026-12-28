# Contract: API (OpenAPI 1.37.0)

Maßgeblich ist `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

## `GET /api/trusted-person/output-profiles` (`getOutputProfiles`)

Rolle Vertrauensperson, beide Faktoren. Kein Parameter für ein Konto.

200 `OutputProfiles`:

```json
{
  "version": 0,
  "print": {
    "favouriteId": "complete",
    "profiles": [
      {
        "id": "complete", "name": "Gesamtausdruck", "predefined": true, "blankPages": false,
        "parts": [{ "document": "CERTIFICATE", "copies": 3 }, { "document": "CONTENTS", "copies": 2 }]
      }
    ]
  },
  "pdf": { "favouriteId": "certificate-and-contents", "profiles": [] }
}
```

Vorgegebene Profile stehen zuerst, danach die eigenen. (Listen im Beispiel gekürzt.)

## `PUT /api/trusted-person/output-profiles` (`changeOutputProfiles`)

```json
{
  "version": 0,
  "print": {
    "favouriteId": "single",
    "blankPages": ["complete"],
    "own": [{ "id": null, "name": "Für das Büro", "blankPages": true, "parts": [{ "document": "CERTIFICATE", "copies": 2 }] }]
  },
  "pdf": { "favouriteId": "certificate-and-contents", "blankPages": [], "own": [] }
}
```

200 wie `GET`. 400 unbekannte Felder oder falsche Typen, 401, 403, 409 `STALE_VERSION`, 422 Feldfehler nach
[data-model.md](../data-model.md), 429 `USAGE_LIMIT_EXCEEDED`.

## `GET /api/mandates/{mandateId}/versions/{number}/output?kind=PRINT|PDF&profile={id}` (`getVersionOutput`)

200 `application/pdf`, Anhang `Versicherungsschein-<Mandatsnummer>-V<Nummer>.pdf`, `Cache-Control: no-store`.

- 400: `kind` oder `profile` (Muster `[a-z0-9-]{1,64}`) ungültig
- 401, 403
- 404: Mandat fremd oder unbekannt, Version unbekannt, kein Dokument
- 409: `PROFILE_NOT_AVAILABLE` (kein Lesezugriff) oder `DOCUMENT_DAMAGED`
- 429: Grenze der Lesezugriffe
- 503: `RESTORE_IN_PROGRESS`

## Port `trustedperson.OutputProfiles`

`OutputProfile require(OutputKind kind, String profileId)`: Profil der angemeldeten Vertrauensperson, sonst
`StateConflictException("PROFILE_NOT_AVAILABLE")`.

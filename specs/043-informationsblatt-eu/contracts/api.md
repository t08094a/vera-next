# Contract: API (OpenAPI 1.44.0)

Maßgeblich ist `specs/001-mandatsverwaltung/contracts/openapi.yaml`. Pfade, Rollen und Fehler aus 041 gelten weiter.

## Geändert

- `AnnexText` (Antwort): `number`, `publishedAt` und genau eines von `text` und `sheet`.
- `AnnexTextChange` und `AnnexSample` (Anfrage): genau eines von `text` und `sheet`; `sheet` nur bei `PRODUCT_INFORMATION`, dort Pflicht.
- Neu `ProductSheet`: die 13 Felder aus [data-model.md](../data-model.md), alle Pflicht.
- Neue Fehlercodes in 422: `NOT_ALLOWED`, `ITEM_REQUIRED`, `TOO_MANY_PAGES`.
- Verlauf der Organisation: Feld `LICENCE_NUMBER`.

## `GET /api/admin/organisation/licence` (`getLicenceNumber`)

Rolle Administrator, beide Faktoren. 200:

```json
{ "number": "1234", "version": 1, "lastChangedAt": "2026-12-29T10:00:00Z", "lastChangedBy": "admin" }
```

`number` ist `null` ohne Nummer; ohne Änderung `version` 0 und ohne `lastChangedAt`, `lastChangedBy`.

## `PUT /api/admin/organisation/licence` (`changeLicenceNumber`)

`{ "number": "1234", "version": 0 }`; `null` oder leer entfernt die Nummer. 200 wie oben; ohne Unterschied unverändert. 400, 401, 403
(auch `REAUTHENTICATION_REQUIRED`), 409 `STALE_VERSION`, 422.

## Port

`organisation.InsurerLicence` (für `annex`): `number()`, leer ohne Nummer.

# API-Delta 013 (openapi.yaml 1.15.0 → 1.16.0)

## Neu

### `GET /api/organisation/sum-limits`

Rolle VERTRAUENSPERSON (beide Faktoren). 200 `SumLimits`; 401; 403.

### `GET /api/admin/organisation/sum-limits`

Rolle ADMINISTRATOR. 200 `AdminSumLimits`; 401; 403.

### `PUT /api/admin/organisation/sum-limits`

Rolle ADMINISTRATOR, erneute Anmeldung ≤ 5 min. Body `SumLimitsChange`.
200 `AdminSumLimits`; 400; 401; 403 `REAUTHENTICATION_REQUIRED`/Rolle; 409 `STALE_VERSION`;
422 Feldfehler `clearanceMaxPercent` mit `REQUIRED`, `INVALID_FORMAT` oder `OUT_OF_RANGE`.
Unveränderter Wert: 200 ohne neue Version, ohne Verlauf.

## Schemas

```yaml
LimitPercent:
  type: string
  pattern: "^[0-9]{1,2}(\\.[0-9])?$"
  description: 1 bis 50, eine Nachkommastelle
SumLimits:
  type: object
  additionalProperties: false
  required: [clearanceMaxPercent]
  properties:
    clearanceMaxPercent: { $ref: "#/components/schemas/LimitPercent" }
AdminSumLimits:
  type: object
  additionalProperties: false
  required: [clearanceMaxPercent, version]
  properties:
    clearanceMaxPercent: { $ref: "#/components/schemas/LimitPercent" }
    version: { type: integer, format: int64, minimum: 0 }
    lastChangedAt: { type: string, format: date-time }
    lastChangedBy: { type: string }
SumLimitsChange:
  type: object
  additionalProperties: false
  required: [clearanceMaxPercent, version]
  properties:
    clearanceMaxPercent: { $ref: "#/components/schemas/LimitPercent" }
    version: { type: integer, format: int64, minimum: 0 }
```

## Geändert

- `POST /api/mandates`, `PUT /api/mandates/{id}`: 422 kann zusätzlich
  `insuredSums.clearanceAndSalvageCosts` / `ABOVE_LIMIT` enthalten (FR-012).
- Organisationsverlauf: neues Feld `CLEARANCE_LIMIT`.

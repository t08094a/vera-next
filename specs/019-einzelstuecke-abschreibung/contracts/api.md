# API-Delta 019 (openapi.yaml 1.20.0 → 1.21.0)

## Neu

### `GET /api/organisation/single-item-rules`

Rolle VERTRAUENSPERSON (beide Faktoren). 200 `SingleItemRules` (heute gültige Fassung,
Europe/Berlin); 401; 403.

### `GET /api/admin/organisation/single-item-rules`

Rolle ADMINISTRATOR. 200 `AdminSingleItemRules` (alle Zeiträume); 401; 403.

### `PUT /api/admin/organisation/single-item-rules`

Rolle ADMINISTRATOR, erneute Anmeldung ≤ 5 min. Body `SingleItemRulesChange`. 200
`AdminSingleItemRules`; 400; 401; 403 `REAUTHENTICATION_REQUIRED`/Rolle; 409 `STALE_VERSION`;
422 Feldfehler `periods[i].<feld>` mit `REQUIRED`, `INVALID_FORMAT`, `OUT_OF_RANGE`,
`FLOOR_ABOVE_LIMIT`, `OVERLAP`, `GAP`, `OPEN_END`. Unveränderter Stand: 200 ohne neue Version,
ohne Verlauf.

## Geändert

- `MandateInput`, `Mandate.content`: neu `commercialOperation` (boolean, optional; fehlt = Nein).
- `PositionInput`, `Position`: neu `singleItem` (`SingleItemInput` bzw. `SingleItem`, optional).
  Feldfehler unter `singleItem.<feld>` mit den Codes der Positionsprüfung: `NOT_ALLOWED`
  (außerhalb des Toten Inventars, Betrag nicht über der Wertgrenze, Zusatzfeld bei Kfz/Maschine,
  Datum in 2a/2b), `REQUIRED` (fehlendes Objekt, Bedingung oder Datum in 2c), `NOT_JANUARY_FIRST`,
  `DATE_RANGE` (Datum außerhalb 1900 bis laufendes Jahr + 1, Anschaffung in der Zukunft),
  `FORMAT`, `RANGE`, `LENGTH`, `INVALID_CHARACTERS`; `quantity` mit `SINGLE_ITEM_QUANTITY` (2c,
  Anzahl ≠ 1). Die Regeln haben eigene Codes: `REQUIRED`, `INVALID_FORMAT`, `INVALID_DATE`,
  `OUT_OF_RANGE`, `FLOOR_ABOVE_LIMIT`, `FIRST_FROM`, `GAP`, `OVERLAP`, `OPEN_END`, `TOO_MANY`
  (wie die Steuersätze, 008).
- `Mandate` (Antwort): neu `depreciation` (`Depreciation`, nur wenn mindestens ein Plan besteht).

## Schemas

```yaml
SingleItem:
  type: object
  additionalProperties: false
  required: [mostlyUsedOutside, contractingCommunity]
  properties:
    mostlyUsedOutside: { type: boolean }
    contractingCommunity: { type: boolean }
    firstDepreciationOn: { type: string, format: date, description: "1. Januar; Pflicht in 2c" }
    acquiredOn: { type: string, format: date }
    price: { $ref: "#/components/schemas/Amount" }
    model: { type: string, maxLength: 100, description: nur Art GENERAL }
    yearOfManufacture: { type: integer, minimum: 1900 }
    registrationPlate: { type: string, maxLength: 15 }
    serialNumber: { type: string, maxLength: 30 }
SingleItemRulesValues:
  type: object
  additionalProperties: false
  required: [valueLimit, outsideSharePercent, depreciationPercent, floor]
  properties:
    valueLimit: { $ref: "#/components/schemas/TotalAmount" }
    outsideSharePercent: { type: string, pattern: "^[0-9]{1,2}(\\.[0-9])?$" }
    depreciationPercent: { type: string, pattern: "^[0-9]{1,3}(\\.[0-9])?$" }
    floor: { $ref: "#/components/schemas/Amount" }
SingleItemRules:
  allOf: [{ $ref: "#/components/schemas/SingleItemRulesValues" }]
SingleItemRulesPeriod:
  allOf:
    - $ref: "#/components/schemas/SingleItemRulesValues"
    - type: object
      required: [validFrom]
      properties:
        validFrom: { type: string, format: date }
        validUntil: { type: string, format: date }
AdminSingleItemRules:
  type: object
  additionalProperties: false
  required: [periods, version]
  properties:
    periods: { type: array, minItems: 1, maxItems: 50, items: { $ref: "#/components/schemas/SingleItemRulesPeriod" } }
    version: { type: integer, format: int64, minimum: 0 }
    lastChangedAt: { type: string, format: date-time }
SingleItemRulesChange:
  type: object
  additionalProperties: false
  required: [periods, version]
  properties:
    periods: { type: array, minItems: 1, maxItems: 50, items: { $ref: "#/components/schemas/SingleItemRulesPeriod" } }
    version: { type: integer, format: int64, minimum: 0 }
Depreciation:
  type: object
  additionalProperties: false
  required: [today, plans]
  properties:
    today:
      type: object
      required: [date, deadStockSingleItems, precautionaryCover]
      properties:
        date: { type: string, format: date }
        deadStockSingleItems: { $ref: "#/components/schemas/Amount" }
        precautionaryCover: { $ref: "#/components/schemas/Amount" }
    plans:
      type: array
      items:
        type: object
        required: [positionId, firstDepreciationOn, rules, rows]
        properties:
          positionId: { type: string }
          firstDepreciationOn: { type: string, format: date }
          rules: { $ref: "#/components/schemas/SingleItemRulesValues" }
          rows:
            type: array
            items:
              type: object
              required: [from, amount, capped, insuredSum, precautionaryTotal]
              properties:
                from: { type: string, format: date }
                amount: { $ref: "#/components/schemas/Amount" }
                capped: { type: boolean }
                insuredSum: { $ref: "#/components/schemas/Amount" }
                precautionaryTotal: { $ref: "#/components/schemas/Amount" }
```

## Export (005, Version 1 bleibt)

- Mandat: `gewerblich` (boolean, beide Exportarten).
- Position: `einzelstueck` (Objekt, optional) mit `ueberwiegendAusserhalb`,
  `fremdarbeitendeBruchteilsgemeinschaft`, `ersteAbschreibungZum`, `anschaffungAm`, `preis`,
  `bauart`, `baujahr`, `kennzeichen`, `nummer`. Kein Plan, keine Werte zum Stichtag (FR-016).

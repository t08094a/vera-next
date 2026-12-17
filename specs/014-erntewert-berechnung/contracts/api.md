# API-Delta 014 (openapi.yaml 1.16.0 → 1.17.0)

Datenmodell und Regeln: [data-model.md](../data-model.md).

## Geändert

### Positionen (`POST /api/mandates/{mandateId}/positions`, `PUT …/positions/{positionId}`)

- `PositionInput.kind` und `Position.kind`: zusätzlich `HARVEST`.
- `PositionInput.harvest`: `HarvestInput` oder `null`; genau bei `kind: HARVEST`.
- `Position.harvest`: `Harvest` oder `null`.
- Bei `HARVEST` mit berechneter Fruchtart wird `amount` ignoriert (FR-005); `quantity` muss
  fehlen oder `1` sein.
- 422 zusätzlich: `KIND_NOT_ALLOWED` an `kind` (andere Art unter `harvestValue`) oder an
  `insuredSum` (`HARVEST` unter anderer Summe); `NOT_ALLOWED` an `harvest.<feld>` (Angabe passt
  nicht zur Fruchtart); `REQUIRED`, `FORMAT`, `RANGE` an `harvest.<feld>` wie bei den übrigen
  Positionsfeldern; `TOO_LARGE` an `amount` (berechneter Betrag über 999.999.999,99 €).
- Antwort: `amount` ist der gespeicherte (bei optierenden Mandaten auf 50 € aufgerundete)
  Betrag; `harvest.unroundedAmount` nur bei optierenden Mandaten.

### `PUT /api/mandates/{id}` mit `positionsVatRate` (010 FR-030)

Berechnete Erntewerte: Preis netto auf Cent, Betrag neu gerechnet und auf 50 € aufgerundet
(FR-010). Vorschau im Frontend rechnet gleich (`vatConversion.ts`).

### Prüfgrenzen (013)

- `SumLimits` und `AdminSumLimits`: zusätzlich `harvestClearanceMinPercent`,
  `harvestClearanceMaxPercent` (Pflicht in der Antwort).
- `SumLimitsChange`: alle drei Werte Pflicht.
- 422 zusätzlich an `harvestClearanceMinPercent` / `harvestClearanceMaxPercent`: `REQUIRED`,
  `INVALID_FORMAT`, `OUT_OF_RANGE` (auch: Untergrenze nicht kleiner als Obergrenze, gemeldet an
  `harvestClearanceMinPercent`).
- Organisationsverlauf: neues Feld `HARVEST_CLEARANCE_RANGE`.

## Neu

### `GET /api/reference-values`

Rolle VERTRAUENSPERSON (beide Faktoren). 200 `ReferenceValues`; 401; 403. Liefert nur den
aktuellen Stand (keine Historie).

### `GET /api/admin/reference-values`

Rolle ADMINISTRATOR. 200 `AdminReferenceValues` (Stand, Status beider Quellen, Historie der
Preisausgaben, höchstens 36); 401; 403.

## Schemas

```yaml
HarvestCropType:
  type: string
  enum: [GRAIN, STRAW, FORAGE, ROOT_CROPS, SPECIAL_CROP, PURCHASED_FEED, SILAGE_MAIZE,
         OLD_HARVEST_STOCKS, CLEARANCE_WORK]
HarvestDecimal:
  type: [string, "null"]
  description: "≥ 0, ≤ 99999999.99, höchstens zwei Nachkommastellen, Punkt als Trennzeichen"
HarvestInput:
  type: object
  additionalProperties: false
  properties:
    cropType: { oneOf: [{ $ref: "#/components/schemas/HarvestCropType" }, { type: "null" }] }
    area: { $ref: "#/components/schemas/HarvestDecimal" }
    yieldPerHectare: { $ref: "#/components/schemas/HarvestDecimal" }
    yieldUnit: { type: [string, "null"], enum: [QUINTAL, KILOGRAM, TONNE, LITRE, PIECE, null] }
    quantity: { $ref: "#/components/schemas/HarvestDecimal" }
    price: { $ref: "#/components/schemas/HarvestDecimal" }
Harvest:
  type: object
  additionalProperties: false
  required: [cropType]
  properties:
    cropType: { $ref: "#/components/schemas/HarvestCropType" }
    area: { type: [string, "null"] }
    yieldPerHectare: { type: [string, "null"] }
    yieldUnit: { type: [string, "null"], enum: [QUINTAL, KILOGRAM, TONNE, LITRE, PIECE, null] }
    quantity: { type: [string, "null"] }
    price: { type: [string, "null"] }
    unroundedAmount: { oneOf: [{ $ref: "#/components/schemas/TotalAmount" }, { type: "null" }] }
HarvestPercent:
  type: string
  pattern: "^[0-9]{1,3}(\\.[0-9])?$"
  description: 0 bis 100, eine Nachkommastelle
ReferenceYield:
  type: object
  additionalProperties: false
  required: [culture, harvestYear, yieldPerHectare]
  properties:
    culture: { type: string, enum: [GRAIN, POTATOES, SUGAR_BEET, SILAGE_MAIZE, FORAGE] }
    harvestYear: { type: integer }
    yieldPerHectare: { type: string, description: dt/ha }
ReferencePriceIssue:
  type: object
  additionalProperties: false
  required: [issueMonth, calendarWeek, prices, adoptedAt]
  properties:
    issueMonth: { type: string, pattern: "^[0-9]{4}-[0-9]{2}$" }
    calendarWeek: { type: integer, minimum: 1, maximum: 53 }
    editedOn: { type: [string, "null"], format: date }
    adoptedAt: { type: string, format: date-time }
    prices:
      type: object
      additionalProperties: false
      properties:
        WHEAT_BREAD: { type: string }
        MALTING_BARLEY: { type: string }
        FEED_BARLEY: { type: string }
        GRAIN_MAIZE: { type: string }
        RAPESEED: { type: string }
        SOYBEANS: { type: string }
ReferenceValues:
  type: object
  additionalProperties: false
  required: [yields]
  properties:
    yields: { type: array, maxItems: 10, items: { $ref: "#/components/schemas/ReferenceYield" } }
    prices: { oneOf: [{ $ref: "#/components/schemas/ReferencePriceIssue" }, { type: "null" }] }
ReferenceSourceStatus:
  type: object
  additionalProperties: false
  required: [source, lastOutcome]
  properties:
    source: { type: string, enum: [YIELDS, PRICES] }
    lastAttemptAt: { type: [string, "null"], format: date-time }
    lastOutcome: { type: [string, "null"], enum: [ADOPTED, UNCHANGED, REJECTED, UNREACHABLE, NOT_CONFIGURED, null], description: "NOT_CONFIGURED, solange ausgeschaltet oder ohne Token; null vor dem ersten Versuch" }
    lastAdoptedAt: { type: [string, "null"], format: date-time }
    lastRejection:
      oneOf:
        - type: object
          additionalProperties: false
          required: [at, reason]
          properties:
            at: { type: string, format: date-time }
            reason: { type: string, enum: [PAGE_CHANGED, ROW_MISSING, IMPLAUSIBLE, TOO_LARGE, NOT_PDF, OLDER_THAN_CURRENT] }
            detail: { type: [string, "null"], maxLength: 200 }
        - { type: "null" }
    stale: { type: boolean, description: "nur PRICES: letzte Ausgabe mehr als zwei Monate alt (FR-021)" }
AdminReferenceValues:
  type: object
  additionalProperties: false
  required: [current, status, priceHistory]
  properties:
    current: { $ref: "#/components/schemas/ReferenceValues" }
    status: { type: array, maxItems: 2, items: { $ref: "#/components/schemas/ReferenceSourceStatus" } }
    priceHistory: { type: array, maxItems: 36, items: { $ref: "#/components/schemas/ReferencePriceIssue" } }
```

Quellenangaben (Destatis mit Lizenz, LfL mit Datenbasis) sind feste Texte im Frontend, nicht
Teil der Antwort.

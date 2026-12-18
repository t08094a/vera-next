# API-Delta (openapi.yaml 1.18.0 → 1.19.0)

## Neue Operationen (Rolle: zuständige Vertrauensperson, wie Positionen und Gruppen)

| Operation | Methode und Pfad | Body / Parameter | Antwort |
|-----------|------------------|------------------|---------|
| `createBuilding` | `POST /api/mandates/{mandateId}/buildings` | `{version, building: BuildingInput}`; neues Gebäude ans Ende | 200 `Mandate` |
| `reorderHousehold` | `PUT /api/mandates/{mandateId}/household-order` | `{version, order: HouseholdOrderInput}` mit `order.buildings: [{buildingId, roomIds: string[]}]` (alle Gebäude und alle Räume unter 4 in neuer Reihenfolge; Räume unter einem anderen Gebäude wechseln dorthin) | 200 `Mandate` |
| `updateBuilding` | `PUT /api/mandates/{mandateId}/buildings/{buildingId}` | `{version, building: BuildingInput}` | 200 `Mandate` |
| `deleteBuilding` | `DELETE /api/mandates/{mandateId}/buildings/{buildingId}` | Query `version`, `confirmContentsDeleted` (bool, optional; löscht Räume, Standardgruppen und Positionen des Gebäudes mit) | 200 `Mandate` |

`BuildingInput` (`additionalProperties: false`): `name` (1–100, Textregeln wie Titel).
`HouseholdOrderInput` und seine Einträge haben ebenfalls `additionalProperties: false`;
`buildings` hat 1 bis 20 Einträge, `roomIds` je Gebäude 0 bis 50.

## Geänderte Schemas

- `Mandate`: neues Feld `buildings` (Array `Building`: `id`, `name`) in der Reihenfolge der
  Gebäude, immer mindestens ein Eintrag; der erste ist das erste Gebäude.
- `PositionGroup` und `PositionGroupInput`: neues Feld `buildingId` (String?; Pflicht unter
  `householdContents`, sonst nicht erlaubt). `sortOrder` unter `householdContents` nicht
  erlaubt; `Mandate.positionGroups` liefert die Räume eines Gebäudes in ihrer Reihenfolge.
- `GroupKind`: neue Werte `HOUSEHOLD_MISC`, `HOUSEHOLD_NON_OWNER` (nur in Antworten; in
  `PositionGroupInput` abgelehnt).
- `Position`: unter `householdContents` ist `groupId` in Antworten immer gesetzt.

## Fehler (422, Problem Details mit Feldcodes)

| Feld | Code | Wann |
|------|------|------|
| `name` | `REQUIRED`, `LENGTH`, `INVALID_CHARACTERS`, `DUPLICATE` | Gebäudebezeichnung; bei Räumen unter 4 `DUPLICATE` nur, wenn die Bezeichnung einer Standardgruppe des Gebäudes gleicht; gleichnamige Räume sind erlaubt (FR-007), auch nach `reorderHousehold` |
| `buildings` | `NOT_A_PERMUTATION` | `reorderHousehold` nennt nicht genau die Gebäude des Mandats (fehlend, doppelt, fremd) |
| `rooms` | `NOT_A_PERMUTATION` | `reorderHousehold` nennt nicht genau die Räume unter 4 (fehlend, doppelt, fremd, Standardgruppe) |
| `sortOrder` | `NOT_ALLOWED` | Sortierreihenfolge bei einem Raum unter 4 |
| `buildings` | `TOO_MANY` | mehr als 20 Gebäude |
| `buildings` | `LAST_BUILDING` | letztes Gebäude soll gelöscht werden |
| `building` | `CONFIRMATION_REQUIRED` | Gebäude mit Positionen ohne Bestätigung löschen |
| `buildingId` | `REQUIRED` | Raum unter 4 ohne Gebäude |
| `buildingId` | `UNKNOWN_BUILDING` | Gebäude gibt es im Mandat nicht |
| `buildingId` | `NOT_ALLOWED` | `buildingId` bei einer Gruppe einer anderen Summe |
| `kind` | `KIND_NOT_ALLOWED` | `HOUSEHOLD_MISC`/`HOUSEHOLD_NON_OWNER` in `PositionGroupInput` |
| `group` | `STANDARD_GROUP` | `PUT`/`DELETE` auf eine Standardgruppe |

404, wenn Mandat oder Gebäude nicht zugänglich ist; 409 bei veralteter Version (wie 015).

## Export (005 `export-format.md`, Format-`version` bleibt 1, research R9)

- Mandat: neue Liste `gebaeude` (immer vorhanden) in der Reihenfolge der Gebäude:
  `bezeichnung` (Text, eindeutig im Mandat).
- `gruppen[]`: neues Feld `gebaeude` (Bezeichnung; nur bei `versicherungssumme` = `hausrat`);
  neue Arten
  `SONSTIGES_HAUSRAT`, `NICHT_HAUSEIGENTUM` (nur `hausrat`). `gruppen` ist bei jedem Mandat
  vorhanden, weil die Standardgruppen immer bestehen.
- `positionen[]`: neues Feld `gebaeude` (nur bei `hausrat`); unter `hausrat` ist `gruppe`
  immer gesetzt.

# API-Delta (openapi.yaml 1.17.0 → 1.18.0)

## Neue Operationen (Rolle: zuständige Vertrauensperson, wie Positionen)

| Operation | Methode und Pfad | Body / Parameter | Antwort |
|-----------|------------------|------------------|---------|
| `createPositionGroup` | `POST /api/mandates/{mandateId}/position-groups` | `{version, group: PositionGroupInput}` | 200 `Mandate` |
| `updatePositionGroup` | `PUT /api/mandates/{mandateId}/position-groups/{groupId}` | `{version, group: PositionGroupInput}` | 200 `Mandate` |
| `deletePositionGroup` | `DELETE /api/mandates/{mandateId}/position-groups/{groupId}` | Query `version`, `confirmPositionsDeleted` (bool, optional; löscht die Positionen der Gruppe mit) | 200 `Mandate` |

`PositionGroupInput` (`additionalProperties: false`): `insuredSum` (eine Summe mit Positionen,
nicht die Einzelwerte), `kind` (GroupKind), `name` (1–100), `sortOrder` (Integer?, wie Position).
Bei `updatePositionGroup` muss `insuredSum` gleich bleiben (`insuredSum`/`IMMUTABLE`).

## Geänderte Schemas

- `Mandate`: neues Feld `positionGroups` (Array `PositionGroup`: `id`, `insuredSum`, `kind`,
  `name`, `sortOrder?`), immer vorhanden (leer möglich).
- `PositionInput` und `Position`: neues optionales Feld `groupId`.

## Fehler (422, Problem Details mit Feldcodes)

| Feld | Code | Wann |
|------|------|------|
| `insuredSum` | `GROUPS_NOT_ALLOWED` | Gruppe unter einem Einzelwert (5–7) |
| `insuredSum` | `IMMUTABLE` | Summe einer Gruppe geändert |
| `kind` | `KIND_NOT_ALLOWED` | Art passt nicht zur Summe |
| `name` | `REQUIRED`, `LENGTH`, `INVALID_CHARACTERS`, `DUPLICATE` | Bezeichnung (Textregeln wie Titel) |
| `sortOrder` | `FORMAT`, `RANGE` | keine ganze Zahl bzw. außerhalb 0–9999 |
| `groups` | `TOO_MANY` | mehr als 50 Gruppen |
| `group` | `CONFIRMATION_REQUIRED` | Löschen einer Gruppe mit Positionen ohne Bestätigung |
| `groupId` | `GROUP_NOT_IN_SUM` | Gruppe fehlt oder gehört zu anderer Summe |

404 wie bei Positionen, wenn Gruppe oder Mandat nicht zugänglich ist; 409 bei veralteter Version.

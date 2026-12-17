# Data Model: Räume und Ställe als Untergruppen

## PositionGroup (neu, Teil von `MandateContent`, verschlüsselt)

| Feld | Typ | Regel |
|------|-----|-------|
| `id` | String | 22 Zeichen Base64url, zufällig (wie Position) |
| `insuredSum` | String | eine Summe mit Positionen (nicht 5–7) |
| `kind` | GroupKind | muss zur Summe passen (research R2) |
| `name` | String | 1–100 Zeichen, getrimmt, eindeutig je Summe ohne Groß-/Kleinschreibung |
| `sortOrder` | Integer? | wie `Position.sortOrder` (010) |
| `createdAt` | Instant | für die Reihenfolge bei gleichen Schlüsseln |

## GroupKind (neu)

Räume (Summe `householdContents`): `LIVING_ROOM`, `DINING_ROOM`, `KITCHEN`, `BEDROOM`,
`CHILDRENS_ROOM`, `YOUTH_ROOM`, `GUEST_ROOM`, `SEWING_ROOM`, `BATHROOM`, `HALLWAY`, `STUDY`, `CELLAR`, `ATTIC`, `GARAGE`, `OTHER_ROOM`.
Ställe (Summe `deadStock`): `CATTLE_STABLE`, `PIG_STABLE`, `OTHER_STABLE`.
Jede Summe mit Positionen: `GENERAL` (freie Gruppe).

## MandateContent (geändert)

- `groups`: Liste von PositionGroup, höchstens 50; fehlt in altem Inhalt → leer.
- Invariante: jede `Position.groupId` verweist auf eine Gruppe mit derselben `insuredSum`.

## Position (geändert)

- `groupId`: String?, optional; Gruppe derselben Summe.

## Zustandsänderungen

- Gruppe anlegen/ändern: prüft Art, Bezeichnung, Grenze. Ändern der Summe einer Gruppe ist nicht
  möglich (Summe folgt aus der Art).
- Gruppe löschen: mit Positionen nur mit Bestätigung; deren `groupId` → null.
- Position ändern: neue Summe ohne passende Gruppe → `groupId` muss leer sein.

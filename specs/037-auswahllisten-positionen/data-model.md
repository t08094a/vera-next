# Data Model: Auswahllisten für Versicherungspositionen

## `position_templates` (neu, Modul `catalog`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Text | 22 Zeichen Base64url, zufällig |
| `insuredSum` | Text | `harvestValue`, `deadStock`, `deadStockCommercial`, `deadStockSingleItems`, `livestock`, `householdContents` |
| `group` | Text, optional | Art eines Raums, Stalls oder einer Standardgruppe; muss zur Summe passen; nicht `GENERAL` |
| `title` | Text | 1 bis 200 Zeichen, Zeichenliste der Mandatsfelder |
| `kind` | Text | `GENERAL`, `VEHICLE`, `MACHINE`, `HARVEST` |
| `machineType` | Text, optional | nur bei `MACHINE` |
| `vehicleType` | Text, optional | nur bei `VEHICLE` |
| `cropType` | Text | genau bei `HARVEST`, dort Pflicht |
| `measureUnit` | Text, optional | nur bei `GENERAL` und `MACHINE` |
| `active` | Boolean | `false`: zurückgezogen |
| `activeKey` | Text, optional | `insuredSum`, `group` und Titel in Kleinschreibung; fehlt bei zurückgezogenen |
| `legacyArticleId` | Text, optional | 13 Ziffern, nur aus der Liste des Altsystems |
| `version` | Zahl | ab 1, plus 1 je Änderung |
| `updatedAt` | Zeitpunkt | letzte Änderung |

Indizes: eindeutig und `sparse` auf `activeKey`; eindeutig und `sparse` auf `legacyArticleId`. Höchstens 2.000 Dokumente, auch
zurückgezogene zählen. Rechte der Rolle `veraApp`: lesen, einfügen, ändern, Indizes anlegen; kein Löschen.

**Regeln über Felder hinweg** (FR-002): `HARVEST` genau unter `harvestValue`; keine Vorlage unter den Einzelwerten 5 bis 7.

**Zustände**: gültig → zurückgezogen → gültig. Wieder aufnehmen scheitert mit `DUPLICATE`, wenn inzwischen eine gültige Vorlage
gleichen Titels besteht. Ändern geht nur bei gültigen Vorlagen (`NOT_ACTIVE`).

## `position_template_history` (neu, Modul `catalog`)

| Feld | Typ | Regel |
|------|-----|-------|
| `occurredAt` | Zeitpunkt | Index, absteigend |
| `userId`, `userName` | Text | der Administrator |
| `action` | Text | `CREATED`, `CHANGED`, `WITHDRAWN`, `RESTORED`, `LEGACY_LIST_ADOPTED` |
| `title` | Text, optional | Titel der Vorlage nach der Änderung; fehlt bei `LEGACY_LIST_ADOPTED` |
| `count` | Zahl, optional | nur bei `LEGACY_LIST_ADOPTED`: Zahl der neuen Vorlagen |
| `changes` | Liste | `field`, `before`, `after`; beim Anlegen mit leerem `before` |
| `expiresAt` | Zeitpunkt | `occurredAt` plus 731 Tage, TTL-Index |

Rechte: lesen, einfügen, Indizes anlegen. Ändern und Löschen sind nicht erlaubt.

## Position (010, im verschlüsselten Inhalt des Mandats)

| Feld | Typ | Regel |
|------|-----|-------|
| `templateId` | Text, optional | ID der Vorlage; gesetzt beim Anlegen oder bei der Übernahme (024), danach unveränderlich |

- Alte Positionen haben das Feld nicht; keine Migration.
- Änderungsprotokoll: Pfad `positions.<id>.templateId`, Wert verschlüsselt wie jedes Feld.
- Aufbewahrung (004): nicht aufbewahrungspflichtig, entfällt bei der Kürzung.
- Versionen (017): zählt nicht als Unterschied zwischen zwei Versionen.
- Export (005): im Vollexport `vorlage` mit dem heutigen Titel; nicht im Export an die Finanzbehörde.

## `usage_limits`

Neue Art `TEMPLATE_CHANGE`: 500 je Administrator und Kalendertag (feste Schutzgrenze). Die Übernahme der Liste zählt einmal.

## Sicherheitsereignis

Neuer Typ `POSITION_TEMPLATES_CHANGED` mit Konto und den Einzelheiten `action` und bei der Übernahme `count`; ohne Titel und ohne
ID der Vorlage.

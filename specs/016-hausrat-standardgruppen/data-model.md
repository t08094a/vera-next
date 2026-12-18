# Data Model: Standardgruppen im Häuslichen Inventar, eigene Räume und Gebäude

Alles liegt im verschlüsselten `MandateContent` (research R1). Keine neue Sammlung.

## Building (neu, Teil von `MandateContent`)

| Feld | Typ | Regel |
|------|-----|-------|
| `id` | String | 22 Zeichen Base64url, zufällig; das erste Gebäude alter Inhalte hat `FIRST_BUILDING_ID` (R3) |
| `name` | String | 1–100 Zeichen, getrimmt, Textregeln wie Positionstitel, eindeutig im Mandat ohne Groß-/Kleinschreibung; anfangs „Wohnhaus“ |
| `createdAt` | Instant | Zeitpunkt des Anlegens; gespeichert wie bei Gruppen und Positionen, derzeit weder angezeigt noch protokolliert noch exportiert |

Kein Feld für die Reihenfolge: Die Reihenfolge der Gebäude ist die Reihenfolge der Liste
`MandateContent.buildings` (research R13). `toString()` nennt nur die ID. `putValues` schreibt
`buildings.<id>.name` und `buildings.<id>.position` (Platz in der Liste, ab 1) ins
Änderungsprotokoll, sodass auch ein Umordnen protokolliert wird.

## GroupKind (geändert)

Neu, nur für `householdContents`, nur vom Server angelegt (research R2):

| Wert | Feste Bezeichnung | Reihenfolge im Gebäude |
|------|-------------------|------------------------|
| `HOUSEHOLD_MISC` | Sonstiges häusliches Inventar | nach den Räumen, zuerst |
| `HOUSEHOLD_NON_OWNER` | Nicht Hauseigent. o. häusliches Inventar | zuletzt |

`GroupKind.isStandard()` ist für diese beiden wahr. Die übrigen Arten bleiben wie in 015.

## PositionGroup (geändert)

- Neues Feld `buildingId`: String?. Unter `householdContents` nach der Normalisierung immer
  gesetzt, unter anderen Summen immer leer.
- Standardgruppen: `name` = feste Bezeichnung der Art, `sortOrder` leer, `id` immer abgeleitet
  aus Gebäude-ID und Art: `PositionGroup.standardGroupId(buildingId, kind)` (SHA-256 über beide,
  erste 16 Bytes als Base64url, 22 Zeichen; research R3).
- Räume unter `householdContents`: `sortOrder` immer leer. Die Reihenfolge der Räume eines
  Gebäudes ist ihre Reihenfolge in der Liste `MandateContent.groups` (FR-006b, research R13);
  unter anderen Summen gilt `sortOrder` wie in 015.

## MandateContent (geändert)

- Neues Feld `buildings`: **geordnete** Liste von Building, 1 bis 20 Einträge nach der
  Normalisierung; fehlt in Inhalt vor 016. Die Reihenfolge der Liste ist die Reihenfolge der
  Gebäude (FR-006a); ein neues Gebäude wird angehängt.
- `withHouseholdOrder(order)`: neue Reihenfolge der Gebäude und je Gebäude seiner Räume in
  einem Schritt. `order` nennt jedes Gebäude genau einmal und jeden Raum unter
  `householdContents` genau einmal (ohne Standardgruppen); ein Raum, der unter einem anderen
  Gebäude steht als bisher, wechselt dorthin (mit seinen Positionen).
- `withBuildings(buildings, groups, positions)`: ändert alle drei Listen in einem Schritt (für
  Anlegen und Löschen von Gebäuden).
- Konstante `MAX_BUILDINGS = 20`; `PositionGroup.MAX_GROUPS = 50` zählt Standardgruppen nicht.

### Invarianten (geprüft bzw. hergestellt im kompakten Konstruktor, research R3)

1. Mindestens ein Gebäude; fehlt jedes, entsteht „Wohnhaus“ mit `FIRST_BUILDING_ID`.
2. Jedes Gebäude hat genau eine Gruppe `HOUSEHOLD_MISC` und genau eine `HOUSEHOLD_NON_OWNER`;
   fehlende ergänzt VERA mit der abgeleiteten ID (`standardGroupId`), sodass sie bei jedem Lesen
   gleich ist.
3. Jede Gruppe unter `householdContents` hat eine `buildingId` eines vorhandenen Gebäudes;
   fehlt sie (015), gilt das erste Gebäude. Unter anderen Summen ist `buildingId` leer.
4. Jede Position unter `householdContents` hat eine `groupId`; fehlt sie, gilt
   `HOUSEHOLD_MISC` des ersten Gebäudes.
5. Wie 015: jede `Position.groupId` verweist auf eine Gruppe derselben Summe.
6. Bezeichnungen: Gebäude eindeutig im Mandat; ein Raum unter `householdContents` gleicht keiner
   Standardgruppe seines Gebäudes, Räume untereinander dürfen gleich heißen (Hinweis in der
   Oberfläche, FR-007a); unter anderen Summen eindeutig je Summe (research R5). Geprüft beim
   Anlegen und Ändern, nicht im Konstruktor.
7. Inhalt vor 016 (ohne `buildings`): Die Räume unter `householdContents` werden einmal nach der
   Regel von 015 geordnet (Sortierreihenfolge, leer zuletzt, dann Bezeichnung, dann
   Anlagezeit) und ihre `sortOrder` geleert. Danach gilt nur die Reihenfolge der Liste.

`values()` schreibt für jeden Raum unter `householdContents` zusätzlich
`groups.<id>.position` (Platz im Gebäude, ab 1), sodass ein Umordnen protokolliert wird.

„Erstes Gebäude“: der erste Eintrag von `MandateContent.buildings` (FR-006a); anfangs
„Wohnhaus“. Wird es gelöscht oder verschoben, ist der neue erste Eintrag das erste Gebäude.

## Position (unverändert im Schema)

`groupId` bleibt optional in der Eingabe; unter `householdContents` setzt der Server sie, wenn
sie fehlt (research R6). Das Gebäude einer Position ist das ihrer Gruppe.

## Zustandsänderungen

| Vorgang | Wirkung | Abgelehnt mit |
|---------|---------|---------------|
| Gebäude anlegen | Gebäude ans Ende der Liste + `HOUSEHOLD_MISC` + `HOUSEHOLD_NON_OWNER` in einer Änderung | `buildings`/`TOO_MANY` (> 20), `name`/`DUPLICATE` |
| Gebäude ändern | Bezeichnung | `name`/`DUPLICATE` |
| Reihenfolge im Hausrat ändern (Drag & Drop) | neue Reihenfolge der Gebäude und der Räume je Gebäude; ein Raum unter einem anderen Gebäude wechselt dorthin mit seinen Positionen | `buildings`/`NOT_A_PERMUTATION` (Gebäude fehlt, doppelt, fremd), `rooms`/`NOT_A_PERMUTATION` (Raum fehlt, doppelt, fremd oder Standardgruppe) |
| Gebäude löschen | Gebäude, seine Gruppen, deren Positionen und Fotos weg; Summe 4 neu | `buildings`/`LAST_BUILDING`, `building`/`CONFIRMATION_REQUIRED` (hat Positionen, keine Bestätigung) |
| Raum anlegen/ändern | wie 015, zusätzlich `buildingId`; neuer Raum ans Ende der Räume seines Gebäudes; Ändern der `buildingId` verschiebt den Raum mit Positionen ans Ende der Räume des neuen Gebäudes | `buildingId`/`REQUIRED`, `UNKNOWN_BUILDING`, `NOT_ALLOWED`; `kind`/`KIND_NOT_ALLOWED` für Standardarten; `sortOrder`/`NOT_ALLOWED` unter 4; `name`/`DUPLICATE` nur bei der Bezeichnung einer Standardgruppe des Gebäudes |
| Standardgruppe ändern/löschen | nicht möglich | `group`/`STANDARD_GROUP` |
| Position anlegen/ändern unter 4 ohne `groupId` | `groupId` = `HOUSEHOLD_MISC` des ersten Gebäudes | – |
| Position aus 4 in andere Summe | `groupId` muss leer oder eine Gruppe der neuen Summe sein (015) | `groupId`/`GROUP_NOT_IN_SUM` |

# Data Model: „Sonstige“ Positionen vorschlagen und auswerten

## Sammlung `position_template_proposals` (Modul `catalog`)

Rechte der Anwendung: lesen, einfügen, ändern, löschen.

| Feld                                                                                            | Typ             | Bedeutung                                                               |
| ----------------------------------------------------------------------------------------------- | --------------- | ----------------------------------------------------------------------- |
| `_id`                                                                                           | Text            | 128 Bit Zufall, Base64url (22 Zeichen)                                  |
| `insuredSum`, `group`, `title`, `kind`, `machineType`, `vehicleType`, `cropType`, `measureUnit` | Text            | Angaben wie bei `position_templates` (037), geprüft mit `TemplateRules` |
| `proposedBy`, `proposedAt`                                                                      | UUID, Zeitpunkt | vorschlagende Vertrauensperson                                          |
| `mandateId`, `positionId`                                                                       | Text            | vorgeschlagene Position; werden nie ausgegeben                          |
| `openPositionId`                                                                                | Text            | gleich `positionId`, nur bei `OPEN`; eindeutig                          |
| `status`                                                                                        | Text            | `OPEN`, `ACCEPTED`, `MERGED`, `REJECTED`                                |
| `decidedBy`, `decidedAt`                                                                        | UUID, Zeitpunkt | nur entschieden                                                         |
| `templateId`                                                                                    | Text            | nur `ACCEPTED`, `MERGED`                                                |
| `reason`                                                                                        | Text            | nur `REJECTED`, 1 bis 500 Zeichen                                       |
| `seen`                                                                                          | Wahrheitswert   | ob die Vertrauensperson die Entscheidung gesehen hat; nur entschieden   |
| `expiresAt`                                                                                     | Zeitpunkt       | `proposedAt`, nach der Entscheidung `decidedAt`, + 731 Tage             |

Indizes: eindeutig und dünn auf `openPositionId`; `status` + `proposedAt`; `proposedBy` + `proposedAt`; TTL auf `expiresAt`.

| Von    | Aktion                        | Nach                                          |
| ------ | ----------------------------- | --------------------------------------------- |
| `OPEN` | annehmen                      | `ACCEPTED`, neue Vorlage, Position zugeordnet |
| `OPEN` | zusammenführen                | `MERGED`, Position zugeordnet                 |
| `OPEN` | ablehnen                      | `REJECTED`                                    |
| `OPEN` | Vertrauensperson zieht zurück | gelöscht                                      |

Jede andere Kombination weist der Server mit `PROPOSAL_DECIDED` ab.

## Sammlung `position_assignments` (Modul `catalog`)

Rechte der Anwendung: lesen, einfügen, ändern, löschen.

| Feld         | Typ       | Bedeutung                 |
| ------------ | --------- | ------------------------- |
| `_id`        | Text      | Kennung der Position      |
| `mandateId`  | Text      | Mandat, für das Ende (R9) |
| `templateId` | Text      | Vorlage                   |
| `assignedAt` | Zeitpunkt |                           |

Index: `mandateId`.

## `FreePositions` (Schnittstelle von `mandate`)

| Operation                                   | Ergebnis                                                                                                                                                               |
| ------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `read()`                                    | `Reading(positions, mandates, unreadable)`; `Found(mandateId, positionId, insuredSum, group, title, words, value)` für Positionen der Summen 1 bis 4 ohne `templateId` |
| `isFree(mandateId, positionId, insuredSum)` | ob es die Position ohne eigene Vorlage in dieser Summe in einem ungekürzten Mandat gibt                                                                                |
| `kept(mandateIds)`                          | die davon, die es ungekürzt und nicht gelöscht noch gibt                                                                                                               |

`group` ist die Raum-, Stall- oder Standardgruppenart; freie Gruppen (`GENERAL`) zählen als „ohne Gruppe“, weil Vorlagen sie nicht kennen
(037). `words` sind die normalisierten Wörter des Titels.

## Zeile der Auswertung (berechnet)

`insuredSum`, `group`, `key`, `title` (häufigste Schreibweise, bei Gleichstand die alphabetisch erste), `count`, `total`, `smallest`,
`largest`, `cluster` (Zahl, nur bei ähnlichen), `templateId` (nur „Zugeordnet“). Ordnung: Zeilen einer Gruppe ähnlicher beieinander, Gruppen nach
ihrer Häufigkeit, dann Titel.

## Verlauf (`position_template_history`, 037)

Neue Aktionen: `PROPOSAL_ACCEPTED` (wie `CREATED`), `PROPOSAL_MERGED` (Titel der Vorlage), `PROPOSAL_REJECTED` (ohne Titel),
`POSITIONS_ASSIGNED` und `ASSIGNMENTS_REMOVED` (Titel der Vorlage und Anzahl).

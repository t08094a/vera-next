# Research: Räume und Ställe als Untergruppen

## R1 Speicherort der Gruppen

- **Decision**: Liste `groups` im verschlüsselten `MandateContent`, neben `positions`;
  Positionen verweisen per `groupId`. Fehlt das Feld in gespeichertem Inhalt, ist die Liste leer.
- **Rationale**: Gruppen sind Mandatsinhalt (Bezeichnungen können personenbezogen sein, z. B.
  „Kinderzimmer Anna“); so gelten Verschlüsselung, Version, Änderungsprotokoll, Export und
  Aufbewahrung von 010 ohne neue Sammlung oder Datenbankrechte.
- **Alternatives considered**: Gruppenname als Text an jeder Position (Altsystem, Code 990):
  Umbenennen und leere Gruppen nicht möglich, Tippfehler erzeugen neue Gruppen. Eigene Sammlung:
  doppelte Verschlüsselung und Rechte, unnötig.

## R2 Gruppenarten

- **Decision**: Aufzählung `GroupKind` mit Summe je Wert.
  - Räume (`householdContents`): `LIVING_ROOM` Wohnzimmer, `DINING_ROOM` Esszimmer, `KITCHEN`
    Küche, `BEDROOM` Schlafzimmer, `CHILDRENS_ROOM` Kinderzimmer, `YOUTH_ROOM` Jugendzimmer, `GUEST_ROOM` Fremdenzimmer,
    `SEWING_ROOM` Näh- und Bügelzimmer, `BATHROOM` Bad/WC, `HALLWAY`
    Flur/Diele, `STUDY` Arbeitszimmer/Büro, `CELLAR` Keller, `ATTIC` Dachboden, `GARAGE` Garage,
    `OTHER_ROOM` sonstiger Raum.
  - Ställe (`deadStock`): `CATTLE_STABLE` Rinderstall, `PIG_STABLE` Schweinestall,
    `OTHER_STABLE` sonstiger Stall.
  - Jede Summe mit Positionen (`harvestValue`, `deadStock`, `deadStockCommercial`,
    `deadStockSingleItems`, `livestock`, `householdContents`): `GENERAL` „Gruppe“.
- **Rationale**: Jochen 2026-12-17: freie Gruppen unter jeder Summe; Räume und Ställe aus dem
  Altsystem (Analyse 2026-12-16); feste Liste erlaubt Prüfung am Server und
  Übersetzung in der Oberfläche; „sonstiger“ deckt den Rest ab. Abgleich mit den Vorlagen auf
  „buero“ bei der Umsetzung.
- **Alternatives considered**: nur freie Bezeichnung ohne Art: verliert die Unterscheidung
  Raum/Stall-Typ für spätere Vorlagen.

## R3 Endpunkte

- **Decision**: `POST /api/mandates/{id}/position-groups`, `PUT …/{groupId}`, `DELETE
  …/{groupId}?version=…&confirmPositionsDeleted=…`; Antwort jeweils das ganze Mandat wie bei
  Positionen. Die Mandatsantwort enthält `positionGroups`.
- **Rationale**: gleiches Muster wie `…/positions` (010): Version im Body bzw. als Parameter,
  Fehler als Problem Details mit Feldcodes.

## R4 Zuordnung einer Position

- **Decision**: `PositionInput.groupId` optional. Der Server prüft, dass die Gruppe im Mandat
  existiert und zur `insuredSum` der Position gehört, sonst 422 `groupId`/`GROUP_NOT_IN_SUM`.
  Wechselt die Position die Summe, schickt die Oberfläche `groupId` leer; FR-004 ist damit
  erfüllt, ohne dass der Server Daten stillschweigend ändert.
- **Alternatives considered**: Server verwirft die Zuordnung still: verschleiert Fehler des
  Clients.

## R5 Löschen

- **Decision** (geändert nach Jochens Vorgabe vom 2026-12-17): Hat die Gruppe Positionen und
  fehlt `confirmPositionsDeleted=true`, antwortet der Server 422 `group`/`CONFIRMATION_REQUIRED`;
  mit Bestätigung entfernt er Gruppe und Positionen in derselben Änderung, berechnet die Summe
  neu und löscht danach die Fotos der Positionen (wie beim Löschen einer Position).
- **Rationale**: eine Gruppe ist ein Behälter; ohne Bestätigung geht nichts verloren (SC-003).

## R6 Regeln der Bezeichnung

- **Decision**: Textregeln wie der Positionstitel (getrimmt, keine Steuerzeichen), 1–100
  Zeichen; eindeutig je Mandat und Summe ohne Groß-/Kleinschreibung (`Locale.ROOT`), sonst 422
  `name`/`DUPLICATE`. Höchstens 50 Gruppen je Mandat (`groups`/`TOO_MANY`). Art muss zur Summe
  passen (`kind`/`KIND_NOT_ALLOWED`); Einzelwerte 5–7 → `insuredSum`/`GROUPS_NOT_ALLOWED`.

## R7 Änderungsprotokoll, Aufbewahrung, Export

- **Decision**: Werte `groups.<id>.insuredSum|kind|name|sortOrder` und
  `positions.<id>.groupId` im Änderungsprotokoll. Aufbewahrung: Art, Bezeichnung und Zuordnung
  wie Titel (X+10), Sortierreihenfolge wie die der Positionen (X+4). Export: neue Liste
  `gruppen` (`versicherungssumme`, `art`, `bezeichnung`, `sortierung` nur im Vollexport; keine
  IDs, wie bei den Positionen) und `positionen[].gruppe` mit der Bezeichnung, die je Summe
  eindeutig ist. Umgesetzt in `ExportGroups` und `ExportPositions` (Modul `export`).

## R8 Anzeige

- **Decision**: Gruppierung und Zwischensumme rechnet der Browser (`positionGroups.ts`) aus den
  Positionen; Zwischensumme = Summe der Werte (Betrag × Anzahl) der Positionen der Gruppe, nach
  Umrechnung optierend wie die Positionen selbst. Reihenfolge: Gruppen nach Sortierreihenfolge,
  dann Bezeichnung (`localeCompare` de); danach „ohne Raum“ (Summe 4) bzw. „ohne Gruppe“, nur wenn es solche
  Positionen gibt und Gruppen existieren.
- **Rationale**: reine Anzeige (FR-006); keine neue Serverlogik für Summen.

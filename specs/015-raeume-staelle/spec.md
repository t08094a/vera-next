# Feature Specification: Räume und Ställe als Untergruppen

**Feature Branch**: `015-raeume-staelle`

**Created**: 2026-12-17

**Status**: Draft (geklärt 2026-12-17)

**Input**: User description: "Räume und Ställe als Untergruppen (aus dem Altsystem, in 012
ausgeklammert): Positionen des Häuslichen Inventars nach Räumen (Wohnzimmer, Küche, Bad …) und
Positionen des Toten Inventars in Ställen (Rinder, Schweine, sonstige) gruppieren; eine Gruppe
kann mehrfach angelegt werden und bekommt eine eigene Bezeichnung"

## Clarifications

### Session 2026-12-17

- Q: Unter welchen Summen soll es Untergruppen geben? → A (Jochen): Freie Gruppen unter jeder
  Summe (nicht nur Räume unter 4 und Ställe unter 2a). Die Einzelwerte 5 bis 7 haben keine
  Positionen und damit keine Gruppen.
- Q: Was geschieht mit den Positionen, wenn eine Gruppe gelöscht wird? → A (Jochen, nach dem
  ersten Entwurf): Sie werden mitgelöscht; vorher weist VERA darauf hin, dass alle Elemente der
  Gruppe gelöscht werden.

## Ausgangslage

- Seit 010 bilden Positionen die Versicherungssumme, seit 012 sind die Summen in die Gruppen
  1 bis 7 (mit 2a bis 2c) gegliedert. Innerhalb einer Summe stehen die Positionen heute in einer
  flachen Liste, geordnet nach Sortierreihenfolge und Titel.
- Im Altsystem (Analyse vom 2026-12-16,
  [Altsystem VERA: Positionsarten](https://claude.ai/artifact/VaCYBXK9Jwwtrrc3RnsCsH)) gibt es
  dafür den Eigenschafts-Code 990 „Bezeichnung einer Gruppe (Raum, Stall)“:
  - **Häusliches Inventar** ist nach **Räumen** gegliedert (Wohnzimmer, Küche, Bad usw.). Ein
    Raum kann mehrfach angelegt werden und bekommt eine eigene Bezeichnung.
  - Im **Toten Inventar** gibt es **Ställe** (Rinder, Schweine, sonstige). Auch ein Stall kann
    mehrfach angelegt werden und bekommt eine eigene Bezeichnung.
- 012 hat Räume und Ställe ausdrücklich ausgeklammert.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Häusliches Inventar nach Räumen erfassen (Priority: P1)

Die Vertrauensperson legt unter „4. Häusliches Inventar“ Räume an, etwa „Wohnzimmer“, „Küche“
und zweimal ein Kinderzimmer („Kinderzimmer Anna“, „Kinderzimmer Ben“), und ordnet jede
Position einem Raum zu. VERA zeigt die Positionen je Raum mit einer Zwischensumme.

**Why this priority**: So erfasst das Altsystem das Häusliche Inventar; ohne Räume wird die
Liste bei vielen Positionen unübersichtlich, und der Versicherungsnehmer findet seine Sachen
nicht wieder.

**Independent Test**: Unter Summe 4 zwei Räume anlegen, je zwei Positionen zuordnen und prüfen,
dass Detailseite und Druckansicht die Räume mit Zwischensumme und die Summe 4 unverändert zeigen.

**Acceptance Scenarios**:

1. **Given** ein Mandat ohne Räume, **When** die Vertrauensperson unter Summe 4 einen Raum
   „Wohnzimmer“ anlegt, **Then** erscheint er als Untergruppe von „4. Häusliches Inventar“.
2. **Given** ein Raum „Kinderzimmer“, **When** ein zweiter Raum mit derselben Art und der
   Bezeichnung „Kinderzimmer Ben“ angelegt wird, **Then** gibt es beide Räume getrennt.
3. **Given** Räume, **When** eine Position angelegt oder bearbeitet wird, **Then** kann die
   Vertrauensperson einen Raum der Summe 4 wählen oder „ohne Raum“ lassen.
4. **Given** Positionen in zwei Räumen und eine ohne Raum, **Then** zeigt VERA zuerst die Räume
   in ihrer Reihenfolge, je mit Positionen und Zwischensumme, danach die Positionen ohne Raum;
   die Summe 4 ist die Summe aller Positionen wie bisher.
5. **Given** ein Raum, **When** die Vertrauensperson ihn umbenennt, **Then** behalten alle
   Positionen ihre Zuordnung.

---

### User Story 2 - Stallinventar in Ställen erfassen (Priority: P1)

Die Vertrauensperson legt unter „2a. Totes Inventar“ Ställe an, etwa „Rinderstall Nord“ und
„Schweinestall“, und ordnet Positionen wie Fressgitter, Spaltenboden oder Tränken dem Stall zu.

**Why this priority**: Viehhaltende Betriebe haben oft mehrere Ställe; das Altsystem führt das
Stallinventar je Stall.

**Independent Test**: Unter Summe 2a zwei Ställe mit verschiedenen Stallarten anlegen, Positionen
zuordnen und Anzeige sowie Zwischensummen prüfen.

**Acceptance Scenarios**:

1. **Given** Summe 2a, **When** die Vertrauensperson einen Stall der Art „Rinder“ mit der
   Bezeichnung „Rinderstall Nord“ anlegt, **Then** erscheint er als Untergruppe von
   „2a. Totes Inventar“ mit Art und Bezeichnung.
2. **Given** Ställe und Positionen ohne Stall unter 2a, **Then** zeigt VERA die Ställe mit
   Zwischensumme und danach die übrigen Positionen unter „ohne Gruppe“; Summe 2a und die
   Zwischensumme der Gruppe 2 (012) bleiben unverändert.
3. **Given** Summe 3 (Lebendes Inventar), **When** die Vertrauensperson eine Gruppe
   „Milchvieh“ (Art „Gruppe“) anlegt und Positionen zuordnet, **Then** zeigt VERA sie wie einen
   Raum mit Zwischensumme (Klärung: freie Gruppen unter jeder Summe).

---

### User Story 3 - Gruppen ordnen, verschieben und löschen (Priority: P2)

Die Vertrauensperson ändert die Reihenfolge der Räume oder Ställe, verschiebt Positionen
zwischen Gruppen und löscht nicht mehr benötigte Gruppen.

**Why this priority**: Ohne Pflege werden Gruppen nach dem ersten Anlegen schnell falsch; das
ist aber erst nach dem Erfassen (US1, US2) nötig.

**Independent Test**: Einen Raum mit Positionen löschen und prüfen, dass VERA vorher auf das
Mitlöschen hinweist und danach Raum und Positionen weg sind.

**Acceptance Scenarios**:

1. **Given** Räume mit Sortierreihenfolge, **Then** zeigt VERA sie in dieser Reihenfolge, Räume
   ohne Sortierreihenfolge danach nach Bezeichnung.
2. **Given** eine Position im Raum „Küche“, **When** sie dem Raum „Wohnzimmer“ zugeordnet wird,
   **Then** ändern sich beide Zwischensummen, Summe 4 bleibt gleich.
3. **Given** ein Raum mit drei Positionen, **When** die Vertrauensperson ihn löscht und
   den Hinweis bestätigt, dass auch die drei Positionen gelöscht werden, **Then** sind Raum und
   Positionen (mit Fotos) weg und Summe 4 ist um ihre Werte kleiner; andere Positionen bleiben.

---

### Edge Cases

- Gleiche Bezeichnung zweimal in derselben Summe: wird abgelehnt (Hinweis „Diese Bezeichnung
  gibt es unter dieser Summe schon.“), sonst sind die Gruppen beim Drucken nicht
  unterscheidbar.
- Leere Gruppe (ohne Positionen): bleibt erhalten und wird mit Zwischensumme 0,00 € angezeigt.
- Eine Position wird in eine andere Summe verschoben (010 erlaubt das): Die Zuordnung zur Gruppe
  entfällt, denn eine Gruppe gehört zu genau einer Summe.
- Gruppen unter den Einzelwerten 5 bis 7: nicht möglich, denn dort gibt es keine Positionen
  (012); VERA lehnt das ab.
- Ein Mandat wird „optierend“ (008/010): Die Umrechnung der Beträge ändert an den Gruppen
  nichts; Zwischensummen ergeben sich aus den umgerechneten Positionen. Häusliches Inventar wird
  ohnehin nie umgerechnet.
- Bestehende Mandate: Alle vorhandenen Positionen stehen ohne Gruppe; es ist keine Umstellung
  nötig.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Die Vertrauensperson MUSS je Mandat unter jeder Summe mit Positionen (1, 2a, 2b,
  2c, 3, 4) beliebig viele **Gruppen** anlegen können; unter Summe 4 heißen die vorgeschlagenen
  Arten **Räume**, unter Summe 2a **Ställe**. Unter den Einzelwerten 5 bis 7 MUSS VERA Gruppen
  ablehnen.
- **FR-002**: Eine Gruppe MUSS haben: Art, Bezeichnung (Pflicht, 1 bis 100 Zeichen, eindeutig
  innerhalb der Summe des Mandats ohne Groß-/Kleinschreibung), optional eine
  Sortierreihenfolge (wie bei Positionen, 010).
  - Raumarten: Wohnzimmer, Esszimmer, Küche, Schlafzimmer, Kinderzimmer, Jugendzimmer, Fremdenzimmer,
    Näh- und Bügelzimmer, Bad/WC, Flur/Diele,
    Arbeitszimmer, Keller, Dachboden, Garage, sonstiger Raum.
  - Stallarten: Rinder, Schweine, sonstiger Stall.
  - Unter jeder Summe mit Positionen zusätzlich die freie Art „Gruppe“ (nur Bezeichnung).
  - Beim Anlegen ist die Bezeichnung mit der Art vorbelegt und änderbar.
- **FR-003**: Eine Position MUSS optional genau einer Gruppe derselben Summe zugeordnet werden
  können. Eine Position ohne Gruppe steht „ohne Gruppe“ (unter 4 „ohne Raum“, unter 2a „ohne
  Gruppe“, weil dort Ställe und freie Gruppen gemischt sein können).
- **FR-004**: Wechselt eine Position die Summe, MUSS ihre Gruppenzuordnung entfallen.
- **FR-005**: Detailseite, Positionsliste und Druckansicht/Vorschau MÜSSEN die Positionen einer
  Summe mit Gruppen so zeigen: zuerst jede Gruppe (Sortierreihenfolge aufsteigend, dann
  Bezeichnung) mit Art, Bezeichnung, ihren Positionen (Ordnung wie 010) und Zwischensumme, danach
  die Positionen ohne Gruppe. Summen ohne Gruppen sehen aus wie bisher.
- **FR-006**: Jede Summe und die Zwischensumme der Gruppe 2 (012) MÜSSEN unverändert die
  Summe aller Positionen sein; Zwischensummen der Gruppen sind reine Anzeige.
- **FR-007**: Die Vertrauensperson MUSS eine Gruppe umbenennen, ihre Art und
  Sortierreihenfolge ändern und sie löschen können. Beim Löschen MUSS VERA nachfragen, wenn die
  Gruppe Positionen hat, und darauf hinweisen, dass alle ihre Positionen mit ihren Fotos
  mitgelöscht werden; nach der Bestätigung werden Gruppe und Positionen gelöscht und die Summe
  neu berechnet.
- **FR-008**: Gruppen MÜSSEN wie die Positionen zum Inhalt des Mandats gehören: gleiche
  Berechtigungen (nur die zuständige Vertrauensperson), gleiche Verschlüsselung, gleiche
  Historie/Protokollierung und gleiche Aufbewahrung wie Titel und Betrag der Positionen (010).
- **FR-009**: Der Export eines Mandats MUSS die Gruppen und die Zuordnung der Positionen
  enthalten.
- **FR-010**: Ein Mandat MUSS höchstens 50 Gruppen haben können (Schutz vor Missbrauch; das
  Altsystem kennt weit weniger).

### Key Entities

- **Gruppe (Raum, Stall oder freie Gruppe)**: gehört zu einem Mandat und genau einer Summe mit
  Positionen; Art,
  Bezeichnung, optional Sortierreihenfolge.
- **Position** (010): erhält eine optionale Zuordnung zu einer Gruppe derselben Summe.

## Success Criteria *(mandatory)*

- **SC-001**: Ein Häusliches Inventar mit 5 Räumen und 40 Positionen lässt sich so erfassen, dass
  jede Position im richtigen Raum steht, und die Druckansicht zeigt je Raum die richtige
  Zwischensumme (Abgleich mit dem Altsystem an mindestens einem Mandat der Sicherung).
- **SC-002**: In 100 % der Fälle ist jede Summe vor und nach dem Anlegen, Verschieben
  oder Löschen von Gruppen gleich.
- **SC-003**: Keine Position wird ohne ausdrückliche Bestätigung mit ihrer Gruppe gelöscht.
- **SC-004**: Bestehende Mandate zeigen nach der Einführung dieselben Summen und Positionen wie
  vorher.

## Assumptions

- Gruppen gibt es unter allen Summen mit Positionen (Jochen 2026-12-17); Räume und Ställe sind
  die vorgeschlagenen Arten aus dem Altsystem, sonst die freie Art „Gruppe“.
- Positionen müssen keiner Gruppe angehören („ohne Raum“), damit bestehende Mandate und kleine
  Haushalte ohne Mehraufwand bleiben.
- Die Listen der Raum- und Stallarten sind Vorschläge aus dem Altsystem; der Plan gleicht sie mit
  den Vorlagen (article_template) ab. „sonstiger Raum“ bzw. „sonstiger Stall“ deckt den Rest ab.
- Keine Positionsvorlagen je Raum oder Stall (das Altsystem schlägt je Raum Positionen vor);
  das bleibt eine mögliche Erweiterung.
- Keine Unterteilung innerhalb einer Gruppe (keine Gruppen in Gruppen).
- Sortierreihenfolge der Gruppen wie bei Positionen (010), kein Ziehen und Ablegen.

## Out of Scope

- Vorlagen mit vorgeschlagenen Positionen je Raum oder Stall. (Ergänzt durch 037: Vorlagen zum Auswählen beim Hinzufügen
  einer Position; VERA legt weiterhin keine Positionen von selbst an.)
- Gesonderte Ausweisung von Mähdreschern und Schleppern über 50.000 € beim Drucken.
- Gruppen unter den Einzelwerten 5 bis 7.

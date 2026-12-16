# Feature Specification: Gliederung der Versicherungspositionen in Gruppen

**Feature Branch**: `012-positionsgruppen`

**Created**: 2026-12-16

**Status**: Draft

**Input**: User description: "Die Versicherungspositionen werden in folgende Gruppen gegliedert:
1. Erntewerte; 2a) Totes Inventar; 2b) Totes Inventar Gewerbebetrieb; 2c) Totes Inventar
Einzelstücke; 3. Lebendes Inventar; 4. Häusliches Inventar; 5. Vorsorgeversicherung
(Einzelwert); 6. Feuerwehrkosten (Einzelwert); 7. Aufräumungs- und Rettungskosten"

## Ausgangslage

- Ein Mandat hat neun Versicherungssummen (001 FR-016). Seit 010 gehört jede Position zu genau
  einer davon; hat eine Summe Positionen, ist sie Betrag × Anzahl ihrer Positionen (010 FR-005).
- VERA zeigt die neun Summen bisher als flache Liste ohne Nummern. Die drei Summen des Toten
  Inventars stehen nebeneinander, ohne gemeinsame Zwischensumme.
- Jede Summe nimmt heute Positionen an, auch Vorsorgeversicherung und Feuerwehrkosten.
- Im Altsystem sind die Summen genauso nummeriert (Anfang der Artikelnummer: 1, 21, 22, 23, 3, 4,
  5, 6, 7). Vorsorge und Feuerwehrkosten haben dort keine Positionen, nur einen Betrag mit
  Prüfgrenzen (Analyse „Altsystem VERA: Positionsarten mit zusätzlichen Eigenschaften“).

## Clarifications

### Session 2026-12-16

- Q: Was heißt „Einzelwert“ bei Vorsorgeversicherung und Feuerwehrkosten? → offen
  (Entscheidungskarte im Projekt). Diese Fassung folgt der Empfehlung: nur ein von Hand erfasster
  Betrag, keine Positionen (FR-005). Aufräumungs- und Rettungskosten behalten Positionen, weil
  sie nicht als Einzelwert genannt sind.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Summen und Positionen in der Gliederung sehen (Priority: P1)

Die Vertrauensperson öffnet ein Mandat. Die Versicherungssummen und ihre Positionen stehen in
der Gliederung 1 bis 7; unter „2. Totes Inventar“ stehen 2a bis 2c mit einer Zwischensumme.

**Why this priority**: Die Gliederung entspricht dem Antrag und dem Altsystem; ohne sie finden
Vertrauenspersonen Summen und Positionen schwerer wieder.

**Independent Test**: Ein Mandat mit Positionen in jeder Gruppe öffnen, bearbeiten und die
Reihenfolge, Nummern und die Zwischensumme von Gruppe 2 prüfen.

**Acceptance Scenarios**:

1. **Given** ein Mandat, **When** die Detailseite geöffnet wird, **Then** stehen die Summen in
   der Reihenfolge 1, 2a, 2b, 2c, 3, 4, 5, 6, 7 mit diesen Nummern und Namen.
2. **Given** Totes Inventar 10.000 €, Gewerbebetrieb 2.000 € und Einzelstücke 60.000 €,
   **Then** zeigt „2. Totes Inventar“ die Zwischensumme 72.000,00 €.
3. **Given** Positionen in mehreren Gruppen, **Then** stehen sie im Bereich „Positionen“ unter
   ihrer Gruppe in derselben Gliederung; Gruppen ohne Positionen erscheinen dort nicht.
4. **Given** das Formular „Bearbeiten“ oder „Mandat anlegen“, **Then** stehen die Summenfelder in
   derselben Gliederung.

---

### User Story 2 - Einzelwerte ohne Positionen (Priority: P1)

Vorsorgeversicherung und Feuerwehrkosten sind Einzelwerte: Die Vertrauensperson erfasst nur
einen Betrag; Positionen gibt es dort nicht.

**Why this priority**: So vorgegeben; ein Einzelwert aus Positionen wäre fachlich falsch.

**Independent Test**: Versuchen, eine Position unter Vorsorge oder Feuerwehrkosten anzulegen
(Oberfläche und Schnittstelle); den Betrag von Hand ändern.

**Acceptance Scenarios**:

1. **Given** der Dialog „Position hinzufügen“, **Then** bietet „Versicherungssumme“ Vorsorge und
   Feuerwehrkosten nicht an.
2. **Given** eine Anfrage an den Server mit einer Position unter Vorsorge oder Feuerwehrkosten,
   **Then** wird sie abgewiesen.
3. **Given** ein Mandat, **Then** bleiben Vorsorge und Feuerwehrkosten von Hand erfassbar und
   sind mit „Einzelwert“ gekennzeichnet.

---

### Edge Cases

- Bestehende Positionen unter Vorsorge oder Feuerwehrkosten (angelegt vor 012): sie bleiben
  sichtbar mit Hinweis; sie lassen sich entfernen oder einer anderen Summe zuordnen, aber nicht
  anders ändern. Solange es sie gibt, berechnet VERA die Summe weiter aus ihnen (010 FR-005).
- Zwischensumme von Gruppe 2 bei Summen ohne Wert: fehlende Werte zählen als 0.
- Archivierte und reduzierte Mandate (004): gleiche Gliederung, nur lesend.
- Umrechnung auf optierend (008): Vorschau in derselben Gliederung; Rechenregeln unverändert.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: VERA MUSS die Versicherungssummen überall, wo alle Summen erscheinen
  (Detailseite, Bearbeiten, Anlegen, Positionen, Umrechnungsvorschau 008), in dieser Gliederung
  zeigen: 1. Erntewerte; 2. Totes Inventar mit 2a) Totes Inventar, 2b) Totes Inventar
  Gewerbebetrieb, 2c) Totes Inventar Einzelstücke; 3. Lebendes Inventar; 4. Häusliches Inventar;
  5. Vorsorgeversicherung (Einzelwert); 6. Feuerwehrkosten (Einzelwert); 7. Aufräumungs- und
  Rettungskosten.
- **FR-002**: Gruppe 2 MUSS eine Zwischensumme aus 2a bis 2c zeigen. Sie ist nur eine Anzeige,
  wird nicht gespeichert und geht nicht zusätzlich in die Gesamtsummen ein (001 FR-018).
- **FR-003**: Die Bezeichnung von Gruppe 1 MUSS „Erntewerte“ lauten.
- **FR-004**: Im Bereich „Positionen“ MÜSSEN die Positionen nach dieser Gliederung gruppiert
  sein; innerhalb einer Gruppe gilt die Reihenfolge aus 010 FR-006.
- **FR-005**: Vorsorgeversicherung und Feuerwehrkosten MÜSSEN Einzelwerte sein: Der Server weist
  neue Positionen darunter ab, ebenso das Zuordnen einer Position zu ihnen; der Betrag bleibt
  von Hand erfassbar.
- **FR-006**: Bestehende Positionen unter einem Einzelwert MÜSSEN lesbar bleiben und sich
  entfernen oder einer anderen Summe zuordnen lassen.
- **FR-007**: Die Schnittstelle MUSS die Gliederung (Nummer, Name, Obergruppe, Einzelwert) nicht
  übertragen; sie ist fest in der Oberfläche. Feldnamen der Summen bleiben unverändert.

### Key Entities

- Keine neuen Daten. Die Gliederung ist eine feste Zuordnung der neun Summen zu Nummern und
  Gruppen.

## Success Criteria *(mandatory)*

- **SC-001**: Alle Stellen mit den neun Summen zeigen dieselbe Reihenfolge und Nummern
  (automatisierte Prüfung je Seite).
- **SC-002**: Keine Position lässt sich über die Schnittstelle unter Vorsorge oder
  Feuerwehrkosten neu anlegen (Test je Summe).

## Assumptions

- Die Zwischensumme von Gruppe 2 braucht weder der Export (005) noch die SEPA-Datei (009).
- Der Export behält seine Feldnamen; die Gliederung ändert ihn nicht.

## Out of Scope

- Untergruppen innerhalb einer Summe, z. B. Räume im Häuslichen Inventar oder Ställe im Toten
  Inventar (Altsystem: Gruppen mehrfach anlegbar mit Bezeichnung); möglich als eigenes Feature.
- Erntewert-Berechnung aus Fläche, Ertrag und Preis.
- Prüfgrenzen für Einzelwerte (Vorsorge über 20 %, Feuerwehrkosten unter 5.000 €,
  Aufräumungskosten über 15 %) aus dem Altsystem; möglich als eigenes Feature.

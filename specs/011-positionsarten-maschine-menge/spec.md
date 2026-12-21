# Feature Specification: Positionsarten Maschine und Menge mit Einheit

**Feature Branch**: `011-positionsarten-maschine-menge`

**Created**: 2026-12-16

**Status**: Draft

**Input**: Analyse des Altsystems (Claude Doc „Altsystem VERA: Positionsarten mit zusätzlichen
Eigenschaften“, 2026-12-16), Vorschlag „Maschine“ und „Menge mit Einheit“ als nächste Arten;
Jochen: „ok“.

## Ausgangslage

- 010 führt Positionen je Mandat ein, mit den Arten „Allgemein“ und „Kfz“ (010 FR-010). Weitere
  Arten kommen mit neuen Versionen hinzu, ohne bestehende Positionen zu ändern.
- Im Altsystem hat jede Vorlage bis zu acht Eigenschaften als Freitext. Am häufigsten sind im
  Toten Inventar Maschinendaten (Fabrikat, Typ, Fahrgestellnummer, Baujahr, Ausführung) und
  Mengen mit Einheit (to, cbm, Liter, dt, qm, Meter, KW, „Menge“). Fässer, Silos und
  Elektromotoren haben beides: Maschinendaten und eine Menge.
- Datentypen und Pflichtfelder prüft das Altsystem nicht; VERA next prüft sie.

## Clarifications

### Session 2026-12-16

- Q: Welche Arten als Nächstes? → A (Jochen): „ok“ zum Vorschlag „Maschine“ und „Menge mit
  Einheit“.
- Q: Ist „Menge mit Einheit“ eine eigene Art oder ein Zusatz? → A (Jochen): Zusatz bei
  „Allgemein“ und „Maschine“ (FR-020).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Maschine mit Maschinendaten erfassen (Priority: P1)

Die Vertrauensperson legt unter „Totes Inventar“ eine Position der Art „Maschine“ an, z. B. einen
Mähdrescher, und erfasst Fabrikat, Typ, Fahrgestell- bzw. Seriennummer, Baujahr und Ausführung.

**Why this priority**: Maschinen machen im Toten Inventar den größten Teil der Werte aus; ohne
Fabrikat und Seriennummer lässt sich eine Maschine im Schadenfall nicht eindeutig zuordnen.

**Independent Test**: Eine Maschine mit allen Angaben anlegen, mit ungültigem Baujahr
abweisen lassen, Art auf „Allgemein“ wechseln.

**Acceptance Scenarios**:

1. **Given** eine neue Position, **When** „Maschine“ gewählt wird, **Then** erscheinen die
   Maschinenfelder; Fabrikat ist Pflicht, die übrigen sind optional.
2. **Given** eine Maschine, **When** das Baujahr vor 1900 oder nach dem laufenden Jahr liegt,
   **Then** wird es mit Begründung abgewiesen.
3. **Given** eine Maschine, **When** die Art gewechselt wird, **Then** fragt VERA nach, bevor
   die Maschinenangaben entfernt werden (010 FR-012); eine Menge bleibt erhalten, wenn die neue
   Art sie erlaubt.
4. **Given** die Liste der Positionen, **Then** zeigt eine Maschine Titel, Fabrikat und Typ.

---

### User Story 2 - Menge mit Einheit angeben (Priority: P1)

Die Vertrauensperson gibt bei einer Position der Art „Allgemein“ oder „Maschine“ eine Menge mit
Einheit an, z. B. „Heizöl, 3.000 Liter“ oder „Güllefass, 18 m³“.

**Why this priority**: Vorräte und Behälter werden im Altsystem fast immer mit Menge geführt;
ohne Einheit ist der Wert nicht nachvollziehbar.

**Independent Test**: Menge und Einheit an einer allgemeinen Position und an einer Maschine
speichern, eine Menge ohne Einheit und eine negative Menge abweisen lassen.

**Acceptance Scenarios**:

1. **Given** eine Position der Art „Allgemein“ oder „Maschine“, **When** Menge 3000 und Einheit
   „Liter“ gespeichert werden, **Then** zeigt VERA „3.000 l“ bei der Position.
2. **Given** eine Menge ohne Einheit oder eine Einheit ohne Menge, **Then** wird die Eingabe
   abgewiesen.
3. **Given** eine Position mit Menge, **Then** bleibt der Betrag der Wert je Stück; VERA
   rechnet nicht aus Menge und Preis je Einheit.
4. **Given** eine Kfz-Position, **Then** gibt es keine Menge.

---

### Edge Cases

- Menge mit mehr als drei Nachkommastellen oder 0: abgewiesen.
- Baujahr ohne Fabrikat: abgewiesen, weil Fabrikat Pflicht ist.
- Gleiche Seriennummer zweimal im selben Mandat: Hinweis, kein Abweisen (wie FIN, 010).
- Bestehende Positionen der Arten „Allgemein“ und „Kfz“ bleiben unverändert; „Allgemein“ hat
  bis zur ersten Eingabe keine Menge.
- Wechsel „Allgemein“ → „Maschine“: Menge bleibt, Fabrikat muss ergänzt werden.
- Wechsel zu „Kfz“: VERA fragt nach, bevor Menge und Maschinenangaben entfernt werden.
- Umrechnung auf optierend (010 FR-030): betrifft nur den Betrag; Menge und Maschinenangaben
  bleiben.

## Requirements *(mandatory)*

### Functional Requirements

#### Art „Maschine“

- **FR-001**: Es MUSS die Art „Maschine“ geben, zusätzlich zu „Allgemein“ und „Kfz“.
- **FR-002**: Eine Maschine MUSS haben: Fabrikat (1 bis 100 Zeichen). Optional: Typ (bis 100),
  Fahrgestell- bzw. Seriennummer (bis 30 Zeichen; Buchstaben, Ziffern, Bindestrich,
  Schrägstrich, Punkt, Leerzeichen; gespeichert in Großbuchstaben), Baujahr (ganze Zahl von
  1900 bis zum laufenden Jahr, Europe/Berlin), Ausführung (bis 200 Zeichen), Maschinenart
  (Bodenbearbeitung/Saat/Pflege, Erntemaschine, Lade- und Transportgerät, Innenwirtschaft und
  Anlagen, Werkstatt, Sonstiges). Für Texte gelten die Regeln der Mandatsfelder (001).
- **FR-003**: Die Liste der Positionen MUSS bei einer Maschine Titel, Fabrikat und Typ zeigen.
- **FR-004**: Kommt dieselbe Seriennummer mehrfach im Mandat vor, MUSS VERA einen Hinweis zeigen;
  gespeichert wird trotzdem.

#### Menge mit Einheit

- **FR-020**: Positionen der Arten „Allgemein“ und „Maschine“ MÜSSEN optional eine Menge mit
  Einheit haben können; Kfz-Positionen nicht.
- **FR-021**: Die Menge MUSS größer als 0 und höchstens 999.999.999 sein, mit höchstens drei
  Nachkommastellen. Menge und Einheit gibt es nur zusammen.
- **FR-022**: Einheiten: Tonnen (t), Doppelzentner (dt), Kilogramm (kg), Kubikmeter (m³),
  Liter (l), Quadratmeter (m²), Meter (m), Kilowatt (kW). Weitere Einheiten kommen mit einer
  neuen Version hinzu.
- **FR-023**: Die Menge beschreibt die Position; sie ändert weder Betrag noch Anzahl noch die
  Summe (010 FR-005).

#### Zusammenspiel

- **FR-030**: Art-Wechsel folgen 010 FR-012: VERA fragt nach, bevor Angaben entfernt werden,
  die die neue Art nicht hat.
- **FR-031**: Das Änderungsprotokoll MUSS Maschinenangaben und Menge wie die Kfz-Angaben
  festhalten (010 FR-008).
- **FR-032**: 004: Maschinenangaben, Menge und Einheit belegen die Versicherungssumme und gelten
  als aufbewahrungspflichtig (bis X+10), wie die Kfz-Angaben (010 FR-031).
- **FR-033**: 005: Der Export enthält Art „MASCHINE“, die Maschinenangaben sowie Menge und
  Einheit.
- **FR-034**: 008/010 FR-030: Die Umrechnung auf optierend ändert nur Beträge.

### Key Entities

- **Maschinenangaben** (Teil der Position bei Art „Maschine“): Fabrikat, Typ, Seriennummer,
  Baujahr, Ausführung, Maschinenart.
- **Menge** (Teil der Position bei „Allgemein“ und „Maschine“, optional): Wert und Einheit.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Jede Vorlage des Toten Inventars im Altsystem (Buchheim, 445 Vorlagen) lässt sich
  einer Art von VERA next ohne Verlust von Eigenschaften zuordnen; ausgenommen sind die
  Erntewert-Berechnung und die Gruppen (Out of Scope).
- **SC-002**: Eine Vertrauensperson legt eine Maschine mit Fabrikat, Typ und Seriennummer auf
  dem Mobiltelefon in unter einer Minute an.
- **SC-003**: Bestehende Positionen sind nach dem Update unverändert (automatisierte Prüfung mit
  Daten aus 010).

## Assumptions

- Fabrikat ist bei Maschinen Pflicht. Im Altsystem steht es bei fast jeder Maschine und ist beim
  Schlepper Pflicht; Pflicht je Maschinenart (z. B. Seriennummer beim Mähdrescher) gibt es nicht.
- Schlepper bleiben Kfz (Fahrzeugart Traktor/Zugmaschine), weil sie ein Kennzeichen haben.
- „kg“ ist im Altsystem angelegt, aber ungenutzt; es kommt trotzdem in die Liste.
- Die Einheit „Menge“ ohne Angabe (Hackschnitzel, Pflanzenschutzmittel) entfällt; die
  Vertrauensperson wählt eine passende Einheit oder schreibt die Menge in die Beschreibung.

## Out of Scope

- Erntewert-Berechnung (ha × dt × € bzw. m³ × €) und ihre Hinweisgrenzen.
- Gruppen für Räume und Ställe.
- Art „Einzelstück über 50.000 €“ mit Anschaffungsdaten. (Umgesetzt durch 019 ohne eigene Art:
  Einzelstück-Angaben an Positionen des Toten Inventars über der Wertgrenze der Einstellungen.)
- Übernahme von Daten aus dem Altsystem.
- Gesonderte Ausweisung von Mähdreschern oder Schleppern in Ausgaben.

# Feature Specification: Summen nur aus Positionen

**Feature Branch**: `017-summen-aus-positionen`

**Created**: 2026-12-18

**Status**: Planned

**Input**: User description: "Summen nur aus Positionen: Die Versicherungssummen 1 (Erntewerte),
2a–2c (Totes Inventar, gewerblich, Einzelstücke), 3 (Lebendes Inventar) und 4 (Häusliches
Inventar) sind nicht mehr manuell änderbar, sondern berechnen sich immer aus allen Positionen
ihrer Summe; ohne Positionen zeigen sie 0,00 €, auch nachdem die letzte Position (oder ein Raum,
eine Gruppe oder ein Gebäude mit den letzten Positionen) gelöscht wurde. Einzige Ausnahme sind die
Einzelwerte 5 bis 7 (Vorsorge, Feuerwehrkosten, Aufräumungs- und Rettungskosten), die weiter von
Hand erfasst werden. … Ändert 010 FR-005 und US1 Szenario 2 sowie das Mandatsformular aus 001."

## Clarifications

### Session 2026-12-18

- Q: Was zeigt Summe 4, wenn nach dem Löschen keine Position mehr darunter steht? → A (Jochen):
  Selbstverständlich 0,00 €.
- Q: Für welche Summen gilt das? → A (Jochen): Für alle Summen. Summen sind nicht manuell
  änderbar; sie berechnen sich aus allen Positionen ihrer Gruppe.
- Q: Was ist mit bestehenden Mandaten, deren Summen von Hand eingetragen wurden? → A (Jochen):
  So etwas war auch im Altsystem nicht möglich; eine Übernahme ist nicht nötig.
- Q: Und die Einzelwerte 5 bis 7? → A (Jochen): Sie sind die einzige Ausnahme.
- Q: Meint „Gruppe“ die Versicherungssumme (1, 2a, 2b, 2c, 3, 4)? → A: Ja; Räume und Gruppen aus
  015/016 zeigen wie bisher nur Zwischensummen.
- Q: Wie werden die Aufräumungs- und Rettungskosten bei einem neuen Mandat ohne Positionen
  behandelt? → A: 013 gilt unverändert; ohne Positionen wird auf den Höchstbetrag aus 5 und 6
  gekürzt, mit Hinweis; eingetragen werden sie nach dem Erfassen der Positionen.

## Ausgangslage

- 001 FR-016 verlangt beim Anlegen eines Mandats die neun Versicherungsbeträge als Eingabe; die
  Gesamtsummen „neu“ und „alt“ führt VERA (001 FR-018, FR-019).
- 010 FR-005: Hat eine Summe Positionen, berechnet VERA sie aus Betrag × Anzahl; ohne Positionen
  bleibt sie frei erfassbar. 010 US1 Szenario 2: Wird die letzte Position entfernt, ist die Summe
  wieder von Hand erfassbar und behält ihren letzten Wert.
- 012 FR-005: Vorsorge, Feuerwehrkosten sowie Aufräumungs- und Rettungskosten (5 bis 7) sind
  Einzelwerte ohne Positionen.
- 013: Hinweise zu den Einzelwerten, der Vorsorge-Vorschlag und der Höchstbetrag der
  Aufräumungskosten richten sich nach der Gesamtsumme bzw. den übrigen Summen.
- 009: Der Beitrag richtet sich nach der Gesamtsumme.
- Im Altsystem gab es keine Summe 1 bis 4 ohne Positionen.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Summen 1 bis 4 folgen immer den Positionen (Priority: P1)

Die Vertrauensperson erfasst, ändert und löscht Positionen. Die Summen 1 bis 4 zeigen immer die
Summe ihrer Positionen, auch 0,00 €, wenn keine mehr da ist. Sie kann diese Summen nirgends von
Hand eintragen.

**Why this priority**: Das ist der Kern des Wunsches. Eine Summe, die nach dem Löschen aller
Positionen einen alten Wert behält, versichert etwas, das es im Mandat nicht mehr gibt.

**Independent Test**: In einem Mandat Positionen unter 2a und 4 anlegen, dann alle löschen
(einzeln, über eine Gruppe und über ein Gebäude) und prüfen, dass beide Summen 0,00 € zeigen und
die Gesamtsumme entsprechend fällt.

**Acceptance Scenarios**:

1. **Given** eine Summe mit Positionen, **When** die letzte Position entfernt wird, **Then** zeigt
   die Summe 0,00 €, und die Gesamtsumme neu fällt um ihren bisherigen Wert (alt nach 001 FR-019).
2. **Given** Positionen in einem Raum, **When** der Raum mit seinen Positionen gelöscht wird und
   unter 4 keine Position mehr steht, **Then** zeigt Summe 4 0,00 € (ebenso beim Löschen einer
   Gruppe oder eines Gebäudes, 015, 016).
3. **Given** eine Position unter 2a, **When** sie in eine andere Summe verschoben wird und unter 2a
   keine mehr steht, **Then** zeigt 2a 0,00 € und die Zielsumme den Betrag der Position.
4. **Given** ein Mandat, **When** jemand für eine der Summen 1 bis 4 einen Wert übermittelt, der von
   der Summe ihrer Positionen abweicht, **Then** lehnt VERA das ab.

---

### User Story 2 - Mandatsformular ohne Eingabe der Summen 1 bis 4 (Priority: P1)

Beim Anlegen und Bearbeiten eines Mandats zeigt das Formular die Summen 1 bis 4 nur an; ein neues
Mandat zeigt dort 0,00 €. Von Hand erfasst werden nur die Einzelwerte 5 bis 7.

**Why this priority**: Ohne geändertes Formular könnte die Vertrauensperson weiter Werte
eintragen, die dann abgelehnt würden.

**Independent Test**: Neues Mandat anlegen: Summen 1 bis 4 stehen als Anzeige mit 0,00 €, die
Einzelwerte 5 bis 7 sind Eingabefelder; nach dem Speichern und Anlegen von Positionen zeigt das
Formular beim Bearbeiten die berechneten Summen.

**Acceptance Scenarios**:

1. **Given** das Formular „Neues Mandat“, **Then** zeigt es die Summen 1 bis 4 mit 0,00 € als
   Anzeige ohne Eingabefeld und die Einzelwerte 5 bis 7 als Eingabefelder.
2. **Given** ein Mandat mit Positionen, **When** die Vertrauensperson es bearbeitet, **Then** zeigt
   das Formular die Summen 1 bis 4 aus den Positionen und lässt nur die Einzelwerte ändern.
3. **Given** ein neues Mandat ohne Positionen, **Then** rechnen die Hinweise, der
   Vorsorge-Vorschlag und der Höchstbetrag der Aufräumungskosten aus 013 mit 0,00 € für die
   Summen 1 bis 4.

---

### Edge Cases

- Mandate in VERA next, deren Summen 1 bis 4 ohne Positionen von Hand eingetragen wurden, zeigen ab
  der Einführung 0,00 €; ein Übertrag der Werte findet nicht statt (Jochen 2026-12-18). Die
  Gesamtsumme neu folgt; „alt“ richtet sich nach 001 FR-019.
- Aufräumungs- und Rettungskosten (7): Der Höchstbetrag aus 013 hängt an den übrigen Summen. Fällt
  er, weil Positionen gelöscht wurden, gilt 013 (beim Öffnen des Formulars wird der Höchstbetrag
  gesetzt, gespeichert erst mit „Speichern“). Bei einem neuen Mandat ohne Positionen kürzt das
  Formular einen höheren Wert auf den Höchstbetrag aus 5 und 6 und zeigt den Hinweis aus 013; keine
  Sonderregel (bestätigt 2026-12-18). Die Aufräumungskosten werden nach den Positionen eingetragen.
- Umrechnung auf optierend (008): Umgerechnet werden die Positionen; die Summen 1 bis 4 folgen
  ihnen. Die Einzelwerte bleiben wie in 008.
- Archivierte und reduzierte Mandate (004): Ihre Summen werden wie alle anderen aus den
  Positionen gezeigt; Änderungen sind dort ohnehin nicht möglich.
- Export (005): Die Summen erscheinen wie bisher mit ihrem (berechneten) Wert.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Die Versicherungssummen 1 (Erntewerte), 2a, 2b, 2c, 3 (Lebendes Inventar) und 4
  (Häusliches Inventar) MÜSSEN immer die Summe von Betrag × Anzahl aller ihrer Positionen sein;
  ohne Positionen 0,00 €. Das ersetzt 010 FR-005 Satz 3 und 010 US1 Szenario 2.
- **FR-002**: Die Summen 1 bis 4 DÜRFEN nicht von Hand erfasst oder geändert werden. Übermittelt
  jemand dafür einen Wert, der von der Summe der Positionen abweicht, MUSS VERA die Änderung
  ablehnen.
- **FR-003**: Jede Änderung, die Positionen anlegt, ändert, verschiebt oder löscht (einzeln, mit
  einer Gruppe, einem Raum oder einem Gebäude), MUSS die betroffenen Summen und die Gesamtsummen
  (001 FR-018, FR-019) in derselben Speicherung neu berechnen.
- **FR-004**: Die Einzelwerte 5 (Vorsorge), 6 (Feuerwehrkosten) und 7 (Aufräumungs- und
  Rettungskosten) MÜSSEN weiter von Hand erfasst werden; für sie gelten 012 und 013 unverändert.
- **FR-005**: Das Mandatsformular (Anlegen und Bearbeiten) MUSS die Summen 1 bis 4 als Anzeige ohne
  Eingabefeld zeigen, beim Anlegen mit 0,00 €, und die Einzelwerte 5 bis 7 als Eingabefelder. 001
  FR-016 verlangt beim Anlegen nur noch die Einzelwerte als Eingabe. *(Geändert durch
  [033 FR-001, FR-004](../033-mandatsanlage-aushaendigung/spec.md): Beim Anlegen zeigt das Formular keine Summen.)*
- **FR-006**: Bestehende Mandate MÜSSEN ab der Einführung die Summen 1 bis 4 aus ihren Positionen
  zeigen; von Hand eingetragene Werte ohne Positionen werden nicht übernommen.
- **FR-007**: Hinweise, Vorschlag und Höchstbetrag aus 013 sowie der Beitrag aus 009 MÜSSEN mit den
  berechneten Summen arbeiten.

### Key Entities

- **Versicherungssumme 1 bis 4**: berechneter Wert aus den Positionen der Summe; keine Eingabe.
- **Einzelwert 5 bis 7**: von Hand erfasster Betrag ohne Positionen.
- **Gesamtsummen neu und alt** (001): wie bisher aus allen neun Beträgen.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In 100 % der Fälle ist jede Summe 1 bis 4 nach jeder Speicherung gleich der Summe
  ihrer Positionen, ohne Positionen 0,00 €.
- **SC-002**: In keinem Fall lässt sich eine Summe 1 bis 4 von Hand setzen.
- **SC-003**: Ein neues Mandat lässt sich ohne Eingabe der Summen 1 bis 4 anlegen; die Einzelwerte
  5 bis 7 lassen sich wie bisher erfassen.
- **SC-004**: Nach dem Löschen der letzten Position einer Summe zeigt sie in 100 % der Fälle
  0,00 €, unabhängig davon, ob einzeln, mit Gruppe, Raum oder Gebäude gelöscht wurde.

## Assumptions

- Im Betrieb gibt es noch keine Mandate mit von Hand erfassten Summen 1 bis 4 ohne Positionen; es
  gibt keinen Import aus dem Altsystem, bisher entstanden solche Werte nur in Test- und
  Entwicklungsdaten. Deshalb ist kein Übertrag nötig (Jochen 2026-12-18).
- „Gruppe“ in Jochens Antwort meint die Versicherungssumme der Positionen (1, 2a, 2b, 2c, 3, 4),
  nicht die Gruppen und Räume aus 015/016; diese gliedern nur die Positionen einer Summe und
  zeigen Zwischensummen (bestätigt 2026-12-18).
- Die Gruppe 2 (012) zeigt weiter ihre Zwischensumme aus 2a bis 2c.
- Das Anlegen eines Mandats bleibt möglich, ohne dass Positionen existieren; Positionen werden
  danach erfasst.

## Out of Scope

- Automatische Berechnung der Einzelwerte 5 bis 7 (bleibt beim Vorschlag aus 013).
- Änderungen am Beitrag aus 009 über die geänderte Gesamtsumme hinaus.

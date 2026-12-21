# Feature Specification: Netto oder brutto bei optierenden Mandaten

**Feature Branch**: `018-netto-brutto-positionen`

**Created**: 2026-12-21

**Status**: Draft

**Issue**: [#58](https://github.com/t08094a/vera-next/issues/58)

**Input**: User description: "Issue #58 „Sachwerte netto oder brutto je Position nach
Vorsteuerabzug und Nutzung erfassen“: Ergänzung zu 008 (Optierende Mandate) und 010
(Versicherungspositionen). Ob ein Sachwert netto oder brutto erfasst wird, hängt davon ab, ob der
Versicherungsnehmer für die versicherte Sache Vorsteuer gezogen hat. Pauschalierender VN: alles
brutto. Optierender VN mit Vorsteuerabzug: Gebäude, Maschinen, Geräte netto; privat genutzte
Sachen (z. B. Wohnhaus) brutto; Häusliches Inventar immer brutto (entschieden, Jochen 2026-12-18,
entspricht 008); gemischt genutzte Sachen anteilig: betrieblicher Teil netto, privater Teil
brutto. … Grenzwerte und Sätze (z. B. Umsatzsteuersätze) werden in den Einstellungen gepflegt,
nicht fest im Code."

## Clarifications

### Session 2026-12-21

- Q: Gibt die Vertrauensperson den Betrag einer Position bei einem optierenden Mandat im fertigen
  Ansatz ein, oder brutto mit Umrechnung durch VERA? → A (Jochen): Die Vertrauensperson gibt bei
  optierend den Nettowert ein. Vor der Bearbeitung bzw. der Erstellung einer neuen Version (#54)
  wird sie noch einmal ausdrücklich auf die Nettowerte hingewiesen.
- Q: Braucht jede Position die Wertart (Neuwert/Wiederbeschaffungswert oder Zeitwert)? → A
  (Jochen): Nein, außerhalb dieses Features.
- Q: Welchen Betrag gibt die Vertrauensperson bei einem optierenden Mandat für eine privat oder
  gemischt genutzte Sache ein? → A (Jochen): Betrieblich netto, privat brutto; eine gemischte
  Nutzung (anteilig) gibt es nicht.
- Q: Wie soll der Hinweis auf Nettowerte bei einem optierenden Mandat erscheinen? → A (Jochen):
  Als gut sichtbarer Hinweistext beim Bearbeiten des Mandats und im Positionsformular, ohne
  Bestätigung.
- Q: Soll die Nutzung (betrieblich/privat) je Position erfasst werden, auch bei nicht optierenden
  Mandaten? → A (Jochen): Häusliches Inventar ist immer brutto. Alle anderen Bereiche werden
  pauschal als betrieblich gewertet. Es gibt also keine Nutzung je Position; „privat“ ist das
  Häusliche Inventar.

### Session 2026-12-21 (Code-Review)

- Q: Nach Ablauf der Frist X+4 löscht 004 FR-003 „optierend“; danach fehlt bei archivierten
  Mandaten die Kennzeichnung, und netto gespeicherte Summen sehen wie brutto aus. Wie lösen? → A
  (Jochen): „Optierend“ wird wie die Versicherungssummen bis X+11 aufbewahrt (FR-008).

## Ausgangslage

- 008: Ein Mandat ist „optierend“ (Ja/Nein/keine Angabe). Ist es optierend, gelten alle Summen
  außer Häuslichem Inventar ohne Umsatzsteuer (008 FR-003). Beim Wechsel auf „Ja“ bietet VERA
  eine Umrechnung an (008 FR-004 bis FR-007); Häusliches Inventar wird nie umgerechnet
  (008 FR-006). Beim Wechsel weg von „Ja“ erscheint nur ein Hinweis (008 FR-011).
- 010 FR-030: Die Umrechnung gilt auch für die Beträge der Positionen, außer unter Häuslichem
  Inventar.
- 017: Die Summen 1 bis 4 ergeben sich immer aus ihren Positionen; das Mandatsformular weist bei
  „optierend“ darauf hin, die Einzelwerte 5 bis 7 netto einzutragen.
- Positionen werden auf der Mandatsseite im Positionsformular erfasst. Dort fehlt bisher jeder
  Hinweis, dass bei einem optierenden Mandat Nettowerte einzugeben sind, und an Positionen und
  Summen ist nicht erkennbar, ob ein Betrag netto oder brutto gilt.

| Bereich | Pauschalierender VN | Optierender VN |
|---|---|---|
| 1 bis 3 (Erntewerte, Totes Inventar 2a–2c, Lebendes Inventar) | brutto | netto |
| 4 Häusliches Inventar | brutto | brutto |
| 5 bis 7 Einzelwerte | brutto | netto |

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Hinweis auf Nettowerte bei der Bearbeitung (Priority: P1)

Bearbeitet die Vertrauensperson ein optierendes Mandat oder erfasst sie dort eine Position, sieht
sie vor der Eingabe deutlich, dass Beträge außer im Häuslichen Inventar netto (ohne
Umsatzsteuer) einzugeben sind.

**Why this priority**: Der eingegebene Betrag bildet die Versicherungssumme (017). Wer aus
Gewohnheit einen Bruttowert einträgt, versichert bei einem optierenden Mandat zu hoch; der
Hinweis verhindert das.

**Independent Test**: Optierendes Mandat öffnen, „Position hinzufügen“ wählen: Vor dem Betrag
steht der Hinweis auf Nettowerte. Summe „4. Häusliches Inventar“ wählen: Der Hinweis nennt
brutto. Bei einem nicht optierenden Mandat erscheint kein solcher Hinweis.

**Acceptance Scenarios**:

1. **Given** ein optierendes Mandat, **When** die Vertrauensperson eine Position anlegt oder
   ändert und eine Summe außer 4 wählt, **Then** steht vor dem Betrag gut sichtbar der Hinweis,
   dass der Betrag netto (ohne Umsatzsteuer) einzugeben ist.
2. **Given** ein optierendes Mandat und eine Position unter 4, **Then** sagt der Hinweis, dass
   Häusliches Inventar immer brutto (mit Umsatzsteuer) eingegeben wird.
3. **Given** das Mandatsformular (Anlage oder Bearbeitung) mit „Optierend: Ja“, **Then** steht
   der Hinweis auf Nettowerte über den Versicherungssummen; er nennt die Ausnahme Häusliches
   Inventar.
4. **Given** ein nicht optierendes Mandat (Nein oder keine Angabe), **Then** erscheint weder im
   Positionsformular noch beim Bearbeiten des Mandats ein Hinweis auf Nettowerte.
5. **Given** der Hinweis, **Then** muss die Vertrauensperson nichts bestätigen; Speichern bleibt
   wie bisher möglich.

---

### User Story 2 - Netto oder brutto an Summen und Positionen erkennen (Priority: P1)

Auf der Mandatsseite sieht die Vertrauensperson bei einem optierenden Mandat an jeder Summe und
in jeder Positionsgruppe, ob die Beträge netto oder brutto gelten.

**Why this priority**: Beim späteren Durchsehen, Ausdrucken oder Prüfen durch die Geschäftsstelle
muss klar sein, wie ein Betrag zu lesen ist.

**Independent Test**: Optierendes Mandat mit Positionen unter 2a und 4 öffnen: 2a ist als „netto“,
4 als „brutto“ gekennzeichnet, auch im Druck. Ein nicht optierendes Mandat zeigt keine solche
Kennzeichnung.

**Acceptance Scenarios**:

1. **Given** ein optierendes Mandat, **Then** zeigt die Mandatsseite bei den Summen 1 bis 3 und
   den Einzelwerten 5 bis 7 „netto“ und bei 4 „brutto“, ebenso bei den Positionsgruppen dieser
   Summen.
2. **Given** ein nicht optierendes Mandat, **Then** zeigt die Mandatsseite keine Kennzeichnung;
   alle Beträge gelten wie bisher brutto.
3. **Given** der Druck der Mandatsseite eines optierenden Mandats, **Then** enthält er die
   Kennzeichnung ebenso.

---

### Edge Cases

- Wechsel auf „optierend“: Die Umrechnung aus 008/010 FR-030 bleibt unverändert (alles außer 4
  wird umgerechnet). Nach dem Speichern erscheinen Hinweis und Kennzeichnung.
- Wechsel weg von „optierend“: wie 008 FR-011 nur der bestehende Hinweis, keine Rückrechnung;
  Hinweis auf Nettowerte und Kennzeichnung entfallen nach dem Speichern.
- „Optierend“ ohne Angabe gilt wie „Nein“: kein Hinweis, keine Kennzeichnung.
- Archivierte Mandate (004) zeigen die Kennzeichnung auf der Mandatsseite; bearbeiten lassen sie
  sich ohnehin nicht. Das gilt auch nach Ablauf der Frist X+4, weil „optierend“ erhalten bleibt
  (FR-008). Bestandsmandate gibt es noch nicht (Entwicklung), eine Nachbearbeitung entfällt.
- Eine Position wechselt im Formular zwischen einer Summe außer 4 und 4: Der Hinweis wechselt
  sofort zwischen netto und brutto.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Der Wertansatz MUSS sich pauschal aus „optierend“ und dem Bereich ergeben: bei einem
  optierenden Mandat gelten die Summen 1 bis 3, ihre Positionen und die Einzelwerte 5 bis 7 netto,
  das Häusliche Inventar (4) und seine Positionen brutto; bei einem nicht optierenden Mandat
  gilt alles brutto. Eine Angabe je Position (Nutzung) gibt es nicht.
- **FR-002**: Die Vertrauensperson gibt Beträge im Wertansatz nach FR-001 ein. VERA DARF
  eingegebene Beträge nicht umrechnen; sie bilden unverändert die Summen (017). Die Umrechnung
  beim Wechsel auf „optierend“ (008, 010 FR-030) bleibt unverändert.
- **FR-003**: Bei einem optierenden Mandat MUSS das Positionsformular vor dem Betrag einen gut
  sichtbaren Hinweis zeigen, ohne Bestätigung: bei Summen außer 4 „netto (ohne Umsatzsteuer)“,
  bei 4 „brutto (mit Umsatzsteuer)“. Der Hinweis folgt der gewählten Summe sofort.
- **FR-004**: Bei einem optierenden Mandat MUSS das Mandatsformular (Anlage und Bearbeitung,
  sobald „Optierend: Ja“ gewählt ist) über den Versicherungssummen einen gut sichtbaren Hinweis
  zeigen, dass Beträge außer im Häuslichen Inventar netto einzugeben sind; er ersetzt den
  bisherigen Optierend-Hinweis zu den Einzelwerten 5 bis 7 (017). Den Hinweis beim Beginn einer
  neuen Version bringt die Versionierung (#54); er ist nicht Teil von 018.
- **FR-005**: Bei einem optierenden Mandat MUSS die Mandatsseite (auch im Druck) an den Summen 1
  bis 7 und an den Positionsgruppen der Summen 1 bis 4 den Wertansatz nach FR-001 zeigen. Bei
  einem nicht optierenden Mandat entfällt die Kennzeichnung.
- **FR-006**: Bei einem nicht optierenden Mandat (Nein oder keine Angabe) DÜRFEN Hinweis und
  Kennzeichnung nicht erscheinen.
- **FR-007**: 018 ändert weder gespeicherte Daten noch Schnittstellen oder Export (005); die
  Aufbewahrung (004) ändert sich nur nach FR-008. Umsatzsteuersätze kommen weiter nur aus den
  Einstellungen (008 FR-012).
- **FR-008**: „Optierend“ MUSS wie die Versicherungssummen bis zum 31.12. X+10 aufbewahrt werden
  (004 FR-002), weil es bestimmt, ob die gespeicherten Summen netto oder brutto gelten; es fällt
  nicht mehr unter die Löschung ab X+4 (004 FR-003), weder im Mandat noch in den Werten des
  Änderungsprotokolls. Nach Ablauf der Frist X+4 zeigt die Mandatsseite „Optierend“ und die
  Kennzeichnung nach FR-005 weiter.

### Key Entities

- **Wertansatz**: netto oder brutto; aus „optierend“ des Mandats und dem Bereich (Häusliches
  Inventar oder nicht) abgeleitet, nie gespeichert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Bei einem optierenden Mandat sieht die Vertrauensperson in 100 % der Fälle vor der
  Eingabe eines Betrags den passenden Hinweis (netto außer 4, brutto bei 4); bei einem nicht
  optierenden nie.
- **SC-002**: Die Kennzeichnung netto/brutto auf der Mandatsseite stimmt in 100 % der Fälle mit
  FR-001 überein, auch im Druck.
- **SC-003**: Ein eingegebener Betrag zählt in 100 % der Fälle unverändert für die Summe.
- **SC-004**: Bestehende Mandate behalten nach der Einführung Daten und Summen unverändert.
- **SC-005**: Ein optierendes Mandat zeigt nach Ablauf der Frist X+4 in 100 % der Fälle
  „Optierend: Ja“ und die Kennzeichnung netto/brutto.

## Assumptions

- Die Angabe „optierend“ des Mandats bleibt die einzige Angabe zum Vorsteuerabzug.
- „Privat genutzte Sachen“ im Sinne von #58 sind das Häusliche Inventar; weitere privat oder
  gemischt genutzte Sachen außerhalb von 4 werden nicht unterschieden (Jochen 2026-12-21).
- Der Hinweis ist ein Text im Formular, kein Dialog; er braucht keine Bestätigung.

## Out of Scope

- Nutzung je Position (betrieblich/privat/gemischt) (Jochen 2026-12-21).
- Wertart je Position (Neuwert/Wiederbeschaffungswert oder Zeitwert) (Jochen 2026-12-21).
- Umrechnungshilfe brutto → netto im Positionsformular.
- Rückrechnung beim Wechsel weg von „optierend“.
- Hinweis beim Beginn einer neuen Version; kommt mit #54.
- Einzelstücke über 50.000 € mit Anschaffungsdaten und Abschreibung (#92).

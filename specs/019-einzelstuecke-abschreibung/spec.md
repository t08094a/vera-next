# Feature Specification: Einzelstücke über 50.000 € mit jährlicher Abschreibung

**Feature Branch**: `019-einzelstuecke-abschreibung`

**Created**: 2026-12-21

**Status**: Draft

**Issue**: [#92](https://github.com/t08094a/vera-next/issues/92)

**Input**: User description: "Issue #92 „Einzelstücke über 50.000 € in 2c: Angaben und jährliche
Abschreibung“: Ergänzung zu 011, 010, 013, 008/018. In 2c gibt es Einzelpositionen mit einer
Versicherungssumme über 50.000 €; sie brauchen zusätzliche Angaben und eine jährliche
Abschreibung (10 % der anfänglichen Summe je Kalenderjahr ab 1. Januar, nicht unter 50.000 €,
frei werdende Beträge in die Vorsorge, Gesamtsumme gleich). Der Versicherungsschein bleibt
unverändert; der Plan wird im Voraus berechnet. Alle Grenzwerte und Regeln in den
Einstellungen. Beispiele 1 (140.000 €) und 2 (60.000 €) exakt. …"

## Clarifications

### Session 2026-12-21

- Q: Ab wann läuft die Abschreibung? → A (Jochen): Es zählen immer volle Kalenderjahre. Im Jahr,
  in dem der Gegenstand aufgenommen wird („gültig ab“), wird nicht abgeschrieben; die ersten
  10 % gelten ab dem 01.01. des Folgejahres. Dafür ein eigenes Datum an der Position,
  vorbelegt mit dem 01.01. des Folgejahres (FR-007).
- Q: Was gilt für einen Gegenstand über der Wertgrenze, der nicht in 2c steht? → A (Jochen):
  Die Bedingungen werden auch in 2a und 2b abgefragt; trifft eine zu, weist VERA darauf hin,
  den Gegenstand nach 2c zu verschieben, ohne das Speichern zu verhindern (FR-018).
- Q: Welche Fassung der Einstellungen gilt für einen laufenden Plan? → A (Jochen): Die Fassung,
  die zum Datum der ersten Abschreibung gilt, fest für den ganzen Plan (FR-011).
- Q: Was geschieht mit Plan und Vorsorge, wenn eine Bedingung wegfällt oder der Gegenstand
  entfernt wird? → A (Jochen): Der Plan entfällt ganz; Summe 2c und Vorsorge zeigen wieder die
  erfassten Werte, auch für vergangene Stichtage (FR-019).
- Q: Mit welchen Werten prüft VERA die Vorsorge-Hinweise aus 013? → A (Jochen): Nur mit den
  erfassten Werten; die Werte zum heutigen Tag aus dem Plan lösen keinen Hinweis aus (FR-009).
- Q: Welche Werte enthält der Export an die Finanzbehörde (005)? → A (Jochen): Die erfassten
  Summen und die neuen Angaben, keinen Plan und keine Werte zum Stichtag (FR-016).

## Ausgangslage

- 2c „Totes Inventar Einzelstücke“ ist eine der Summen 1 bis 4,
  die sich immer aus ihren Positionen ergeben (017). Positionen haben die Arten „Allgemein“,
  „Kfz“ (010) und „Maschine“ (011) mit Betrag je Stück und Anzahl.
- Die Vorsorgeversicherung (Einzelwert 5) wird von Hand erfasst; 013 zeigt einen Vorschlag
  (15 %-Formel) und einen Hinweis über 20 % der Gesamtsumme.
- Bei optierenden Mandaten gilt 2c netto (018).
- Einstellungen mit Zeiträumen (gültig ab, gültig bis) gibt es für die Umsatzsteuersätze (008);
  Grenzwerte pflegt der Administrator (013 FR-010).
- Die Versionierung des Versicherungsscheins (#54), das Dokument zum Versicherungsschein (#70),
  die Druck- und PDF-Profile (#71), die Auswertungen (#84, #91) und die Einhebegebühr (#88) sind
  noch nicht umgesetzt.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Einzelstück über der Wertgrenze erfassen (Priority: P1)

Die Vertrauensperson erfasst in 2c einen Gegenstand, dessen Betrag über der Wertgrenze
(Voreinstellung 50.000 €) liegt. VERA fragt, ob er zu mehr als 50 % außerhalb des
Versicherungsbetriebs eingesetzt wird und ob er zu einer fremdarbeitenden
Bruchteilsgemeinschaft gehört. Am Mandat gibt sie an, ob der Versicherungsbetrieb gewerblich
ist. Dazu kann sie Bauart/Typ, Baujahr, polizeiliches Kennzeichen, Maschinen- bzw.
Fahrgestellnummer, Anschaffungsdatum und Preis erfassen.

**Why this priority**: Ohne diese Angaben kann VERA nicht entscheiden, ob ein Gegenstand
abgeschrieben wird.

**Independent Test**: Mandat öffnen, in 2c eine Maschine mit 140.000 € anlegen: VERA zeigt die
beiden Fragen und die zusätzlichen Angaben. Bei 50.000 € erscheinen sie nicht.

**Acceptance Scenarios**:

1. **Given** eine Position unter 2c mit Betrag je Stück über der Wertgrenze, **When** die
   Vertrauensperson sie anlegt oder ändert, **Then** fragt das Formular „Mehr als 50 %
   außerhalb des Versicherungsbetriebs eingesetzt?“ und „Gehört zu einer fremdarbeitenden
   Bruchteilsgemeinschaft?“ (je Ja/Nein) und bietet die zusätzlichen Angaben an.
2. **Given** ein Betrag genau auf oder unter der Wertgrenze, **Then** erscheinen weder Fragen
   noch zusätzliche Angaben.
6. **Given** eine Position unter 2a oder 2b mit Betrag je Stück über der Wertgrenze, **Then**
   fragt das Formular dieselben Bedingungen ab; trifft eine zu (auch „gewerblich“ am Mandat),
   zeigt es den Hinweis, dass der Gegenstand nach 2c gehört. Speichern bleibt möglich; einen
   Plan gibt es erst in 2c.
7. **Given** ein Einzelstück, **Then** ist „Erste Abschreibung zum“ mit dem 01.01. des Jahres
   nach „gültig ab“ des Mandats vorbelegt und änderbar; zulässig ist nur ein 1. Januar.
3. **Given** das Mandatsformular (Anlage oder Bearbeitung), **Then** gibt es die Angabe
   „Versicherungsbetrieb ist gewerblich“ (Ja/Nein).
4. **Given** ein optierendes Mandat, **Then** gilt der Preis netto, sonst brutto; der Hinweis
   folgt 018.
5. **Given** eine Maschine oder ein Kfz, **Then** werden vorhandene Angaben aus 010/011
   (Typ, Baujahr, Kennzeichen, Fahrgestell- bzw. Seriennummer) verwendet und nicht doppelt
   abgefragt.

---

### User Story 2 - Abschreibungsplan sehen (Priority: P1)

Trifft für ein Einzelstück über der Wertgrenze mindestens eine Bedingung zu (mehr als 50 %
außerhalb eingesetzt, fremdarbeitende Bruchteilsgemeinschaft oder gewerblicher Betrieb), zeigt
die Mandatsseite seinen Abschreibungsplan: je 1. Januar die Abschreibung, die
Versicherungssumme des Gegenstands und den kumulierten Betrag in der Vorsorge. Der Stand zum
heutigen Tag ist hervorgehoben.

**Why this priority**: Der Plan ist der Kern der Regel; Vertrauensperson und Geschäftsstelle
müssen sehen, welche Summe zu welchem Stichtag gilt.

**Independent Test**: Mandat mit Aufnahme 01.01.2021 (erste Abschreibung zum 01.01.2022) und Einzelstück 140.000 €
(gewerblich): Der Plan zeigt die Zeilen von Beispiel 1 exakt; bei 60.000 € die von Beispiel 2.

**Acceptance Scenarios**:

1. **Given** Beispiel 1 (Aufnahme 01.01.2021, 140.000 €), **Then** zeigt der Plan ab 01.01.2022
   je 14.000 € Abschreibung (126.000, 112.000, 98.000, 84.000, 70.000, 56.000 €) und ab
   01.01.2028 6.000 € (gekappt) auf 50.000 €; Vorsorge kumuliert 14.000 bis 90.000 €.
2. **Given** Beispiel 2 (Aufnahme 01.01.2021, 60.000 €), **Then** zeigt der Plan ab 01.01.2022
   6.000 € auf 54.000 € und ab 01.01.2023 4.000 € (gekappt) auf 50.000 €.
3. **Given** keine der Bedingungen trifft zu, **Then** gibt es keinen Plan; die Summe bleibt.
4. **Given** ein Stichtag, **Then** sind Summe des Gegenstands plus Vorsorge zu diesem Stichtag
   gleich der Summe ohne Abschreibung plus erfasster Vorsorge; die Gesamtsumme ändert sich nicht.
5. **Given** die Vorsorge liegt zum heutigen Tag durch die Abschreibung über der Grenze aus 013
   (20 %), **Then** zeigt VERA dafür keinen Hinweis; die Hinweise und der Vorschlag aus 013
   rechnen nur mit den erfassten Werten und ändern die Abschreibung nicht.

---

### User Story 3 - Grenzwerte und Regeln in den Einstellungen pflegen (Priority: P2)

Der Administrator pflegt Wertgrenze, Anteil „außerhalb des Betriebs“, Abschreibungssatz je
Kalenderjahr und Untergrenze in den Einstellungen, jeweils mit Gültigkeitszeitraum.
Vertrauenspersonen sehen die gültigen Werte.

**Why this priority**: Vorgabe Jochen (2026-12-19): nichts fest im Code. Ohne geänderte Werte
gelten die Voreinstellungen, deshalb P2.

**Independent Test**: Als Administrator den Abschreibungssatz ab einem künftigen Datum auf 5 %
setzen: Pläne, deren erste Abschreibung in diesen Zeitraum fällt, rechnen mit 5 %, laufende
Pläne bleiben unverändert; die Änderung steht im
Änderungsverlauf.

**Acceptance Scenarios**:

1. **Given** keine Änderung, **Then** gelten Wertgrenze 50.000 €, Anteil außerhalb mehr als
   50 %, Abschreibung 10 % je Kalenderjahr, Untergrenze 50.000 €.
2. **Given** eine Änderung, **Then** verlangt sie wie die Steuersätze (008 FR-013) eine
   erneute Anmeldung, erscheint mit altem und neuem Stand im Änderungsverlauf und wird als
   Sicherheitsereignis protokolliert; Zeiträume derselben Regel überschneiden sich nicht.
3. **Given** ungültige Werte (z. B. Untergrenze über der Wertgrenze, Satz 0 % oder über 100 %),
   **Then** werden sie je Feld abgewiesen, nie still korrigiert.

---

### Edge Cases

- Aufnahme mitten im Jahr: Im Jahr der Aufnahme wird nicht abgeschrieben; die erste
  Abschreibung gilt ab dem 1. Januar des Folgejahres mit dem vollen Jahressatz (volle
  Kalenderjahre).
- Betrag genau gleich der Wertgrenze: Die Regel gilt nicht („über“). Ein Gegenstand, der durch
  die Abschreibung die Untergrenze erreicht, bleibt dort; der Plan endet.
- Fällt eine Bedingung weg (z. B. Betrieb nicht mehr gewerblich), entfällt der Plan ganz: Summe
  2c und Vorsorge zeigen wieder die erfassten Werte, auch für vergangene Stichtage (FR-019).
- Wird der Gegenstand entfernt, entfällt sein Plan ebenso; Summe 2c und Gesamtsumme sinken um
  seinen Betrag wie bei jeder entfernten Position (017), die Vorsorge zeigt die erfasste.
- Wird der Betrag des Gegenstands geändert, rechnet der Plan mit dem neuen Betrag als
  anfänglicher Versicherungssumme ab dem eingetragenen Datum „Erste Abschreibung zum“; die
  Vertrauensperson passt das Datum bei Bedarf an.
- Anzahl größer als 1: Ein Einzelstück hat die Anzahl 1; liegt der Betrag je Stück über der
  Wertgrenze und ist die Anzahl größer als 1, weist VERA das Speichern mit einem Feldfehler ab.
- Ein Gegenstand über der Wertgrenze mit einer zutreffenden Bedingung steht in 2a oder 2b:
  Hinweis „gehört nach 2c“, Speichern möglich, kein Plan (FR-018).
- Archivierte Mandate zeigen den Plan nur lesbar.
- Optierend: Plan, Abschreibung und Vorsorgebeträge gelten im Wertansatz von 2c (netto bei
  optierenden Mandaten, 018); die Kennzeichnung netto/brutto gilt auch im Plan.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Eine Position unter 2c ist ein **Einzelstück über der Wertgrenze**, wenn ihr
  Betrag je Stück über der Wertgrenze (Einstellung, Voreinstellung 50.000 €) liegt.
- **FR-002**: Für ein solches Einzelstück und für Positionen unter 2a und 2b mit Betrag je
  Stück über der Wertgrenze MUSS das Positionsformular die Angaben „mehr als
  [Anteil] außerhalb des Versicherungsbetriebs eingesetzt“ und „gehört zu einer fremdarbeitenden
  Bruchteilsgemeinschaft“ (je Ja/Nein, Voreinstellung Nein) anbieten, den Anteil aus den
  Einstellungen (Voreinstellung 50 %) im Text.
- **FR-003**: Das Mandat MUSS die Angabe „Versicherungsbetrieb ist gewerblich“ (Ja/Nein,
  Voreinstellung Nein) haben, bei der Anlage und nachträglich änderbar. Sie gilt nur für diese
  Regel; 2b bleibt unverändert.
- **FR-004**: Für ein Einzelstück MUSS das Positionsformular optional Bauart/Typ, Baujahr,
  polizeiliches Kennzeichen, Maschinen- bzw. Fahrgestellnummer, Anschaffungsdatum und Preis
  anbieten. Angaben, die die Art (Kfz 010, Maschine 011) schon hat, werden wiederverwendet.
  Der Preis gilt im Wertansatz nach 018 (netto bei optierenden Mandaten).
- **FR-005**: Ein Einzelstück MUSS die Anzahl 1 haben; sonst weist VERA das Speichern mit einem
  Feldfehler ab.
- **FR-006**: Ein Einzelstück wird **abgeschrieben**, wenn mindestens eine Angabe aus FR-002
  oder FR-003 Ja ist. Anfängliche Versicherungssumme ist sein Betrag.
- **FR-007**: Ein Einzelstück MUSS das Datum **„Erste Abschreibung zum“** haben. Es ist ein
  1. Januar (sonst Feldfehler) und vorbelegt mit dem 01.01. des Jahres nach der Aufnahme des
  Gegenstands. Aufnahme ist „gültig ab“ des Mandats; bis zur Versionierung (#54) gibt es kein
  eigenes Datum je Position. Die Vertrauensperson kann es ändern, etwa für einen später
  hinzugekommenen Gegenstand. Es
  zählen volle Kalenderjahre: im Jahr der Aufnahme keine Abschreibung, die erste ab diesem
  Datum, jede weitere ab dem 1. Januar der Folgejahre.
- **FR-008**: Jede Abschreibung MUSS den Abschreibungssatz (Einstellung, Voreinstellung 10 %)
  der anfänglichen Versicherungssumme betragen, auf volle Cent ohne Gleitkommafehler. Die
  Versicherungssumme des Gegenstands DARF die Untergrenze (Einstellung, Voreinstellung
  50.000 €) nicht unterschreiten; eine Abschreibung, die darunter führen würde, wird auf die
  Untergrenze gekappt; danach endet der Plan.
- **FR-009**: Jede Abschreibung MUSS in gleicher Höhe der Vorsorgeversicherung zugerechnet
  werden, auch über die Grenze aus 013 hinaus. Die Gesamtsumme (001 FR-018) bleibt zu jedem
  Stichtag gleich. Hinweise und Vorschlag aus 013 rechnen nur mit den erfassten Werten; die
  Werte aus dem Plan lösen keinen Hinweis aus, und 013 DARF die Abschreibung weder verhindern
  noch ändern.
- **FR-010**: Der **Abschreibungsplan** MUSS im Voraus berechnet werden: je Stichtag (1. Januar)
  Abschreibung, Versicherungssumme des Gegenstands, kumulierter Betrag in der Vorsorge,
  gekappte Abschreibungen gekennzeichnet. Summe 2c und Vorsorge zu einem beliebigen Stichtag
  ergeben sich aus den gespeicherten Werten und den Plänen aller Einzelstücke des Mandats.
- **FR-011**: Für jeden Plan gelten die Einstellungen in der Fassung, die zum Datum der ersten
  Abschreibung (FR-007) gültig ist, fest für den ganzen Plan. Eine spätere Änderung der
  Einstellungen wirkt nur auf Pläne, deren erste Abschreibung in ihren Zeitraum fällt.
- **FR-012**: Die Abschreibung DARF den Versicherungsschein nicht ändern: Gespeicherte Beträge,
  Summen und Gesamtsumme des Mandats bleiben unverändert; es entsteht weder eine neue Version
  (#54) noch ein Eintrag im Änderungsprotokoll.
- **FR-013**: Die Mandatsseite MUSS je abgeschriebenem Einzelstück den Plan zeigen und den
  Stand zum heutigen Tag (Europe/Berlin) hervorheben, dazu Summe 2c und Vorsorge zum heutigen
  Tag neben den gespeicherten Werten; auch im Druck.
- **FR-014**: Administratoren MÜSSEN Wertgrenze, Anteil außerhalb des Betriebs, Abschreibungssatz
  und Untergrenze in den Einstellungen mit Zeiträumen (gültig ab, gültig bis oder offen) pflegen
  können, wie die Steuersätze (008 FR-012, FR-013): erneute Anmeldung, Versionsprüfung,
  Änderungsverlauf mit altem und neuem Stand, Sicherheitsereignis, Feldfehler statt stiller
  Korrektur, keine Überschneidung. Vertrauenspersonen sehen die heute gültigen Werte.
- **FR-015**: Gültige Werte: Wertgrenze und Untergrenze 1 bis 999.999.999 €, Untergrenze nicht
  über der Wertgrenze; Anteil 1 % bis 99 %; Satz 0,1 % bis 100 %; Prozentwerte mit höchstens
  einer Nachkommastelle.
- **FR-016**: Die neuen Angaben (FR-002 bis FR-004) MÜSSEN im Änderungsprotokoll erscheinen wie
  die Angaben aus 010/011; sie belegen die Versicherungssumme und sind aufbewahrungspflichtig
  bis X+10 (004 FR-002). Der Export (005) enthält die erfassten Summen und die neuen Angaben
  (Bedingungen, „gewerblich“, „Erste Abschreibung zum“, Zusatzangaben), aber weder den Plan noch
  Werte zum Stichtag.
- **FR-017**: Das Abschreibungsdokument (PDF/Druck je Einzelstück) entsteht erst mit der
  Versionserstellung (#54) und den Druck- und PDF-Profilen (#70, #71); es ist nicht Teil von
  019. Ebenso übernehmen Auswertungen (#84, #91) und Einhebegebühr (#88) die Werte zum Stichtag
  in ihren eigenen Features. Der Beitragseinzug (009) rechnet mit der Gesamtsumme, die sich
  nicht ändert.
- **FR-018**: Steht eine Position mit Betrag je Stück über der Wertgrenze unter 2a oder 2b und
  ist eine Angabe aus FR-002 oder FR-003 Ja, MUSS VERA im Positionsformular und auf der
  Mandatsseite darauf hinweisen, dass der Gegenstand nach 2c gehört. Speichern bleibt möglich;
  abgeschrieben wird nur in 2c (FR-006).
- **FR-019**: Fällt eine Bedingung weg (FR-006) oder wird das Einzelstück entfernt, MUSS sein Plan
  ganz entfallen, auch für vergangene Stichtage; VERA speichert keinen erreichten Stand. Summe
  2c und Vorsorge ergeben sich dann wieder nur aus den erfassten Werten.

### Key Entities

- **Einzelstück** (Position unter 2c, Betrag je Stück über der Wertgrenze, Anzahl 1): Angaben
  „mehr als [Anteil] außerhalb eingesetzt“ und „fremdarbeitende Bruchteilsgemeinschaft“;
  optional Bauart/Typ, Baujahr, Kennzeichen, Maschinen-/Fahrgestellnummer, Anschaffungsdatum,
  Preis; „Erste Abschreibung zum“ (FR-007).
- **Mandat** (bestehend): neu „Versicherungsbetrieb ist gewerblich“.
- **Abschreibungsregeln** (Einstellungen): Wertgrenze, Anteil außerhalb, Abschreibungssatz,
  Untergrenze, je mit Zeiträumen; Version, Änderungsverlauf.
- **Abschreibungsplan** (berechnet, nicht gespeichert): je Stichtag Abschreibung (gekappt ja/nein),
  Versicherungssumme des Gegenstands, kumulierte Vorsorge.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Die Beispiele 1 und 2 aus #92 werden in 100 % der Zeilen auf den Cent genau
  berechnet und angezeigt.
- **SC-002**: Zu jedem Stichtag ist die Gesamtsumme eines Mandats mit abgeschriebenen
  Einzelstücken gleich der Gesamtsumme ohne Abschreibung (0 Abweichungen in allen Tests).
- **SC-003**: Kein gespeicherter Betrag, keine Summe und kein Eintrag im Änderungsprotokoll
  ändert sich durch den Ablauf eines Stichtags.
- **SC-004**: Jeder Grenzwert und Satz der Regel lässt sich ohne Softwareänderung in den
  Einstellungen ändern; im Code steht keiner fest (außer als Voreinstellung der Einstellungen).
- **SC-005**: Die Vertrauensperson erfasst ein Einzelstück mit allen Angaben in unter 2 Minuten.

## Assumptions

- „Gewerblich“ gilt nur für diese Regel und ändert 2b nicht.
- Der Plan wird nicht gespeichert, sondern aus gespeicherten Angaben und Einstellungen
  berechnet (FR-019).
- Die Werte zum Stichtag zeigen sich in 019 nur auf der Mandatsseite; Export (005, FR-016) und
  Beitragseinzug (009) bleiben bei den erfassten Werten.
- Einstellungen pflegt der Administrator wie Steuersätze (008) und Prüfgrenzen (013); eine
  eigene Rolle „Geschäftsstelle“ kommt mit einem späteren Feature.
- Bauart/Typ, Baujahr, Kennzeichen und Nummer folgen den Formatregeln aus 010/011.

## Out of Scope

- Abschreibungsdokument als PDF/Druck und seine Vorlage (#54, #70, #71).
- Werte zum Stichtag in Auswertungen (#84, #91) und Einhebegebühr (#88).
- Versionen des Versicherungsscheins (#54).
- Abschreibung außerhalb von 2c oder unter der Wertgrenze.

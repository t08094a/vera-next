# Feature Specification: Informationsblatt im EU-Layout

**Feature Branch**: `b-/project-thread-rske2y`

**Created**: 2026-12-29

**Status**: Draft

**Input**: Entscheidung von Jochen am 2026-12-29 auf die Frage „Soll VERA das Informationsblatt im EU-Layout selbst drucken?“: „Ja,
als eigenes Feature“, das heißt Layout und Bildzeichen, die neun Abschnitte und die Zulassungsnummer in den Einstellungen. Baut auf
Feature 041 (Anlagen zum Antrag, #72) auf.

## Clarifications

### Session 2026-12-29

Die ersten vier Antworten stammen von Jochen. Die übrigen hat Claude als **vorläufige Annahme** entschieden, Jochen bestätigt oder
ändert sie im Review.

- Q: Druckt VERA das EU-Layout selbst? → A: Ja (FR-001).
- Q: Woher kommt die Zulassungsnummer? → A: Aus den Einstellungen. Sie ist noch nicht bekannt, deshalb ist die Angabe freiwillig
  (FR-020, FR-021).
- Q: Bleibt der Nachschuss im Blatt? → A: Ja. Das betrifft den Text des Vereins, nicht VERA.
- Q: Fehlt noch etwas im Kopf? → A (Jochen im Review zu PR 197): Die Aufsichtsbehörde. Sie erhält ein eigenes Pflichtfeld und eine
  eigene Zeile unter dem Status (FR-003, FR-010).
- Q: Bleibt daneben das Produktinformationsblatt als einfacher Text? → A (vorläufig): Nein. Neue Fassungen gibt es nur im
  EU-Layout. Schon veröffentlichte Textfassungen bleiben gültig und erscheinen weiter wie bisher (FR-013).
- Q: Stehen Name, Anschrift und Mandatsnummer des Mitglieds auf dem Blatt? → A (vorläufig): Nein. Das EU-Format kennt keine Angaben
  zur Person. Welche Fassung das Mitglied erhalten hat, belegt die Empfangsbestätigung (FR-007).
- Q: Wie lang darf das Blatt sein? → A (vorläufig): VERA veröffentlicht höchstens drei Seiten, die Obergrenze der Verordnung, und
  weist darauf hin, dass zwei die Regel sind (FR-012).

## Ausgangslage

- § 4 VVG-InfoV verlangt gegenüber Verbrauchern das „Informationsblatt zu Versicherungsprodukten“ nach der
  Durchführungsverordnung (EU) 2017/1469 (im Folgenden „VO“). Sie legt Titel, Kopf, neun Überschriften in fester Reihenfolge, Bildzeichen, Farben,
  Mindestschriftgröße und Länge fest.
- VERA gibt das Produktinformationsblatt seit 041 als gegliederten Text aus, ohne Spalten und Bildzeichen.
- Der Verein hat einen Entwurf im EU-Layout. Der Text ist rechtlich noch nicht geprüft und gehört nicht in das öffentliche Repository.
- VERA kennt keine Zulassungsnummer.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Blatt pflegen (Priority: P1)

Ein Administrator füllt Kopf und neun Abschnitte aus, sieht das Blatt als Probedokument im EU-Layout an und veröffentlicht es.

**Why this priority**: Ohne Inhalt gibt es kein Blatt.

**Independent Test**: Alle Felder ausfüllen, Probedokument ansehen, veröffentlichen, ändern, erneut veröffentlichen.

**Acceptance Scenarios**:

1. **Given** kein Blatt, **When** „Produktinformationsblatt“ zum Bearbeiten geöffnet wird, **Then** stehen dort fünf Felder für den Kopf
   und neun Felder mit den Überschriften der VO, jeweils mit einem Hinweis, was hineingehört.
2. **Given** ausgefüllte Felder, **When** „Probedokument ansehen“ gewählt wird, **Then** erscheint das Blatt im EU-Layout, und nichts
   ist veröffentlicht.
3. **Given** ausgefüllte Felder und erneute Anmeldung, **When** veröffentlicht wird, **Then** gilt das Blatt sofort als neue Fassung;
   frühere bleiben lesbar.
4. **Given** ein leeres Feld oder ein Abschnitt, der Zeichen verlangt, ohne Aufzählung, **When** veröffentlicht oder das
   Probedokument verlangt wird, **Then** steht der Fehler am betroffenen Feld.
5. **Given** ein Blatt mit mehr als drei Seiten, **When** veröffentlicht wird, **Then** lehnt VERA ab und nennt den Grund; das
   Probedokument lässt sich weiter ansehen.
6. **Given** eine geltende Textfassung aus 041, **When** die Seite geöffnet wird, **Then** sagt VERA, dass sie noch nicht dem EU-Layout
   entspricht, und die Felder sind leer.

---

### User Story 2 - Blatt ausgeben (Priority: P1)

Die Vertrauensperson druckt das Informationsblatt zu einer abgeschlossenen Version, einzeln oder in einem Profil.

**Why this priority**: Das Mitglied muss das Blatt vor Vertragsschluss in der Hand haben.

**Independent Test**: Blatt veröffentlichen, Version abschließen, „Produktinformationsblatt“ einzeln ausgeben und die Seiten prüfen.

**Acceptance Scenarios**:

1. **Given** eine Version, bei deren Abschluss ein Blatt galt, **When** „Produktinformationsblatt“ ausgegeben wird, **Then** erscheint
   es im EU-Layout, ohne Angaben zum Mitglied.
2. **Given** eine Version, bei deren Abschluss eine Textfassung galt, **When** sie ausgegeben wird, **Then** erscheint der Text wie
   bisher.
3. **Given** eine Empfangsbestätigung, **Then** nennt sie das Blatt mit seinem Titel „Informationsblatt zu Versicherungsprodukten“ und
   seiner Fassung.
4. **Given** ein Schwarz-Weiß-Drucker, **Then** lassen sich Versichert, Nicht versichert und Beschränkung an der Form der Zeichen
   unterscheiden.

---

### User Story 3 - Zulassungsnummer eintragen (Priority: P2)

Ein Administrator trägt die Zulassungsnummer ein, sobald der Verein sie kennt. Danach steht sie im Kopf des Blattes.

**Why this priority**: Die VO verlangt sie nur, soweit vorhanden; das Blatt entsteht auch ohne.

**Independent Test**: Nummer speichern, Probedokument ansehen, Nummer entfernen, erneut ansehen.

**Acceptance Scenarios**:

1. **Given** keine Nummer, **Then** fehlt die Zeile im Blatt ganz, ohne Platzhalter.
2. **Given** eine erneute Anmeldung, **When** eine Nummer gespeichert wird, **Then** steht sie ab sofort in jedem ausgegebenen Blatt
   und im Änderungsverlauf der Organisation.
3. **Given** eine gespeicherte Nummer, **When** das Feld geleert und gespeichert wird, **Then** entfällt sie wieder.
4. **Given** ein anderer Administrator hat inzwischen gespeichert, **Then** weist VERA die Änderung ab und lädt den Stand.

### Edge Cases

- Kein Logo hinterlegt oder Logo nicht darstellbar: Das Blatt erscheint ohne Logo.
- Ein Abschnitt ist länger als der Rest der Seite: Er läuft auf der nächsten weiter; eine Überschrift steht nie allein am Seitenende.
- „Was ist versichert?“ ist viel länger als die rechte Spalte oder umgekehrt: Beide Spalten laufen unabhängig weiter, danach folgt
  „Wo bin ich versichert?“ unter der längeren.
- Text ohne Leerzeichen, breiter als eine Spalte: Er wird umbrochen, nicht abgeschnitten.
- Ein Blatt mit drei Seiten, und danach wird eine Zulassungsnummer oder ein Logo hinterlegt: Die Seitenzahl ändert sich dadurch nicht.
- Veröffentlichen ohne Änderung: keine neue Fassung.

## Requirements *(mandatory)*

### Functional Requirements

#### Layout

- **FR-001**: VERA MUSS das Produktinformationsblatt nach der VO setzen: DIN A4 hochkant, Titel „Informationsblatt zu
  Versicherungsprodukten“, Kopf, Hinweis und die neun Abschnitte mit diesen Überschriften in dieser Reihenfolge: „Um welche Art von Versicherung
  handelt es sich?“, „Was ist versichert?“, „Was ist nicht versichert?“, „Gibt es Deckungsbeschränkungen?“, „Wo bin ich
  versichert?“, „Welche Verpflichtungen habe ich?“, „Wann und wie zahle ich?“, „Wann beginnt und endet die Deckung?“, „Wie kann
  ich den Vertrag kündigen?“.
- **FR-002**: „Was ist versichert?“ MUSS links stehen, „Was ist nicht versichert?“ und darunter „Gibt es Deckungsbeschränkungen?“
  rechts daneben. Alle übrigen Abschnitte gehen über die ganze Breite.
- **FR-003**: Unter dem Titel MÜSSEN „Unternehmen:“ mit Name, Sitz und Mitgliedstaat, der aufsichtsrechtliche Status, „Aufsichtsbehörde:“ mit Name und Anschrift, die Zulassungsnummer
  (soweit gespeichert) und „Produkt:“ stehen, danach hervorgehoben der Hinweis auf die vollständigen Informationen. Ist ein Logo
  für den Versicherungsschein hinterlegt, MUSS es rechts neben dem Titel stehen.
- **FR-004**: Jeder Abschnitt außer dem ersten MUSS sein Bildzeichen tragen, weiß auf farbigem Grund: Schirm (grün), X im Dreieck
  (rot), Ausrufezeichen im Dreieck (orange), Globus (blau), Händedruck (grün), Münzen (gelb), Sanduhr (blau), Hand auf Schild
  (schwarz).
- **FR-005**: Vor jedem Punkt MUSS stehen: grünes Häkchen bei „Was ist versichert?“, rotes X bei „Was ist nicht versichert?“,
  orangefarbenes Ausrufezeichen bei „Gibt es Deckungsbeschränkungen?“, blaues Häkchen bei „Wo bin ich versichert?“, sonst ein
  neutraler Punkt. Zusätzliche, wählbare Leistungen DÜRFEN kein solches Zeichen tragen, sondern den neutralen Punkt (Art. 4 Abs. 2).
- **FR-006**: Die Höhe des kleinen x MUSS überall mindestens 1,2 mm betragen. Zeichen und Bildzeichen MÜSSEN sich auch ohne Farbe
  unterscheiden.
- **FR-007**: Das Blatt DARF keine Angaben zu einem Mitglied oder Mandat enthalten. Jede Seite MUSS Fassung mit Datum und „Seite n von
  m“ nennen.
- **FR-008**: Das Blatt DARF keine aktiven Inhalte und Links haben (041 FR-004).

#### Pflegen

- **FR-010**: Administratoren MÜSSEN unter „Anlagen zum Antrag“ statt eines Textfeldes 14 Felder pflegen: Unternehmen, Status,
  Aufsichtsbehörde, Produkt, Hinweis und die neun Abschnitte. Alle sind Pflicht. Titel, Überschriften und Zeichen setzt VERA und lassen sich nicht
  ändern.
- **FR-011**: In den Abschnitten MÜSSEN Leerzeile (Absatz), `# ` (Zwischenüberschrift), `- ` (Punkt mit dem Zeichen des Abschnitts) und
  `+ ` (wählbare Zusatzleistung) wirken, sonst nichts. Die vier Abschnitte mit farbigem Zeichen MÜSSEN mindestens einen Punkt mit
  `- ` haben.
- **FR-012**: Grenzen: Unternehmen, Status und Aufsichtsbehörde je 200, Produkt 150 Zeichen, Hinweis 500 Zeichen und 10 Zeilen, je
  Abschnitt 5.000 Zeichen und 200 Zeilen, zusammen 20.000 Zeichen; die vier ersten einzeilig. Zeichenvorrat und Abweisen wie 041 FR-012. Ein Blatt mit mehr als drei Seiten
  DARF nicht veröffentlicht werden. Die Seite MUSS darauf hinweisen, dass zwei Seiten die Regel sind. Alles sind technische Grenzen
  oder Vorgaben der VO.
- **FR-013**: Für das Produktinformationsblatt DÜRFEN neue Fassungen nur aus diesen Feldern entstehen, für die übrigen Anlagen nur aus
  Text. Vorhandene Textfassungen bleiben unverändert, lesbar und gelten nach 041 FR-020 weiter.
- **FR-014**: Fassungen, erneute Anmeldung, gelesene Fassung, Tagesgrenze, Sicherheitsereignis, Rechte und Probedokument MÜSSEN gelten
  wie in 041 FR-010 bis FR-015 und FR-030 bis FR-033.
- **FR-015**: VERA DARF keine Texte eines Vereins mitliefern.

#### Zulassungsnummer

- **FR-020**: Administratoren MÜSSEN unter „Organisation“ eine freiwillige Zulassungsnummer pflegen können: höchstens 60 Zeichen,
  Buchstaben, Ziffern, Leerzeichen und `. - / ( )`, beginnend mit Buchstabe oder Ziffer. Leer heißt: keine.
- **FR-021**: Das Blatt MUSS die heute gespeicherte Nummer und das heutige Logo zeigen, wie den Namen der Organisation in 041, auch bei
  früheren Fassungen. Alles andere gehört zur Fassung.
- **FR-022**: Eine Änderung MUSS erneute Anmeldung (höchstens 5 Minuten alt) und den gelesenen Stand verlangen und Verlaufseintrag mit
  altem und neuem Wert und Sicherheitsereignis ohne Wert gemeinsam erzeugen oder gar nichts. Die
  Nummer DARF nicht in Logs, Adressen oder im Speicher des Browsers stehen.

#### Ausgeben

- **FR-030**: Einzelausgabe, Profile, Dateiname und Rechte bleiben wie in 041 FR-020 bis FR-026. Die Empfangsbestätigung MUSS eine
  Fassung im EU-Layout „Informationsblatt zu Versicherungsprodukten“ nennen, eine Textfassung weiter „Produktinformationsblatt“.

#### Bedienung

- **FR-040**: Formular und Einstellung MÜSSEN WCAG 2.2 AA erfüllen, mit der Tastatur bedienbar und ab 320 Bildpunkten Breite nutzbar
  sein.

### Key Entities

- **Blatt**: Inhalt einer Fassung des Produktinformationsblatts: fünf Angaben im Kopf und neun Abschnitte; unveränderlich.
- **Fassung**: wie in 041, enthält entweder einen Text oder ein Blatt.
- **Zulassungsnummer**: freiwillige Angabe der Organisation mit Version und letzter Änderung.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ein Abgleich mit Art. 1 bis 7 der VO (Titel, Kopf, Hinweis, Länge, Reihenfolge, Überschriften, Zeichen, Farben,
  Schriftgröße) findet keine Abweichung im Layout.
- **SC-002**: Der Entwurf des Vereins vom 2026-12-29 passt ohne Kürzung auf zwei Seiten.
- **SC-003**: Ein Administrator kann das Blatt ohne Kenntnis der VO ausfüllen: Jede fehlende Pflichtangabe meldet VERA am Feld.
- **SC-004**: Ein Blatt mit größtem Inhalt liegt am Server nach höchstens 2 Sekunden vor.
- **SC-005**: Die automatische Prüfung der Barrierefreiheit meldet auf den geänderten Seiten keine Verstöße.

## Assumptions

- Den Inhalt verantwortet der Verein. VERA prüft nicht, ob er richtig, vollständig oder verständlich ist (Art. 5 und 6 der VO).
- Grundlage sind der Wortlaut der VO und die deutsche Vorlage der EIOPA vom Dezember 2017. Der Verein lässt das fertige Blatt vor der
  Ausgabe rechtlich prüfen.
- Muss das Blatt drei Seiten haben, begründet das der Verein gegenüber der Aufsicht (Art. 3); VERA fragt nicht nach dem Grund.

## Out of Scope

- Ausgabe des Blattes vor dem Abschluss einer Version (wie 041).
- Nur-Text- oder einspaltige Darstellung für kleine Bildschirme (Art. 4 Abs. 4), Einblendungen (Abs. 5).
- Mehrere Produkte mit eigenen Blättern.
- Übernahme einer Textfassung in die neuen Felder.

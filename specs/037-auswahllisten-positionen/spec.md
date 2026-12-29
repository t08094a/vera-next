# Feature Specification: Auswahllisten für Versicherungspositionen

**Feature Branch**: `b-/project-thread-0wwahs`

**Created**: 2026-12-28

**Status**: Draft

**Issue**: [#89](https://github.com/t08094a/vera-next/issues/89)

**Input**: User description: "Issue #89: VERA bekommt gemeinsame Auswahllisten (Positionsvorlagen): vordefinierte
Versicherungspositionen je Summe und Gruppe, aus denen die Vertrauensperson auswählt. Im Altsystem kommen sie aus
dem Artikelkatalog. Bisher werden Positionen in VERA next frei erfasst. Katalog je Summe, Gruppe, Raum und Stall mit
Titel, Positionsart und vorbelegten Eigenschaften; Übernahme der Vorlagen aus dem Altsystem je Verein; Auswahl mit
Suche beim Anlegen oder freie Position; die Position merkt sich ihre Vorlage; Pflege durch Administrator bzw.
Geschäftsstelle; Änderungen wirken sofort bei allen, bestehende Positionen bleiben unverändert."

## Clarifications

### Session 2026-12-28

Jochen war nicht erreichbar. Die mit „Vorläufig“ gekennzeichneten Punkte sind Annahmen, keine Entscheidungen von Jochen; er
kann sie noch ändern.

- Q: Wer pflegt die Auswahllisten, solange es die Rolle Geschäftsstelle (#78) nicht gibt? → Vorläufig: nur Administratoren.
  Eine weitere Rolle lässt sich später ergänzen (FR-012).
- Q: Wie kommt die Liste des Altsystems in den Katalog? → Vorläufig: Ein Administrator übernimmt die mitgelieferte Liste in
  einem Schritt; der Katalog ist vorher leer (FR-016).
- Q: Verlangt jede Änderung am Katalog wie andere Einstellungen eine erneute Anmeldung? → Nein (Jochen,
  2026-12-28; R-29). Sie gälte nur fünf Minuten und würde das Einpflegen vieler Vorlagen stören; Vorlagen enthalten weder Beträge noch Mitgliederdaten, und
  Verlauf und Sicherheitsereignis halten jede Änderung fest (FR-012, FR-014).

## Ausgangslage

- Eine Vertrauensperson tippt Titel, Art, Summe und Raum jeder Position von Hand (010 bis 012, 015). Gleiche Dinge
  heißen dadurch von Mandat zu Mandat anders.
- Das Altsystem bot je Summe, Raum und Stall feste Listen an, zum Beispiel „Grubber“ unter „Bodenbearbeitung“ oder
  „Melkstand, komplett“ im Rinderstall. Die 411 Artikel dieser Liste stehen seit 024 als Tabelle in VERA, bisher nur
  für die Übernahme alter Mandate.
- 015 und 016 haben Vorlagen ausdrücklich ausgeklammert.
- Eine VERA-Instanz gehört genau einem Verein (006). Der Katalog gilt deshalb für alle Vertrauenspersonen dieser
  Instanz, und jeder Verein pflegt seinen eigenen.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Position aus der Liste anlegen (Priority: P1)

Eine Vertrauensperson nimmt den Hof eines Mitglieds auf. Sie öffnet „Position hinzufügen“, tippt „grub“, wählt
„Grubber“ und ergänzt nur noch Fabrikat und Betrag. Titel, Art, Summe und Maschinenart sind schon ausgefüllt.

**Why this priority**: Das ist der Zweck des Features: schneller erfassen und gleiche Dinge gleich benennen.

**Independent Test**: Mit einem Katalog aus wenigen Vorlagen eine Position aus der Liste anlegen und prüfen, dass die
Angaben der Vorlage übernommen sind und die Position ihre Vorlage kennt.

**Acceptance Scenarios**:

1. **Given** ein Katalog mit „Grubber“ (2a, Maschine, Bodenbearbeitung und Pflege), **When** die Vertrauensperson
   „grub“ sucht und die Vorlage wählt, **Then** sind Titel, Art, Summe und Maschinenart ausgefüllt, und alle Angaben
   bleiben änderbar.
2. **Given** eine gewählte Vorlage, **When** die Position gespeichert wird, **Then** kennt die Position ihre Vorlage,
   auch wenn Titel oder Art vorher geändert wurden.
3. **Given** eine Vorlage für den Rinderstall und ein Mandat mit genau einem Rinderstall, **When** sie gewählt wird,
   **Then** ist dieser Stall als Gruppe ausgewählt.
4. **Given** eine Vorlage für die Küche und ein Mandat ohne Küche, **When** sie gewählt wird, **Then** weist VERA darauf
   hin, dass es den Raum noch nicht gibt; die Position lässt sich trotzdem speichern.
5. **Given** ein leerer Katalog oder keine passende Vorlage, **When** die Vertrauensperson die Angaben selbst einträgt,
   **Then** entsteht wie bisher eine freie Position ohne Vorlage.

---

### User Story 2 - Katalog pflegen (Priority: P1)

Ein Administrator ergänzt die Vorlage „Melkroboter“ für den Rinderstall und zieht „Videogerät“ zurück. Ab sofort sehen
alle Vertrauenspersonen die neue Vorlage und nicht mehr die zurückgezogene.

**Why this priority**: Ohne Pflege bleibt die Liste leer oder veraltet.

**Independent Test**: Vorlage anlegen, ändern und zurückziehen und nach jedem Schritt die Liste im Positionsformular
einer Vertrauensperson neu öffnen.

**Acceptance Scenarios**:

1. **Given** ein Administrator, **When** er eine Vorlage mit Summe, Titel und Art speichert, **Then** steht sie beim
   nächsten Öffnen des Formulars in der Liste jeder Vertrauensperson.
2. **Given** Positionen aus einer Vorlage, **When** die Vorlage geändert oder zurückgezogen wird, **Then** bleiben diese
   Positionen, die Summen und die Versionen der Mandate unverändert.
3. **Given** eine zurückgezogene Vorlage, **When** der Administrator sie wieder aufnimmt, **Then** steht sie wieder in
   der Liste.
4. **Given** eine Vorlage mit gleichem Titel in derselben Summe und Gruppe, **When** eine zweite angelegt wird, **Then**
   lehnt VERA sie mit einem Hinweis am Titel ab.
5. **Given** eine Vertrauensperson, **When** sie die Pflege aufruft oder eine Vorlage ändern will, **Then** wird sie
   abgewiesen.

---

### User Story 3 - Liste des Altsystems übernehmen (Priority: P2)

Der Administrator eines Vereins füllt den leeren Katalog in einem Schritt mit der Liste des Altsystems und passt sie
danach an.

**Why this priority**: 378 Vorlagen von Hand einzutragen ist nicht zumutbar; der Katalog funktioniert aber auch ohne.

**Independent Test**: Übernahme bei leerem Katalog und ein zweites Mal ausführen, Anzahl und einzelne Vorlagen
vergleichen.

**Acceptance Scenarios**:

1. **Given** ein leerer Katalog, **When** der Administrator die Liste übernimmt, **Then** stehen 378 Vorlagen mit Summe,
   Raum oder Stall, Titel, Art und Eigenschaften im Katalog, und VERA nennt die Anzahl.
2. **Given** eine schon übernommene und danach geänderte Liste, **When** er sie erneut übernimmt, **Then** entstehen nur
   fehlende Vorlagen; geänderte und zurückgezogene bleiben, wie sie sind.

---

### User Story 4 - Übernommene Mandate mit Vorlagen verknüpfen (Priority: P3)

Eine Vertrauensperson übernimmt ein Mandat aus dem Altsystem (024). Positionen, deren Artikel im Katalog steht, kennen
danach ihre Vorlage.

**Why this priority**: Nützlich für spätere Auswertungen (#90), für das Arbeiten mit dem Mandat nicht nötig.

**Independent Test**: Katalog übernehmen, eine künstliche Datei des Altsystems importieren und die Vorlage einer Position
prüfen.

**Acceptance Scenarios**:

1. **Given** die übernommene Liste, **When** eine Datei mit dem Artikel „Grubber“ übernommen wird, **Then** kennt die
   Position die Vorlage „Grubber“.
2. **Given** ein Katalog ohne diesen Artikel, **When** dieselbe Datei übernommen wird, **Then** entsteht die Position wie
   bisher ohne Vorlage, ohne Fehler und ohne Hinweis.

### Edge Cases

- Eine Vorlage wird zurückgezogen, während eine Vertrauensperson sie im offenen Formular gewählt hat: Die Position lässt
  sich speichern und behält die Vorlage.
- Zwei Administratoren ändern dieselbe Vorlage: Die zweite Änderung wird mit dem Hinweis abgelehnt, neu zu laden.
- Der Katalog lässt sich nicht laden: Das Formular sagt das und bleibt für freie Positionen nutzbar.
- Nach der Auswahl wird eine andere Vorlage gewählt: Die Angaben der neuen ersetzen die der alten; schon eingetragener
  Betrag, Anzahl und Bemerkungen bleiben.
- Die Vertrauensperson nimmt die Auswahl zurück: Es entsteht eine freie Position; die ausgefüllten Angaben bleiben stehen.
- Das Mandat hat mehrere passende Räume (zwei Kinderzimmer): VERA wählt keinen aus und weist darauf hin.
- Ein Entwurf des Formulars (025) wird fortgesetzt: Die gewählte Vorlage ist noch gewählt.
- Eine Position aus einer Maschinen-Vorlage hat kein bekanntes Fabrikat: Die Vertrauensperson wählt die Art „Allgemein“;
  die Vorlage bleibt gemerkt.
- „Sonstiges“ steht nicht im Katalog; dafür gibt es die freie Position.

## Requirements *(mandatory)*

### Functional Requirements

**Katalog**

- <a id="fr-001"></a>**FR-001**: VERA MUSS einen Katalog von Vorlagen führen. Eine Vorlage hat Summe (1, 2a bis 2c, 3 oder
  4), wahlweise eine Raum-, Stall- oder Standardgruppenart der Summe (015, 016), Titel (1 bis 200 Zeichen), Positionsart
  (010, 011, 014) und wahlweise vorbelegte Eigenschaften: Maschinenart bei Maschinen, Fahrzeugart bei Fahrzeugen,
  Fruchtart bei Erntewerten (Pflicht), Einheit der Menge bei Allgemein und Maschinen. Beträge gehören nicht in Vorlagen.
- <a id="fr-002"></a>**FR-002**: Für Vorlagen MÜSSEN dieselben Regeln gelten wie für Positionen: Erntewerte nur unter Summe
  1 und dort nichts anderes, keine Vorlagen für die Einzelwerte 5 bis 7, Räume nur unter 4, Ställe nur unter 2a.
- <a id="fr-003"></a>**FR-003**: Unter gültigen Vorlagen DARF derselbe Titel je Summe und Gruppenart nur einmal vorkommen,
  ohne Unterschied zwischen Groß- und Kleinschreibung. Das gilt auch beim Wiederaufnehmen.
- <a id="fr-004"></a>**FR-004**: Vorlagen werden zurückgezogen und nie gelöscht, damit Positionen ihre Herkunft behalten. Eine
  zurückgezogene Vorlage lässt sich erst nach dem Wiederaufnehmen ändern. Der Katalog fasst höchstens 2.000 Vorlagen (feste Schutzgrenze).

**Auswahl**

- <a id="fr-005"></a>**FR-005**: Beim Anlegen einer Position MUSS die Vertrauensperson aus den gültigen Vorlagen wählen können,
  mit Suche nach Titel und Eingrenzung auf Summe, Raum oder Stall. Die Suche beachtet Groß- und Kleinschreibung nicht und
  findet Wortteile. Bei vielen Treffern MUSS VERA sagen, dass weitere vorhanden sind.
- <a id="fr-006"></a>**FR-006**: Eine gewählte Vorlage MUSS Titel, Art, Summe und vorbelegte Eigenschaften ausfüllen und die
  Gruppe, wenn das Mandat genau eine passende hat. Hat es keine oder mehrere, MUSS VERA darauf hinweisen. Alle Angaben
  bleiben änderbar und werden wie bisher geprüft.
- <a id="fr-007"></a>**FR-007**: Eine freie Position MUSS weiterhin ohne Vorlage möglich sein, auch bei leerem oder nicht
  ladbarem Katalog.
- <a id="fr-008"></a>**FR-008**: Die Auswahl MUSS mit Tastatur und Vorleseprogramm bedienbar sein und ab 320 Bildpunkten Breite
  ohne seitliches Scrollen funktionieren (031).

**Herkunft**

- <a id="fr-009"></a>**FR-009**: Eine Position MUSS sich merken, aus welcher Vorlage sie stammt. Der Server nimmt beim Anlegen nur
  eine vorhandene Vorlage an, auch eine inzwischen zurückgezogene. Beim Ändern bleibt die Herkunft, wie sie ist.
- <a id="fr-010"></a>**FR-010**: Das Formular einer vorhandenen Position MUSS den heutigen Titel ihrer Vorlage nennen. Auf dem
  Versicherungsschein und im Ausdruck erscheint die Vorlage nicht.
- <a id="fr-011"></a>**FR-011**: Die Herkunft gehört zum geschützten Inhalt des Mandats. Sie ist nicht aufbewahrungspflichtig und
  entfällt bei der Kürzung (004). Der Vollexport (005) enthält sie, der Export an die Finanzbehörde nicht.

**Pflege**

- <a id="fr-012"></a>**FR-012**: Nur Administratoren DÜRFEN Vorlagen anlegen, ändern, zurückziehen, wieder aufnehmen und die Liste
  des Altsystems übernehmen; auch den Verlauf (FR-014) lesen nur sie. Vertrauenspersonen DÜRFEN den Katalog nur lesen; ohne
  Anmeldung gibt es keinen Zugriff.
- <a id="fr-013"></a>**FR-013**: Änderungen MÜSSEN beim nächsten Öffnen des Positionsformulars bei allen Vertrauenspersonen wirken.
  Bestehende Positionen, Summen, Versionen und Entwürfe DÜRFEN sich dadurch nicht ändern.
- <a id="fr-014"></a>**FR-014**: Jede Änderung am Katalog MUSS mit Zeitpunkt, Administrator, altem und neuem Wert im Verlauf stehen,
  731 Tage lang wie bei der Organisation (006), und ein Sicherheitsereignis ohne Titel erzeugen. Die Übernahme der Liste ist
  ein Eintrag mit Anzahl. Änderung, Verlauf und Ereignis entstehen gemeinsam oder gar nicht.
- <a id="fr-015"></a>**FR-015**: Eine Änderung auf veraltetem Stand MUSS abgelehnt werden, ohne etwas zu überschreiben.

**Altsystem**

- <a id="fr-016"></a>**FR-016**: Ein Administrator MUSS die mitgelieferte Liste des Altsystems in den Katalog übernehmen können. Artikel
  „Sonstiges“, Kopfzeilen und die Doppel „… 2“ der Erntewerte bleiben weg. Ein weiterer Aufruf ergänzt nur Vorlagen, die
  weder über ihre Artikelnummer noch über Summe, Gruppe und Titel vorhanden sind.
- <a id="fr-017"></a>**FR-017**: Die Übernahme eines Mandats (024) MUSS eine Position mit der Vorlage verknüpfen, die dieselbe
  Artikelnummer hat. Fehlt sie, bleibt die Position ohne Vorlage.

**Sicherheit**

- <a id="fr-018"></a>**FR-018**: Der Server MUSS jede Eingabe gegen feste Listen, Längen und erlaubte Zeichen prüfen und Fehler je Feld
  ohne den eingegebenen Wert melden. Titel DÜRFEN keine Steuerzeichen enthalten. Titel sind keine Mandatsdaten; die Pflege
  weist darauf hin, keine Namen von Mitgliedern einzutragen. Gelangt doch ein Name hinein, entfernt ihn ein Administrator,
  indem er den Titel ändert; eine zurückgezogene Vorlage nimmt er dafür wieder auf (FR-004). Zurückziehen genügt nicht, weil
  Vertrauenspersonen auch zurückgezogene Titel erhalten (FR-010).
  Der alte Titel bleibt bis zum Ablauf der 731 Tage im Verlauf, den nur Administratoren lesen (FR-012, FR-014).
- <a id="fr-019"></a>**FR-019**: Die Zahl der Änderungen am Katalog MUSS je Administrator und Tag begrenzt sein (feste
  Schutzgrenze). Beim Lesen begrenzt die Höchstzahl der Vorlagen (FR-004) den Umfang.

### Key Entities

- **Vorlage**: Summe, Gruppenart, Titel, Positionsart, vorbelegte Eigenschaften, gültig oder zurückgezogen, Artikelnummer des
  Altsystems (falls von dort), Stand.
- **Verlaufseintrag**: Zeitpunkt, Administrator, Art der Änderung, Titel der Vorlage, geänderte Felder mit altem und neuem Wert.
- **Position** (010): zusätzlich die Vorlage, aus der sie stammt.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Position „Grubber“ lässt sich mit Vorlage mit höchstens vier Eingaben anlegen: Suche, Auswahl, Fabrikat,
  Betrag.
- **SC-002**: Nach der Übernahme der Liste des Altsystems findet eine Vertrauensperson jede der 378 Vorlagen über ihren Titel.
- **SC-003**: Eine Änderung am Katalog verändert 0 bestehende Positionen, Summen und Versionen.
- **SC-004**: Bei einem Katalog mit 2.000 Vorlagen erscheinen Suchtreffer innerhalb einer Sekunde nach der Eingabe.
- **SC-005**: 100 % der Versuche, den Katalog ohne die Rolle Administrator zu ändern, werden abgewiesen.

## Assumptions

- „Je Verein“ bedeutet je Instanz: Eine Instanz gehört einem Verein (006). Die mitgelieferte Liste ist der Artikelkatalog des
  Altsystems aus 024; sie enthält keine Mitgliederdaten.
- Vorlagen haben keine Beträge, weil auch das Altsystem keine hatte.
- Schon übernommene Mandate werden nicht nachträglich verknüpft, weil ihre Artikelnummern nicht gespeichert sind. Der Abgleich
  freier Positionen gehört zu #90.
- Die Reihenfolge in der Liste ist Summe, dann Raum oder Stall, dann Titel.

## Nicht Teil dieses Features

- Vorschläge der Vertrauenspersonen und Abgleich freier Positionen (#90, umgesetzt mit [048](../048-sonstige-positionen/spec.md))
- Rolle Geschäftsstelle (#78)
- Hochladen einer eigenen Artikelliste je Verein
- Suche nach Mandaten über ihre Vorlagen und Auswertungen

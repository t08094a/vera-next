# Feature Specification: Positionsliste im Mandat filtern

**Feature Branch**: `029-positionsliste-filtern`

**Created**: 2026-12-25

**Status**: Draft

**Issue**: [#125](https://github.com/t08094a/vera-next/issues/125)

**Input**: User description: "Issue #125 „Positionsliste im Mandat filtern“. In einem großen Mandat mit
vielen Positionen lässt sich die Positionsliste mit einem Begriff eingrenzen. Filterfeld in der
Positionsliste des geöffneten Mandats, gleiche Suchregeln wie #57 (alle Wörter, Wortteile, Kennzeichen
ohne Trennzeichen); sichtbar bleiben nur passende Positionen mit ihrer Versicherungssumme und Gruppe;
Anzeige „x von y Positionen“; Summen bleiben die Summen aller Positionen; Begriff steht nicht in der
Adresse und nicht im Browser-Speicher (001 FR-004). Abgrenzung: Suche über alle eigenen Mandate ist
#57 (026), Filtern der Mandatsliste #77 (028)."

## Clarifications

### Session 2026-12-25

- Q: Was passiert, wenn der Begriff nur zum Namen eines Raums, einer Gruppe oder eines Gebäudes passt?
  → A (Jochen): Genau wie bei der Suche (026 FR-003): Solche Namen grenzen nur zusammen mit einem Wort
  aus der Position ein; „Küche“ allein findet keine Position (FR-002).
- Q: Gibt es den Filter auch in der Ansicht einer früheren, abgeschlossenen Version? → A (Jochen): Ja
  (FR-001, FR-008).
- Q: Was wird bei aktivem Filter gedruckt? → A (Jochen): Immer alle Positionen (FR-010).
- Aus Sicherheits-Checkliste und `/speckit-analyze` ergänzt (Jochen 2026-12-25): Steuerzeichen und nicht
  vergleichbare Zahlzeichen (FR-003), Fehlermeldungen und „Zurück“ im Browser (FR-015), Fundstellen als neu
  angezeigte, aber schon ausgegebene Angaben (FR-016), unveränderte Datenschutzdokumente (FR-018).

## Ausgangslage

- Die Mandatsseite zeigt alle Positionen, gegliedert nach Versicherungssumme, Gebäude und Gruppe, mit
  Zwischensummen (012, 015, 016). Ein Mandat hat höchstens 200 Positionen (010 FR-007).
- Die Ansicht einer früheren Version zeigt die Positionen als Tabelle mit Summe, Titel, Anzahl und
  Betrag (020 FR-012).
- Mandatsseite und Versionsansicht haben ein Suchfeld für Positionen (026). Es liefert eine eigene
  Trefferliste neben der Seite; die Positionsliste selbst bleibt vollständig.
- Beim Öffnen eines Mandats oder einer Version werden alle Positionen ausgegeben und der Lesezugriff
  protokolliert (001 FR-045).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Positionen eines großen Mandats eingrenzen (Priority: P1)

Die Vertrauensperson bearbeitet ein Mandat mit 150 Positionen und will nur die Fendt-Traktoren sehen.
Sie tippt „fendt“ ins Filterfeld über der Positionsliste. Es bleiben nur die passenden Positionen
stehen, jeweils unter ihrer Versicherungssumme und Gruppe, und lassen sich dort ändern.

**Why this priority**: Das ist der Kern von #125.

**Independent Test**: Ein Mandat mit Positionen unter mehreren Summen, Gebäuden und Gruppen öffnen, nach
verschiedenen Angaben filtern und sichtbare Positionen, Überschriften, Anzahl und Summen prüfen.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit 5 Positionen, davon 2 mit Hersteller „Fendt“, **When** „fendt“ eingetippt
   wird, **Then** stehen ohne weiteren Schritt nur diese 2 Positionen in der Liste, unter ihrer
   Versicherungssumme und Gruppe, und VERA nennt „2 von 5 Positionen“.
2. **Given** ein Kfz mit Kennzeichen „NEA-AB 123“, **When** „neaab123“ eingetippt wird, **Then** bleibt
   dieses Kfz stehen.
3. **Given** ein Herd im Raum „Küche“ und einer im Raum „Keller“, **When** „küche herd“ eingetippt wird,
   **Then** bleibt nur der Herd in der Küche; bei „küche“ allein bleibt keine Position.
4. **Given** ein aktiver Filter, **Then** sind Versicherungssummen und Zwischensummen dieselben wie ohne
   Filter, und VERA sagt, dass sie für alle Positionen gelten.
5. **Given** keine Position passt, **Then** sagt VERA „Keine Position passt zum Filter“ und bietet „Filter
   zurücksetzen“ an.
6. **Given** ein aktiver Filter, **When** „Filter zurücksetzen“ gewählt wird, **Then** sind alle
   Positionen wieder sichtbar, und das Filterfeld ist leer und hat den Fokus.

---

### User Story 2 - Mit aktivem Filter weiterarbeiten (Priority: P1)

Die Vertrauensperson ändert nacheinander mehrere gefilterte Positionen. Der Filter bleibt dabei stehen,
und keine Änderung verschwindet unbemerkt.

**Why this priority**: Ein Filter, der nach jeder Änderung neu eingegeben werden muss, nützt beim
Abarbeiten nichts. Eine eben gespeicherte Position, die plötzlich fehlt, sieht wie Datenverlust aus.

**Independent Test**: Filtern, eine Position ändern, eine passende und eine nicht passende anlegen, einen
Treffer der Suche öffnen, die Seite drucken.

**Acceptance Scenarios**:

1. **Given** ein aktiver Filter, **When** eine Position geändert oder gelöscht wird, **Then** bleibt der
   Filter, und Liste und Anzahl folgen dem neuen Stand.
2. **Given** ein aktiver Filter, **When** eine Position gespeichert wird, die nicht zum Filter passt,
   **Then** sagt VERA, dass sie gespeichert, aber wegen des Filters ausgeblendet ist, und bietet „Filter
   zurücksetzen“ an.
3. **Given** ein aktiver Filter, **When** ein Treffer der Suche (026) eine ausgeblendete Position öffnet,
   **Then** wird der Filter zurückgesetzt und die Position ist sichtbar und hervorgehoben.
4. **Given** ein aktiver Filter, **When** die Seite gedruckt wird, **Then** enthält der Ausdruck alle
   Positionen und weder Filterfeld noch Filterhinweise.
5. **Given** ein aktiver Filter, **Then** lassen sich Räume und Gebäude nicht verschieben, und VERA nennt
   den Grund.

---

### User Story 3 - Positionen einer früheren Version eingrenzen (Priority: P2)

Die Vertrauensperson schlägt in Version 2 nach, welche Maschinen eines Herstellers damals versichert waren.

**Why this priority**: Seltener gebraucht als in der laufenden Bearbeitung.

**Independent Test**: Eine Version abschließen, ihre Ansicht öffnen und nach Titel, Kennzeichen und interner
Bemerkung filtern.

**Acceptance Scenarios**:

1. **Given** die Ansicht einer früheren Version, **When** ein Begriff eingetippt wird, **Then** zeigt die
   Tabelle nur passende Positionen dieser Version und „x von y Positionen“.
2. **Given** ein Kfz, dessen Titel das Kennzeichen nicht enthält, **When** nach dem Kennzeichen gefiltert
   wird, **Then** nennt die Zeile die Fundstelle, z. B. „Kennzeichen: NEA-AB 123“.
3. **Given** ein Begriff, der nur in der internen Bemerkung steht, **Then** nennt die Zeile „gefunden in:
   Bemerkung intern“ ohne deren Text.

---

### User Story 4 - Keine Spuren (Priority: P1)

Der Filterbegriff, oft ein Kennzeichen, bleibt nirgends stehen.

**Why this priority**: Kennzeichen und FIN sind personenbezogene Daten; Constitution I verlangt diese Regel
von Anfang an.

**Independent Test**: Mit einem eindeutigen Markerwert filtern, danach Adresse, Verlauf, Browser-Speicher
und übertragene Daten nach ihm durchsuchen; Mandat verlassen, neu laden, abmelden.

**Acceptance Scenarios**:

1. **Given** ein Filter mit einem Markerwert, **Then** steht der Wert weder in Adresse, Verlauf und
   Browser-Speicher, noch wird er an den Server übertragen.
2. **Given** ein aktiver Filter, **When** die Vertrauensperson das Mandat verlässt, die Seite neu lädt, sich
   abmeldet oder die Sitzung endet, **Then** ist der Filter danach leer.

### Edge Cases

- Der Begriff hat nur ein Zeichen oder weder Buchstabe noch Ziffer: Die Liste bleibt vollständig, ein
  Hinweis nennt den Grund (FR-003).
- Sonderzeichen wie `*`, `%`, `(` oder `\` gelten als gewöhnliche Zeichen.
- Räume, Gruppen und Gebäude ohne passende Position, auch leere: Sie sind bei aktivem Filter ausgeblendet
  und danach wieder da (FR-005).
- Ein Mandat ohne Positionen: Es gibt kein Filterfeld; es bleibt bei „Keine Positionen erfasst“.
- Ein reduziertes Mandat (004): Gefiltert wird nur nach den noch vorhandenen Angaben.
- Ein archiviertes Mandat: Der Filter wirkt genauso, ohne Bearbeitung.
- Eine Position wird bei aktivem Filter so geändert, dass sie nicht mehr passt: Sie verschwindet mit dem
  Hinweis aus US2.
- Von der Mandatsseite in eine frühere Version und zurück: Jede Ansicht beginnt ohne Filter.
- Zwei Browserfenster: Jedes hat seinen eigenen Filter.

## Requirements *(mandatory)*

### Functional Requirements

**Filtern**

- <a id="fr-001"></a>**FR-001**: Vertrauenspersonen MÜSSEN die Positionsliste mit einem Begriff eingrenzen
  können, auf der Mandatsseite und in der Ansicht einer früheren Version, auch bei archivierten Mandaten.
  Gefiltert werden genau die Positionen, die die Ansicht zeigt. Ohne Positionen erscheint kein Filterfeld.
- <a id="fr-002"></a>**FR-002**: Eine Position MUSS genau dann passen, wenn die Suche (026) sie mit demselben
  Begriff im selben Stand dieses Mandats fände. Es gelten also 026 FR-002 bis FR-004 für durchsuchte
  Angaben, Wortteile, Schreibweisen und Kennungen. Namen von Gruppe, Raum und Gebäude grenzen nur zusammen
  mit einem Wort aus der Position ein (Jochen 2026-12-25); der Name des Versicherungsnehmers zählt nicht.
- <a id="fr-003"></a>**FR-003**: Der Begriff MUSS nach dem Entfernen äußerer Leerzeichen 2 bis 100 Zeichen
  lang sein und mindestens einen Buchstaben oder eine Ziffer enthalten (026 FR-005). Ungültig sind auch
  Steuerzeichen und Begriffe, von denen nach den Schreibregeln der Suche kein Wort übrig bleibt, z. B. nur
  Zahlzeichen, die nicht als Ziffer zählen. Bei ungültigem Begriff bleibt die Liste vollständig, und ein
  Hinweis am Feld nennt den Grund; ein leeres Feld ist kein Fehler. Kein Zeichen wirkt als Platzhalter oder
  Befehl.
- <a id="fr-004"></a>**FR-004**: Der Filter MUSS beim Tippen wirken, spätestens eine halbe Sekunde nach der
  letzten Eingabe und ohne weiteren Schritt, wie in der Mandatsliste (028 FR-004). Das Feld DARF dabei weder
  gesperrt werden noch den Fokus verlieren.

**Anzeige**

- <a id="fr-005"></a>**FR-005**: Auf der Mandatsseite MÜSSEN passende Positionen bei aktivem Filter unter
  ihrer Versicherungssumme und, falls vorhanden, ihrem Gebäude und ihrer Gruppe stehen, in unveränderter
  Reihenfolge. Summen, Gebäude und Gruppen ohne passende Position MÜSSEN ausgeblendet sein.
- <a id="fr-006"></a>**FR-006**: Bei aktivem Filter MUSS die Ansicht „x von y Positionen“ nennen; y ist die
  Anzahl aller Positionen der Ansicht. Passt keine, MUSS sie „Keine Position passt zum Filter“ sagen.
  „Keine Positionen erfasst“ DARF nur erscheinen, wenn das zutrifft. „Filter zurücksetzen“ MUSS den Filter
  mit einem Schritt leeren.
- <a id="fr-007"></a>**FR-007**: Alle angezeigten Summen und Zwischensummen MÜSSEN unabhängig vom Filter für
  alle Positionen gelten. Bei aktivem Filter MUSS die Mandatsseite das sagen.
- <a id="fr-008"></a>**FR-008**: In der Ansicht einer früheren Version MUSS eine passende Zeile die Fundstelle
  nennen, wenn der Begriff nicht im Titel steht, nach den Regeln der Trefferliste (026 FR-009): höchstens
  ein Ausschnitt von 160 Zeichen, bei der internen Bemerkung nur „gefunden in: Bemerkung intern“. Trugen
  Gruppe, Raum oder Gebäude zum Treffer bei, MUSS die Zeile auch deren Namen nennen. Auf der Mandatsseite
  entfällt die Fundstelle, weil dort alle Angaben stehen.
- <a id="fr-009"></a>**FR-009**: Filterfeld und Suchfeld (026) MÜSSEN durch Beschriftung und Anordnung klar
  unterscheidbar sein; das Filterfeld steht unmittelbar über der Positionsliste. Beide wirken unabhängig
  voneinander, mit der Ausnahme aus FR-013.
- <a id="fr-010"></a>**FR-010**: Beim Drucken MÜSSEN immer alle Positionen erscheinen, in beiden Ansichten und
  so wie ohne Filter (Jochen 2026-12-25). Filterfeld, Anzahl, Fundstellen und Filterhinweise DÜRFEN im
  Ausdruck nicht erscheinen.

**Bearbeiten bei aktivem Filter**

- <a id="fr-011"></a>**FR-011**: Der Filter MUSS erhalten bleiben, wenn Positionen, Gruppen oder Gebäude
  angelegt, geändert oder gelöscht werden; Liste und Anzahl MÜSSEN danach dem neuen Stand entsprechen.
  Offene Eingaben in einem Formular DÜRFEN durch den Filter nicht verloren gehen.
- <a id="fr-012"></a>**FR-012**: Ist etwas eben Gespeichertes wegen des Filters nicht sichtbar (Position,
  Gruppe, Raum oder Gebäude), MUSS VERA das sagen und „Filter zurücksetzen“ anbieten.
- <a id="fr-013"></a>**FR-013**: Öffnet ein Treffer der Suche oder ein Link eine Position, die der Filter
  ausblendet, MUSS VERA den Filter zurücksetzen und die Position zeigen (026 FR-011).
- <a id="fr-014"></a>**FR-014**: Räume und Gebäude DÜRFEN bei aktivem Filter nicht verschiebbar sein, weder
  durch Ziehen noch mit „Nach oben“ und „Nach unten“, weil die Nachbarn ausgeblendet sein können. VERA MUSS
  den Grund nennen. Alle übrigen Aktionen bleiben möglich; Rückfragen vor dem Löschen einer Gruppe oder
  eines Gebäudes MÜSSEN auch die ausgeblendeten Positionen zählen.

**Schutz**

- <a id="fr-015"></a>**FR-015**: Der Filterbegriff DARF weder in Adresse, Verlauf und Fehlermeldungen stehen
  noch auf dem Endgerät gespeichert, an den Server übertragen oder protokolliert werden; das Feld DARF keine frühere
  Eingabe vorschlagen. Er gilt, bis die Vertrauensperson ihn zurücksetzt oder die Ansicht verlässt. Nach
  Neuladen, Abmelden und Sitzungsende DARF er nicht mehr sichtbar sein (001 FR-004), ebenso wenig, wenn der
  Browser die Seite mit „Zurück“ aus seinem Zwischenspeicher wiederherstellt.
- <a id="fr-016"></a>**FR-016**: Das Filtern DARF keine weiteren Mandatsdaten abrufen. Es zeigt nur einen Teil
  dessen, was beim Öffnen schon ausgegeben und als Lesezugriff protokolliert wurde; ein eigener
  Protokolleintrag entfällt. Das gilt auch für die Fundstellen der Versionsansicht (FR-008): Sie zeigt diese
  Angaben sonst nicht an, hat sie aber mit der Version schon erhalten.
- <a id="fr-018"></a>**FR-018**: Aufbewahrungsübersicht, Verzeichnis der Verarbeitungstätigkeiten und
  Sicherheitsinventar bleiben unverändert, weil das Filtern nichts speichert, überträgt oder an andere
  Personen ausgibt. Ändert sich das bei der Umsetzung, MÜSSEN sie ergänzt werden.

**Bedienung**

- <a id="fr-017"></a>**FR-017**: Der Filter MUSS vollständig mit der Tastatur bedienbar sein. Die Anzahl
  passender Positionen und die Hinweise MÜSSEN für Screenreader angesagt werden, die Anzahl erst nach dem
  Ende der Eingabe und nicht je Zeichen.

### Key Entities

- **Positionsfilter**: ein Begriff je geöffneter Ansicht; wird nicht gespeichert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: In einem Mandat mit 200 Positionen findet die Vertrauensperson eine
  bestimmte Position, von der sie nur Kennzeichen oder Bezeichnung kennt, in höchstens 10 Sekunden.
- <a id="sc-002"></a>**SC-002**: Bei 200 Positionen steht die gefilterte Liste in 95 % der Fälle höchstens
  eine Sekunde nach der letzten Eingabe.
- <a id="sc-003"></a>**SC-003**: Für alle geprüften Begriffe und Positionen, darunter je ein eindeutiger Wert
  in jeder Angabe aus 026 FR-002, liefern Filter und Suche im selben Stand zu 100 % dieselben Positionen.
- <a id="sc-004"></a>**SC-004**: In 100 % der geprüften Fälle sind alle Summen mit und ohne Filter gleich, und
  der Ausdruck enthält alle Positionen.
- <a id="sc-005"></a>**SC-005**: Nach dem Filtern mit eindeutigen Markerwerten finden sich in Adresse,
  Verlauf, Browser-Speicher und übertragenen Daten 0 Vorkommen des Begriffs.

## Assumptions

- Mindest- und Höchstlänge und die Wartezeit beim Tippen sind technische Grenzen und stehen deshalb nicht in
  den Einstellungen (Jochen 2026-12-22). Fachliche Grenzwerte gibt es in diesem Feature nicht.
- Der Filter ergänzt die Suche im geöffneten Mandat und ersetzt sie nicht: Nur die Suche findet Positionen in
  früheren Versionen und führt von Treffer zu Treffer.
- Anders als in der Mandatsliste (028 FR-013) bleibt der Filter nicht bis zum Abmelden erhalten. Er gehört zu
  einem Mandat; beim nächsten könnte ein alter Begriff Positionen unbemerkt ausblenden.
- Rollen und Zugriffsrechte ändern sich nicht: Wer die Ansicht öffnen darf, sieht deren Positionen schon heute.

## Nicht Teil dieses Features

- Filtern nach Art, Summe, Betrag oder Foto und Sortieren der Positionen.
- Hervorheben des Begriffs im Text.
- Summe nur der passenden Positionen.
- Suche über mehrere Mandate oder Versionen (026) und Filtern der Mandatsliste (028).

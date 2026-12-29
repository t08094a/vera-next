# Feature Specification: Mandatsliste filtern und sortieren

**Feature Branch**: `028-mandatsliste-filtern`

**Created**: 2026-12-25

**Status**: Draft

**Issue**: [#77](https://github.com/t08094a/vera-next/issues/77)

**Geändert durch 040**: Über der Liste steht die Zahl der Mandate, deren Summen zu überprüfen sind. Diese Zahl und die Liste
der fälligen Mandate zählen zu den Abrufen nach FR-018 ([040 FR-005 und FR-013](../040-erinnerung-ueberpruefung/spec.md)).

**Input**: User description: "Issue #77 „Mandatsliste filtern“. Die Mandatsliste lässt sich filtern:
Freitextfilter über Mandatsnummer, Name, Firma, PLZ und Ort; Filter nach Status; Sortierung nach den
Spalten; Filter bleiben beim Zurückkehren zur Liste erhalten, ohne Mandatsdaten im Browser-Speicher
(001 FR-004). Kein Druck der Liste. Mandatsinhalte liegen verschlüsselt (001 R20). Abgrenzung:
Positionssuche ist #57 (026), Positionsliste im Mandat filtern ist #125, Auswertungen der
Geschäftsstelle sind #91."

## Clarifications

### Session 2026-12-25

- Q: Sollen Gesamtsumme und letzte Änderung als neue Spalten dazukommen? → A (Jochen): Ja, beide,
  angezeigt und sortierbar (FR-009, FR-011).
- Q: Welche Auswahl bietet der Statusfilter? → A (Jochen): Eine Einzelauswahl mit vier Stufen:
  „Laufende“ (Voreinstellung, wie heute „Aktive“), „Nur gekündigte“, „Archivierte“ und „Alle“
  (FR-005).
- Q: Wann wirkt der Freitextfilter? → A (Jochen): Beim Tippen, kurz nach der letzten Eingabe
  (FR-004).
- Q: Wie lange bleiben Filter, Sortierung und Seite erhalten? → A (Jochen): Bis zum Abmelden, auch
  beim Wechsel in andere Bereiche; nicht nach dem Neuladen oder Sitzungsende (FR-013).
- Zur Sortierung nach Name (Jochen): Vor- und Nachname werden getrennt erfasst (FR-022 bis FR-025).
  Ein eigenes Issue zum Aufteilen beim Import ist nicht nötig: Das Altsystem führt Firma, Vorname und
  Nachname schon getrennt; erst die Übernahme (024 FR-006) fügt sie zu einem Namen zusammen.
- Q: Was steht auf Versicherungsschein und Liste, wenn Firma und Person angegeben sind? → A (Jochen):
  Beides, „Huber GbR, Hans Huber“ (FR-023).
- Q: Gibt es schon echte Mandate mit ungeteiltem Namen? → A (Jochen): Nein, nur Testdaten. Eine
  Übergangsregel entfällt (Assumptions).
- Restrisiko der neuen Spalten von Jochen angenommen (FR-020, Assumptions).
- Beim Planen (2026-12-25): Die Mengenbegrenzung der Liste gilt mit und ohne Begriff und ist ganz vom
  Öffnen getrennt (FR-018, research R5).
- Aus der Sicherheits-Checkliste ergänzt (2026-12-25): Aufbewahrung der Ereignisse und Abrufe beim
  Tippen (FR-016), späte Antworten nach dem Abmelden (FR-017), Abrufe zugleich (FR-018), Verzeichnis der
  Verarbeitungstätigkeiten (FR-020), Entwürfe und Exportformat (FR-025), alte Testdaten (Assumptions),
  Drucken über den Browser (Nicht Teil).
- Aus der Analyse ergänzt (2026-12-25): Ansage des Ladens erst nach 1 Sekunde (FR-021), Schreibweise
  auch in der Entwurfsliste (FR-023).
- Beim Bewerten der Checkliste ergänzt (2026-12-25): Übernahme ohne Nachname und Kontoinhaber (FR-024).

## Ausgangslage

- Die Mandatsliste zeigt Mandatsnummer, Versicherungsnehmer, Ort, Gültig ab und Status, je Seite 50
  Mandate, immer nach Mandatsnummer sortiert (001 FR-023). Umschalten lässt sich nur zwischen
  „Aktive“ (einschließlich gekündigter, noch laufender Mandate) und „Archivierte“.
- Eine Vertrauensperson kann bis zu 1.000 Mandate betreuen (001 SC-004), also 20 Seiten. Wer die
  Mandatsnummer nicht kennt, muss blättern.
- Nach dem Öffnen eines Mandats beginnt die Liste wieder auf der ersten Seite bei „Aktive“.
- Mandatsinhalte sind je Mandat verschlüsselt gespeichert (001 R20). Offen gespeichert sind nur
  Verwaltungsangaben wie Mandatsnummer, Status und Zeitpunkt der letzten Änderung.
- Name und Firma stehen in einem Feld „Name“ (001 FR-016), so wie erfasst; Vor- und Nachname sind
  nicht getrennt. Der Name gehört zum Versicherungsschein und ist deshalb nur in einer offenen
  Version änderbar (020 FR-003).
- Das Altsystem führt Firma, Vorname und Nachname getrennt. Die Übernahme (024 FR-006) nimmt die
  Firma, sonst „Vorname Nachname“; ist eine Firma angegeben, geht der Name der Person verloren.
- Auf derselben Seite steht die Suche nach Positionen (026). Sie findet Positionen, nicht Mandate.
- Jeder Lesezugriff auf Mandate wird vor der Ausgabe protokolliert, ohne Mandatsdaten (001 FR-045).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ein Mandat über einen Begriff finden (Priority: P1)

Ein Mitglied ruft an. Die Vertrauensperson tippt einen Teil des Namens, den Ort, die Postleitzahl
oder die Mandatsnummer ein, und die Liste zeigt nur noch die passenden Mandate.

**Why this priority**: Das ist der Kern von #77. Bei mehreren hundert Mandaten ist Blättern der
einzige Weg, wenn die Mandatsnummer nicht bekannt ist.

**Independent Test**: Mandate mit verschiedenen Namen, Firmen, Postleitzahlen und Orten anlegen, nach
jedem Merkmal filtern und das Mandat aus der gefilterten Liste öffnen.

**Acceptance Scenarios**:

1. **Given** Mandate mehrerer Mitglieder, **When** die Vertrauensperson „huber“ eintippt, **Then**
   zeigt die Liste kurz nach der letzten Eingabe ohne weiteren Schritt nur Mandate, deren Name,
   Firma, Ort, Postleitzahl oder Mandatsnummer „huber“ enthält.
2. **Given** zwei Mitglieder Huber in verschiedenen Orten, **When** „huber ansbach“ eingetippt wird,
   **Then** bleibt nur das Mandat von Huber in Ansbach.
3. **Given** ein Mitglied „Müller“, **When** „mueller“ oder „MÜLLER“ eingetippt wird, **Then**
   erscheint das Mandat.
4. **Given** ein aktiver Filter, **Then** nennt die Liste die Anzahl der passenden Mandate und die
   Anzahl aller Mandate des gewählten Status, z. B. „12 von 340 Mandaten“.
5. **Given** kein Mandat passt, **Then** sagt VERA das und bietet „Filter zurücksetzen“ an; der Text
   unterscheidet sich vom Hinweis, dass es noch keine Mandate gibt.
6. **Given** die Vertrauensperson steht auf Seite 4, **When** sie den Filter ändert, **Then** beginnt
   die Liste wieder auf Seite 1.

---

### User Story 2 - Zur gefilterten Liste zurückkehren (Priority: P1)

Die Vertrauensperson arbeitet eine gefilterte Liste ab, zum Beispiel alle Mandate eines Ortes. Nach
jedem Mandat kehrt sie zur Liste zurück und macht dort weiter, wo sie war.

**Why this priority**: Ohne diesen Teil muss der Filter nach jedem geöffneten Mandat neu eingegeben
werden; das macht ihn für das Abarbeiten wertlos.

**Independent Test**: Filtern, sortieren, auf Seite 2 blättern, ein Mandat öffnen, zurückkehren, in
die Einstellungen wechseln, zurückkehren, abmelden und wieder anmelden.

**Acceptance Scenarios**:

1. **Given** Filter, Status, Sortierung und Seite sind gewählt, **When** die Vertrauensperson ein
   Mandat öffnet und zur Liste zurückkehrt, **Then** sind alle vier unverändert.
2. **Given** dieselbe Auswahl, **When** sie in einen anderen Bereich wechselt und zurückkehrt,
   **Then** gilt dasselbe.
3. **Given** dieselbe Auswahl, **When** sie die Seite neu lädt, sich abmeldet oder die Sitzung endet,
   **Then** gilt danach wieder die Voreinstellung.
4. **Given** ein Mandat der letzten Seite ist inzwischen archiviert und die Seite dadurch leer,
   **When** sie zurückkehrt, **Then** zeigt die Liste die letzte vorhandene Seite.

---

### User Story 3 - Nach Status eingrenzen (Priority: P2)

Die Vertrauensperson will alle gekündigten, aber noch laufenden Mandate durchgehen oder ein Mandat
finden, von dem sie nicht weiß, ob es schon archiviert ist.

**Why this priority**: Gekündigte Mandate sind heute nur beim Durchblättern erkennbar. Der
Freitextfilter nützt aber auch ohne diese Auswahl.

**Independent Test**: Je ein laufendes, gekündigtes, ausgeschlossenes und archiviertes Mandat anlegen
und jede der vier Stufen wählen.

**Acceptance Scenarios**:

1. **Given** keine Auswahl, **Then** zeigt die Liste „Laufende“, also dieselben Mandate wie heute
   „Aktive“, einschließlich gekündigter.
2. **Given** „Nur gekündigte“, **Then** zeigt die Liste nur laufende Mandate mit erfasster Kündigung
   und ihrem Vertragsende.
3. **Given** „Archivierte“, **Then** zeigt die Liste nur archivierte Mandate, auch ausgeschlossene.
4. **Given** „Alle“, **Then** zeigt die Liste laufende und archivierte Mandate, und der Status jedes
   Mandats ist als Text erkennbar.
5. **Given** ein Begriff ist eingegeben, **When** der Status gewechselt wird, **Then** bleibt der
   Begriff und wirkt auf die neue Auswahl.

---

### User Story 4 - Die Liste sortieren (Priority: P2)

Die Vertrauensperson sortiert nach Name, um alphabetisch vorzugehen, nach Gesamtsumme, um große
Mandate zu prüfen, oder nach letzter Änderung, um die zuletzt bearbeiteten zu sehen.

**Why this priority**: Ergänzt den Filter, ist aber für das Finden eines Mandats nicht nötig.

**Independent Test**: Mehr als 50 Mandate anlegen, nach jeder Spalte auf- und absteigend sortieren
und prüfen, dass die Reihenfolge über die Seiten hinweg stimmt.

**Acceptance Scenarios**:

1. **Given** keine Auswahl, **Then** ist die Liste wie heute nach Mandatsnummer aufsteigend sortiert.
2. **Given** die Liste, **When** eine Spaltenüberschrift gewählt wird, **Then** sortiert VERA
   aufsteigend, bei nochmaliger Wahl absteigend; Spalte und Richtung sind sichtbar.
3. **Given** 120 Mandate, **When** nach Name sortiert wird, **Then** gilt die Reihenfolge für alle
   Mandate, nicht nur für die gezeigte Seite.
4. **Given** die Mandate von „Anton Zeller“, „Ähren GbR“ und „Xaver Bauer“, **Then** ist die
   Reihenfolge „Ähren GbR“, „Xaver Bauer“, „Anton Zeller“.
5. **Given** eine gewählte Sortierung, **When** der Filter geändert wird, **Then** bleibt sie.

---

### User Story 5 - Nur eigene Mandate, keine Spuren (Priority: P1)

Der Filter zeigt nie mehr als die Mandatsliste bisher, und der eingegebene Name bleibt nirgends
stehen.

**Why this priority**: Der Filterbegriff ist meist der Name eines Mitglieds. Constitution I verlangt
diese Regeln von Anfang an.

**Independent Test**: Mit eindeutigen Markerwerten filtern und Adressen, Protokolle, Ereignisse,
Fehlermeldungen und Browser-Speicher nach ihnen durchsuchen; mit einem zweiten Konto nach denselben
Werten filtern.

**Acceptance Scenarios**:

1. **Given** ein Mandat einer anderen Vertrauensperson, **When** nach dessen Name oder Nummer
   gefiltert wird, **Then** erscheint weder das Mandat noch ein Hinweis darauf, auch nicht in den
   Anzahlen.
2. **Given** ein Filter mit einem Markerwert, **Then** steht der Wert nicht in Adresse, Verlauf,
   Browser-Speicher, technischem Protokoll, Ereignissen und Fehlermeldungen.
3. **Given** ein Konto ohne die Rolle Vertrauensperson, **When** es die gefilterte Liste abruft,
   **Then** wird es abgewiesen.
4. **Given** der Lesezugriff lässt sich nicht protokollieren, **Then** wird keine Liste ausgegeben.

---

### User Story 6 - Vor- und Nachname getrennt erfassen (Priority: P1)

Beim Anlegen oder Ändern eines Mandats gibt die Vertrauensperson Firma, Vorname und Nachname in
eigenen Feldern ein. Die Übernahme aus dem Altsystem füllt dieselben Felder.

**Why this priority**: Ohne getrennte Felder lässt sich nicht nach Nachnamen sortieren. Vor dem
Produktivstart geht das ohne Übergangsregel für bestehende Mandate.

**Independent Test**: Je ein Mandat mit Person, mit Firma und mit beidem anlegen und eine Datei des
Altsystems übernehmen; Mandatsseite, Versicherungsschein, Liste und Export vergleichen.

**Acceptance Scenarios**:

1. **Given** ein neues Mandat, **When** Vorname „Hans“ und Nachname „Huber“ eingegeben werden,
   **Then** erscheint „Hans Huber“ auf Mandatsseite und Versicherungsschein, und die Liste sortiert
   das Mandat unter „Huber“.
2. **Given** ein neues Mandat ohne Firma und ohne Nachname, **When** gespeichert wird, **Then** weist
   VERA die Eingabe ab und benennt die Felder.
3. **Given** eine Datei des Altsystems mit Firma, Vorname und Nachname, **When** sie übernommen wird,
   **Then** stehen alle drei Angaben unverändert in ihren Feldern.

### Edge Cases

- Der Begriff besteht nur aus einem Zeichen oder nur aus Leer- und Satzzeichen: Die Liste bleibt
  ungefiltert, ein Hinweis nennt die Mindestlänge (FR-003).
- Beim schnellen Tippen treffen Antworten in anderer Reihenfolge ein: Es gilt immer die Liste zur
  letzten Eingabe (FR-004).
- Der Begriff „123“ steckt in einer Mandatsnummer und in einer Postleitzahl: Beide Mandate
  erscheinen; die Liste zeigt beide Angaben (FR-009).
- Zwei Mandate haben denselben Namen oder dieselbe Summe: Es entscheidet die Mandatsnummer (FR-012).
- Ein Mandat hat eine offene Version: Die Liste zeigt wie die Mandatsseite deren Stand und
  kennzeichnet die Gesamtsumme als Entwurf (FR-010).
- Ein Mandat ist nicht lesbar, etwa während der Schlüsselpflege: Die übrigen erscheinen, die Liste ist
  als unvollständig gekennzeichnet (FR-014).
- Die Vertrauensperson legt bei aktivem Filter ein neues Mandat an, das nicht zum Filter passt: Es
  fehlt in der Liste; der aktive Filter und die Anzahlen sind sichtbar (FR-006, FR-007).
- Zu viele Abrufe in kurzer Zeit: VERA nennt den Grund; eine schon gezeigte Liste und das Öffnen von
  Mandaten bleiben nutzbar (FR-018).
- Zwei Browserfenster: Jedes hat seine eigene Auswahl.

## Requirements *(mandatory)*

### Functional Requirements

**Filtern**

- <a id="fr-001"></a>**FR-001**: Vertrauenspersonen MÜSSEN ihre Mandatsliste mit einem Begriff
  eingrenzen können. Er MUSS Mandatsnummer, Versicherungsnehmer (Firma, Vorname und Nachname),
  Postleitzahl und Ort berücksichtigen, jeweils in dem Stand, den die Liste zeigt. Andere Angaben,
  insbesondere Bankverbindung, Kontaktdaten und Bemerkungen, DÜRFEN NICHT berücksichtigt werden.
- <a id="fr-002"></a>**FR-002**: Ein Mandat MUSS als passend gelten, wenn jedes Wort des Begriffs in
  mindestens einer der Angaben aus FR-001 vorkommt, auch als Wortteil und in verschiedenen Angaben.
  Es gelten dieselben Schreibregeln wie bei der Positionssuche (026 FR-003): Groß- und
  Kleinschreibung sind unerheblich; „ä/ae“, „ö/oe“, „ü/ue“ und „ß/ss“ gelten als gleich.
- <a id="fr-003"></a>**FR-003**: Der Begriff MUSS nach dem Entfernen äußerer Leerzeichen 2 bis 100
  Zeichen lang sein und mindestens einen Buchstaben oder eine Ziffer enthalten. Bei einem kürzeren
  oder leeren Begriff filtert die Oberfläche nicht und nennt bei einem kürzeren die Mindestlänge. Der
  Server MUSS ungültige Begriffe, Steuerzeichen, unbekannte Angaben und unzulässige Werte für Status,
  Sortierung und Seite abweisen, Fehler am Begriff als Feldfehler und ohne ihn zu wiederholen. Kein
  Zeichen wirkt als Platzhalter oder Befehl.
- <a id="fr-004"></a>**FR-004**: Der Filter MUSS beim Tippen wirken, höchstens eine halbe Sekunde nach
  der letzten Eingabe beginnend und ohne weiteren Schritt. Es MUSS immer die Liste zur letzten Eingabe
  gezeigt werden; Antworten zu früheren Eingaben werden verworfen. Das Eingabefeld DARF dabei weder
  gesperrt werden noch den Fokus verlieren.
- <a id="fr-005"></a>**FR-005**: Der Status MUSS als Einzelauswahl wählbar sein; Begriff und Status
  wirken zusammen:
  - „Laufende“ (Voreinstellung): alle nicht archivierten Mandate, auch gekündigte
  - „Nur gekündigte“: laufende Mandate mit erfasster Kündigung
  - „Archivierte“: archivierte Mandate, auch ausgeschlossene
  - „Alle“: laufende und archivierte Mandate

  Maßgeblich ist der wirksame Status (001 FR-065). Eingeschränkte und gelöschte Mandate (004)
  erscheinen in keiner Stufe.
- <a id="fr-006"></a>**FR-006**: Die Liste MUSS bei aktivem Begriff die Anzahl der passenden Mandate
  und die Anzahl aller eigenen Mandate des gewählten Status nennen, sonst nur letztere.
- <a id="fr-007"></a>**FR-007**: Weicht Begriff oder Status von der Voreinstellung ab, MUSS das
  erkennbar sein und „Filter zurücksetzen“ beides mit einem Schritt auf die Voreinstellung bringen;
  die Sortierung bleibt. Passt kein Mandat, MUSS der Hinweis das nennen und „Filter zurücksetzen“
  anbieten. „Sie haben noch keine Mandate“ DARF nur erscheinen, wenn das zutrifft.
- <a id="fr-008"></a>**FR-008**: Mandatsfilter und Positionssuche (026) MÜSSEN auf der Seite durch
  Beschriftung und Anordnung klar unterscheidbar sein. Beide wirken unabhängig voneinander.

**Spalten und Sortierung**

- <a id="fr-009"></a>**FR-009**: Die Liste MUSS je Mandat zeigen: Mandatsnummer, Versicherungsnehmer,
  Postleitzahl und Ort, Gültig ab, Gesamtsumme, letzte Änderung (Datum) und Status, bei Kündigung oder
  Ausschluss mit dem Datum. Bankverbindung, Kontaktdaten, Straße und Bemerkungen DÜRFEN weder
  angezeigt noch an die Oberfläche übertragen werden.
- <a id="fr-010"></a>**FR-010**: Gesamtsumme ist die „Gesamte Versicherungssumme neu“ des Standes, den
  die Mandatsseite zeigt (020 FR-012). Ist das eine offene Version, MUSS die Summe als Entwurf
  gekennzeichnet sein. Letzte Änderung ist der Zeitpunkt der letzten gespeicherten Änderung am Mandat,
  in Europe/Berlin.
- <a id="fr-011"></a>**FR-011**: Die Liste MUSS nach jeder dieser Spalten auf- und absteigend
  sortierbar sein, immer nach genau einer und über alle passenden Mandate, nicht nur über die gezeigte
  Seite. Voreinstellung ist die Mandatsnummer aufsteigend.
- <a id="fr-012"></a>**FR-012**: Texte MÜSSEN alphabetisch nach deutscher Regel sortiert werden (Groß-
  und Kleinschreibung unerheblich, „ä“ wie „a“). Der Versicherungsnehmer wird nach der Firma
  sortiert, ohne Firma nach Nachname, dann Vorname; „PLZ und Ort“ nach Ort, dann Postleitzahl; der
  Status in der Reihenfolge laufend, gekündigt, ausgeschlossen, archiviert, bei gleichem Status nach
  dem Datum. Bei Gleichstand entscheidet immer die Mandatsnummer aufsteigend, damit kein Mandat beim
  Blättern fehlt oder doppelt erscheint.

**Erhalten der Auswahl**

- <a id="fr-013"></a>**FR-013**: Begriff, Status, Sortierung und Seite MÜSSEN erhalten bleiben, wenn die
  Vertrauensperson ein Mandat öffnet oder in einen anderen Bereich wechselt und zur Liste zurückkehrt.
  Die Liste selbst MUSS dabei neu geladen werden. Nach dem Neuladen der Seite, dem Abmelden oder dem
  Ende der Sitzung gilt wieder die Voreinstellung. Ändert sich Begriff, Status oder Sortierung, MUSS
  die Liste auf Seite 1 beginnen; gibt es die gemerkte Seite nicht mehr, erscheint die letzte
  vorhandene.

**Vollständigkeit**

- <a id="fr-014"></a>**FR-014**: Lässt sich ein Mandat nicht lesen, MÜSSEN die übrigen erscheinen und
  die Liste als unvollständig gekennzeichnet sein, mit der Anzahl der fehlenden Mandate. „Kein Mandat
  passt“ DARF dann nicht erscheinen. Der Betrieb erfährt davon im technischen Protokoll, nur mit der
  Kennung des Mandats. Während einer Wiederherstellung (004) ist die Liste gesperrt wie bisher.

**Schutz**

- <a id="fr-015"></a>**FR-015**: Liste und Filter MÜSSEN nur Konten mit der Rolle Vertrauensperson
  offenstehen und nur Mandate berücksichtigen, für die das Konto zuständig ist; der Server MUSS das bei
  jedem Abruf unabhängig von der Oberfläche prüfen. Inhalt und Anzahlen DÜRFEN keine Rückschlüsse auf
  fremde, eingeschränkte oder gelöschte Mandate zulassen.
- <a id="fr-016"></a>**FR-016**: Jeder Abruf MUSS vor der Ausgabe als Lesezugriff protokolliert werden,
  mit Benutzer, Zeitpunkt und den ausgegebenen Mandaten (001 FR-045), auch ohne passendes Mandat.
  Mandate, die geprüft, aber nicht ausgegeben wurden, stehen nicht im Protokoll. Ob ein Begriff gesetzt
  war, MUSS erkennbar sein, der Begriff selbst nicht. Auch Abrufe zu Zwischenständen beim Tippen werden
  protokolliert, weil ihre Mandate ausgegeben werden. Ohne Protokolleintrag DARF keine Liste ausgegeben
  werden. Die Ereignisse werden 731 Tage aufbewahrt wie alle Sicherheitsereignisse (004 FR-013).
- <a id="fr-017"></a>**FR-017**: Begriff und Mandatsdaten DÜRFEN weder in Adressen, im Verlauf, in
  technischen Protokollen, Ereignissen und Fehlermeldungen stehen noch auf dem Endgerät gespeichert
  werden; das Eingabefeld DARF keine frühere Eingabe vorschlagen. Nach Sitzungsende und Abmelden DÜRFEN
  Begriff und Liste nicht mehr sichtbar sein, auch nicht für ein anderes Konto im selben Fenster und
  nicht durch eine Antwort, die erst danach eintrifft.
- <a id="fr-018"></a>**FR-018**: Abrufe der Liste, mit und ohne Begriff, MÜSSEN je Vertrauensperson auf
  300 je 10 Minuten begrenzt sein, getrennt vom Öffnen von Mandaten, für das weiter 300 je 10 Minuten
  gelten (ändert 001 FR-056), damit Tippen das Öffnen nicht sperrt. Darüber weist VERA sie ab, nennt
  den Grund und protokolliert das Ereignis wie bei den übrigen Mengenbegrenzungen. Auch abgewiesene
  Eingaben zählen. Mehrere Abrufe zugleich sind erlaubt, etwa in zwei Fenstern; jeder zählt.
- <a id="fr-019"></a>**FR-019**: Filter und Sortierung DÜRFEN keine zusätzlichen Mandatsdaten
  speichern: keinen Suchindex, keinen Zwischenspeicher und keine gespeicherten Filter. Gespeichert
  werden nur der Zähler der Mengenbegrenzung und das Ereignis (FR-016), beide ohne Begriff und
  Mandatsdaten.
- <a id="fr-020"></a>**FR-020**: Aufbewahrungsübersicht mit dem Hinweis zum Verzeichnis der
  Verarbeitungstätigkeiten, Sicherheitsinventar und die Beschreibung des Protokolls der Lesezugriffe
  MÜSSEN mit diesem Feature um Filter und neue Spalten ergänzt werden, die Liste der angenommenen
  Risiken um das Restrisiko aus den Assumptions.

**Bedienung**

- <a id="fr-021"></a>**FR-021**: Filter, Statusauswahl, Sortierung und Blättern MÜSSEN vollständig mit
  der Tastatur bedienbar sein. Anzahl der passenden Mandate, laufendes Laden und Fehler MÜSSEN für
  Screenreader angesagt werden: die Anzahl erst nach dem Ende der Eingabe und nicht je Zeichen, das
  Laden erst, wenn es länger als 1 Sekunde dauert.
  Sortierspalte, Richtung und Kennzeichnungen DÜRFEN nicht allein durch Farbe erkennbar sein. Auf
  schmalen Bildschirmen MÜSSEN alle Angaben erreichbar bleiben.

**Getrennte Namensfelder**

- <a id="fr-022"></a>**FR-022**: Der Versicherungsnehmer MUSS mit den getrennten Feldern Firma, Vorname
  und Nachname erfasst werden (ersetzt „Name“ in 001 FR-016). Mindestens Firma oder Nachname MUSS
  angegeben sein; Firma und Person zusammen sind zulässig, ein Vorname nur mit Nachname. Jedes Feld
  hat höchstens 200 Zeichen, die Anzeige nach FR-023 insgesamt ebenso. Wie bisher der Name sind die
  Felder nur in einer offenen Version änderbar (020 FR-003); Änderungen stehen je Feld in
  Änderungszusammenfassung und Änderungsprotokoll.
- <a id="fr-023"></a>**FR-023**: Überall, wo VERA den Versicherungsnehmer zeigt oder druckt, MUSS
  dieselbe Schreibweise gelten: „Vorname Nachname“, bei einer Firma die Firma, bei beidem „Firma,
  Vorname Nachname“. Das gilt für Liste, Mandatsseite, Versicherungsschein, Positionssuche (026),
  Beitragsliste (009), Entwurfsliste (025) und Bestätigungen. Der Kontoinhaber bleibt ein eigenes Feld.
- <a id="fr-024"></a>**FR-024**: Die Übernahme aus dem Altsystem MUSS Firma, Vorname und Nachname in ihre
  Felder übernehmen, ohne sie zusammenzufügen oder eine Angabe wegzulassen (ändert 024 FR-006). Fehlt
  der Nachname, wird ein vorhandener Vorname als Nachname übernommen, mit und ohne Firma, und die
  Vorschau weist darauf hin. Fehlen alle drei oder ist die Anzeige länger als 200 Zeichen, wird die
  Datei wie bei jeder ungültigen Pflichtangabe abgelehnt. Kontoinhaber wird wie bisher die Firma, ohne
  Firma „Vorname Nachname“, nicht die Anzeige nach FR-023.
- <a id="fr-025"></a>**FR-025**: Exporte (005) MÜSSEN die drei Felder getrennt enthalten; die
  Feldbeschreibung (005 FR-009) MUSS sie erklären. Weil das Feld „Name“ entfällt, MUSS der Export eine
  neue Formatversion tragen. Aufbewahrung, Löschung und Einschränkung (004) sowie die Regeln für
  Entwürfe (025) gelten für die neuen Felder wie bisher für den Namen.

### Key Entities

- **Versicherungsnehmer**: Firma und/oder Person mit Vor- und Nachname.
- **Listenauswahl**: Begriff, Status, Sortierspalte mit Richtung und Seite; gilt je Browserfenster bis
  zum Abmelden und wird nicht gespeichert.
- **Listeneintrag**: die Angaben eines Mandats nach FR-009 mit Kennzeichnung „Entwurf“; entsteht je
  Abruf und wird nicht gespeichert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Eine Vertrauensperson mit 1.000 Mandaten findet und öffnet ein Mandat,
  von dem sie nur Name oder Ort kennt, in höchstens 15 Sekunden.
- <a id="sc-002"></a>**SC-002**: Bei 1.000 Mandaten steht die Liste mit jedem Filter und jeder
  Sortierung in 95 % der Abrufe nach höchstens 2 Sekunden (wie 001 SC-004).
- <a id="sc-003"></a>**SC-003**: Mit je einem eindeutigen Wert in jeder Angabe aus FR-001 findet der
  Filter 100 % dieser Mandate; Werte in Bankverbindung, Kontaktdaten und Bemerkungen führen zu 0
  Mandaten.
- <a id="sc-004"></a>**SC-004**: Beim Durchblättern aller Seiten erscheint in jeder Sortierung jedes
  passende Mandat genau einmal.
- <a id="sc-005"></a>**SC-005**: 0 Einträge, Anzahlen oder Hinweise aus fremden, eingeschränkten oder
  gelöschten Mandaten in allen geprüften Fällen.
- <a id="sc-006"></a>**SC-006**: Nach dem Filtern mit eindeutigen Markerwerten finden sich in
  Protokollen, Ereignissen, Adressen, Fehlermeldungen und Browser-Speicher 0 Vorkommen; zu 100 % der
  Abrufe gibt es einen Protokolleintrag.
- <a id="sc-007"></a>**SC-007**: Nach dem Öffnen eines Mandats oder einem Wechsel des Bereichs sind bei
  der Rückkehr in 100 % der geprüften Fälle Begriff, Status, Sortierung und Seite unverändert.
- <a id="sc-008"></a>**SC-008**: 100 % der übernommenen Prüfdateien haben Firma, Vorname und Nachname
  genau wie im Altsystem.

## Assumptions

- Gefiltert wird nur für die Vertrauensperson. Listen der Geschäftsstelle (#91, #97) bekommen mit deren
  Feature eigene Regeln.
- VERA next enthält noch keine echten Mandate (Jochen 2026-12-25). Bestehende Testdaten mit ungeteiltem
  Namen werden nicht umgestellt, sondern neu angelegt; bis dahin gelten sie als nicht lesbar (FR-014)
  und nie als Mandate ohne Namen. Das gilt nur, solange dieses Feature vor dem
  Produktivstart ausgeliefert wird.
- Eine Anrede wird nicht erfasst; das Altsystem hat sie, VERA verwendet sie bisher nirgends.
- „Nur gekündigte“ braucht keine eigene Stufe für ausgeschlossene Mandate, weil ein Ausschluss sofort
  archiviert (001 FR-065).
- Länge des Begriffs, Abrufe je 10 Minuten, Wartezeit beim Tippen und Mandate je Seite sind technische
  Grenzen und stehen deshalb nicht in den Einstellungen (Jochen 2026-12-22). Fachliche Grenzwerte gibt
  es in diesem Feature nicht.
- Tippfehlertoleranz ist nicht nötig; Wortteile genügen.
- Gesamtsumme und letzte Änderung sind neu in der Liste. Beide sieht die Vertrauensperson schon heute
  im geöffneten Mandat; der Zweck ist die Reihenfolge der Bearbeitung.
- Restrisiko: Eine übernommene Sitzung kann mit höchstens 20 Abrufen die Angaben aus FR-009 zu allen
  1.000 Mandaten lesen. Das ist heute schon möglich; neu sind Postleitzahl,
  Gesamtsumme und letzte Änderung. Protokoll und Mengenbegrenzung machen es erkennbar. Angenommen
  von Jochen am 2026-12-25.

## Nicht Teil dieses Features

- Druck oder Export der Liste (anders als die „Mandantenliste“ im Altsystem, #77). Das Drucken der Seite
  über den Browser bleibt wie heute möglich und wird nicht verhindert.
- Filter in der Positionsliste eines geöffneten Mandats
  ([#125](https://github.com/t08094a/vera-next/issues/125)) und Suche nach Positionen (026).
- Auswertungen und Listen der Geschäftsstelle (#91, #97).
- Gespeicherte oder benannte Filter, Filter nach Summen- oder Datumsbereichen.
- Getrennte Felder für den Kontoinhaber und für die Vertrauensperson (023).

# Feature Specification: Ansprechendes, einheitliches Erscheinungsbild

**Feature Branch**: `031-erscheinungsbild`

**Created**: 2026-12-26

**Status**: Draft

**Issue**: [#146](https://github.com/t08094a/vera-next/issues/146)

**Input**: User description: "Issue #146 „Ansprechendes Erscheinungsbild mit Tailwind CSS“. Einheitliches,
ruhiges Design ohne Änderung an Abläufen, Texten und Rechten. Akzentfarbe Blau #0909e2, Gelb nur als Fläche
oder Markierung, Systemschrift, heller Hintergrund, kein Dunkelmodus. CSP style-src 'self' und Druckbilder
bleiben unverändert, WCAG 2.2 AA. Umsetzung in drei Schritten: (1) Grundlage, Kopfzeile, Anmeldung und
Mandatsliste, (2) Mandat, Positionen und Dialoge, (3) Verwaltung, Einstellungen, Export und Beitragseinzug."

## Clarifications

### Session 2026-12-26

- Q: Sperrt das Formular „Position hinzufügen/ändern“ das Mandat dahinter, oder bleibt es daneben lesbar? → A
  (Jochen): Rückfragen und kurze Dialoge sind sperrende Fenster. Die Formulare für Position, Gruppe/Raum und
  Gebäude öffnen auf breiten Bildschirmen neben dem Mandat, das lesbar bleibt, sich aber nicht ändern lässt; auf
  schmalen füllen sie die ganze Fläche (FR-011, FR-020).
- Q: Wie sieht die Mandatsliste auf dem Smartphone aus? → A (Jochen): Sie bleibt eine seitlich wischbare
  Tabelle; stehen bleibt der Versicherungsnehmer (Name oder Firma), nicht die Mandatsnummer, weil sich die
  Vertrauensperson daran orientiert (FR-021).
- Q: Öffnet auch der Name oder die Firma das Mandat, und wie werden Fehlgriffe vermieden? → A (Jochen): Name
  oder Firma und Mandatsnummer sind beide Links. Nur der Link selbst reagiert, nicht die Zeile, und auf
  Touch-Geräten ist er hoch genug (FR-022).
- Q: Wie groß sind Schrift und Abstände? → A (Jochen): Überall normale Schrift (16 Bildpunkte), Formulare mit
  großzügigen Abständen, Tabellen und Positionslisten mit engeren Zeilen (FR-023).
- Q: Woran erkennt man in der Navigation der Verwaltung eine offene Aktion? → A (Jochen): An einem auffälligen
  Zeichen wie „!“. Der Text „Aktion erforderlich“ erscheint beim Darüberfahren und für Screenreader; auf
  Touch-Geräten ist nur das Zeichen zu sehen (FR-007).
- Q: Kann man sich abmelden, während ein Formular neben dem Mandat offen ist? → A (Jochen): Ja. „Abmelden“ bleibt
  bedienbar, alles andere in der Kopfzeile ist gesperrt; ungesicherte Eingaben behandelt VERA wie bisher beim
  Abmelden. Bei einer offenen Rückfrage bleibt alles gesperrt (FR-020).
- Ergänzungen aus der Sicherheits-Checkliste (von Jochen beauftragt): Umfang und Ende der Sperre (FR-011, FR-020,
  FR-024), Liste der endgültigen Aktionen (FR-012), Druck bei offenem Dialog (FR-017), Schutzvorgaben (FR-018),
  Sitzungsende (FR-025), erfundene Daten (FR-005, SC-007), ältere Browser (FR-026) und Anpassung von Tests (SC-004).

## Ausgangslage

- VERA next hat noch kein gestaltetes Erscheinungsbild. Eigene Gestaltungsregeln gibt es vor allem für Druck,
  Suchanordnung und Betragsspalte; alles andere stellt der Browser mit seinen Vorgaben dar.
- Rückfragen und Dialoge, auch vor endgültigen Aktionen, stehen im Seitentext statt in einem Fenster.
- Texte, die nur für Screenreader gedacht sind, sind für alle sichtbar.
- Die Kopfzeile zeigt Programm-Logo (022), Titel (006), Menü und „Abmelden“ als fortlaufenden Text. Das
  Hauptmenü zeigt nicht, auf welcher Seite man ist.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Anmelden und Mandate überblicken (Priority: P1)

Die Vertrauensperson öffnet VERA, meldet sich an und sieht ihre Mandate. Von der Anmeldung bis zur Liste
wirkt alles wie aus einem Guss: gleiche Schaltflächen, Felder und Hinweise, eine klare Kopfzeile und eine
Tabelle, die sich schnell überfliegen lässt.

**Why this priority**: Diese Seiten sieht jede Vertrauensperson bei jeder Benutzung. Hier entstehen auch die
Grundlagen für alle übrigen Seiten (Schritt 1).

**Independent Test**: Anmelden, Konto mit Einladungscode anlegen, Zugang zurücksetzen und die Mandatsliste
filtern und sortieren; Aussehen gegen die Gestaltungsregeln prüfen, Abläufe gegen die vorhandenen
Abnahmetests.

**Acceptance Scenarios**:

1. **Given** die Anmeldeseite, **Then** stehen Beschriftungen über ihren Feldern, und „Weiter“ ist als
   einzige Hauptaktion erkennbar.
2. **Given** eine fehlgeschlagene Anmeldung, **Then** ist die Meldung als Fehler erkennbar, auch ohne
   Farbe, und ihr Wortlaut ist unverändert.
3. **Given** eine angemeldete Vertrauensperson, **Then** zeigt die Kopfzeile Programm-Logo, Titel, Menü und
   „Abmelden“ voneinander abgesetzt, und der Menüpunkt der aktuellen Seite ist hervorgehoben.
4. **Given** kein Programm-Logo, **Then** zeigt die Kopfzeile nur den Titel, ohne Lücke (022).
5. **Given** eine Mandatsliste, die länger als der Bildschirm ist, **When** gescrollt wird, **Then** bleiben
   die Spaltenüberschriften sichtbar; Beträge stehen rechtsbündig, und der Status steht als Marke mit Text.

---

### User Story 2 - Mandat bearbeiten und sicher bestätigen (Priority: P2)

Die Vertrauensperson erfasst ein Mandat mit vielen Positionen. Abschnitte, Felder und Summen sind klar
gegliedert, Fehler stehen am Feld. Bevor etwas Endgültiges geschieht, erscheint ein Fenster über der Seite.

**Why this priority**: Hier wird am längsten gearbeitet, aber die Grundlagen aus US1 müssen zuerst stehen
(Schritt 2).

**Independent Test**: Ein Mandat anlegen, Positionen in Gruppen und Räumen erfassen, einen Fehler auslösen,
eine Version abschließen und ein Mandat als Fehlanlage löschen.

**Acceptance Scenarios**:

1. **Given** das Mandatsformular, **Then** sind die Abschnitte als solche erkennbar, und jede Beschriftung
   steht über ihrem Feld.
2. **Given** eine ungültige Eingabe, **When** gespeichert wird, **Then** steht die Meldung direkt am Feld,
   und das Feld ist als fehlerhaft erkennbar, auch ohne Farbe.
3. **Given** ein Mandat, **When** „Als Fehlanlage löschen“ gewählt wird, **Then** erscheint die Rückfrage als
   Fenster über der abgedunkelten Seite, „Abbrechen“ hat den Fokus, und „Endgültig löschen“ ist deutlich als
   endgültige Aktion abgesetzt.
4. **Given** eine offene Rückfrage, **Then** lässt sich die Seite dahinter weder mit der Maus noch mit der
   Tastatur bedienen; nach dem Schließen steht der Fokus wieder an einer sinnvollen Stelle.
5. **Given** ein Dialog, der höher als der Bildschirm ist, **Then** lässt er sich scrollen, und alle
   Schaltflächen sind erreichbar.
6. **Given** ein breiter Bildschirm und das offene Formular „Position hinzufügen“, **When** die Vertrauensperson
   im Mandat daneben scrollt, **Then** kann sie die vorhandenen Positionen lesen, aber dort nichts auslösen, und
   ihre Eingaben im Formular bleiben erhalten.
7. **Given** ein schmaler Bildschirm, **When** dasselbe Formular geöffnet wird, **Then** füllt es die ganze
   Fläche.

---

### User Story 3 - Verwaltung und übrige Aufgaben (Priority: P3)

Ein Administrator wechselt zwischen den neun Seiten der Verwaltung. Die Seitennavigation zeigt, wo er ist und
wo etwas zu tun ist. Export, Beitragseinzug, Einstellungen und „Zugang verwalten“ sehen genauso aus.

**Why this priority**: Weniger Benutzer und seltenere Nutzung (Schritt 3).

**Independent Test**: Als Administrator alle Seiten der Verwaltung öffnen, mit und ohne offene Aktion; mit
den Rollen „Export“ und „Lastschrift“ deren Seiten öffnen.

**Acceptance Scenarios**:

1. **Given** ein breiter Bildschirm, **When** ein Administrator die Verwaltung öffnet, **Then** steht die
   Navigation der Verwaltung neben dem Inhalt, und die aktuelle Seite ist hervorgehoben.
2. **Given** ein schmaler Bildschirm, **Then** steht dieselbe Navigation über dem Inhalt, und alle Seiten
   bleiben erreichbar.
3. **Given** eine Seite der Verwaltung mit offener Aktion, **Then** trägt ihr Eintrag das Zeichen „!“; **When**
   die Maus darüber steht oder der Eintrag den Tastaturfokus hat, **Then** erscheint „Aktion erforderlich“.

---

### User Story 4 - Mit jedem Gerät und mit Hilfsmitteln arbeiten (Priority: P1)

Eine Vertrauensperson nutzt VERA beim Hofbesuch am Smartphone, eine andere vergrößert die Anzeige stark, eine
dritte arbeitet nur mit Tastatur und Screenreader. Alle erreichen alles.

**Why this priority**: Gestaltung kann Bedienbarkeit zerstören, die heute vorhanden ist. Das gilt in jedem der
drei Schritte.

**Independent Test**: Jede Seite eines Schritts bei 320, 768 und 1280 Bildpunkten Breite, bei 200 % Schrift
und nur mit Tastatur bedienen; automatische Prüfung auf Barrieren und Stichprobe mit Screenreader.

**Acceptance Scenarios**:

1. **Given** ein Bildschirm mit 320 Bildpunkten Breite, **Then** scrollt die Seite nicht waagrecht; nur breite
   Tabellen scrollen in ihrem eigenen Bereich.
2. **Given** die Mandatsliste auf einem schmalen Bildschirm, **When** die Vertrauensperson seitlich wischt,
   **Then** bleibt der Versicherungsnehmer stehen, alle übrigen Spalten sind erreichbar, und kein Mandat wird
   geöffnet, auch wenn die Bewegung auf einem Link beginnt.
3. **Given** Bedienung nur mit Tastatur, **Then** ist der Fokus auf jedem Bedienelement deutlich sichtbar und
   nie vollständig verdeckt.
4. **Given** ein Text nur für Screenreader, **Then** ist er nicht sichtbar, wird aber weiter vorgelesen.
5. **Given** der Kontrastmodus des Betriebssystems, **Then** bleiben Felder, Schaltflächen, Fokus und
   Markierungen erkennbar.
6. **Given** die Einstellung „Bewegung reduzieren“, **Then** gibt es keine Bewegungseffekte.

---

### User Story 5 - Nichts geht verloren (Priority: P1)

Wer VERA kennt, findet alles wieder. Ausdrucke sehen aus wie bisher, und VERA lädt nichts von fremden Servern.

**Why this priority**: Ein neues Aussehen darf weder Abläufe noch Unterlagen noch den Schutz verändern
(Constitution I).

**Independent Test**: Alle vorhandenen Abnahmetests ausführen; jeden Ausdruck vor und nach der Änderung
vergleichen; übertragene Anfragen und Sicherheitsvorgaben prüfen.

**Acceptance Scenarios**:

1. **Given** ein Ausdruck von Umstellungsvorschau, Beitragseinzug, Mandat oder früherer Version, **Then**
   stimmen Inhalt, Reihenfolge und Aufteilung mit dem Stand vor diesem Feature überein.
2. **Given** eine beliebige Seite, **Then** lädt VERA Schriften, Bilder und Gestaltung nur vom eigenen Server.
3. **Given** nur Schritt 1 ist ausgeliefert, **Then** bleiben alle Seiten der Schritte 2 und 3 vollständig
   lesbar und bedienbar.

### Edge Cases

- Sehr lange Namen von Organisation, Versicherungsnehmer oder Position: Sie brechen um und verdecken nichts.
- Ein breites oder hohes Programm-Logo: Die Höhe ist begrenzt, das Seitenverhältnis bleibt, Titel und Menü
  behalten ihren Platz.
- Ein kräftig gefärbtes Logo: Es steht auf hellem Grund und wird nicht umgefärbt.
- Ein Konto mit mehreren Rollen hat viele Menüpunkte: Das Menü bricht um; kein Punkt verschwindet.
- Die Warnung vor dem Sitzungsende erscheint, während ein Dialog offen ist: Sie ist sichtbar und bedienbar, und
  Eingaben im Dialog bleiben erhalten.
- Trefferliste der Suche (026) neben oder über der Seite: Weder Kopfzeile noch Spaltenüberschriften verdecken
  die hervorgehobene Position.
- Gesperrte Schaltflächen und Felder: Sie sind als gesperrt erkennbar, ihr Text bleibt lesbar.
- Leere Listen, laufendes Laden und Fehlermeldungen: Sie sind ebenso gestaltet wie gefüllte Seiten.
- Die Gestaltung lädt nicht (Störung): Inhalte und Bedienung bleiben wie heute nutzbar. Dialoge und Formulare stehen
  dann im Seitentext; die Sperren aus FR-011 und FR-020 gelten trotzdem.
- Das Mandat wird in einer anderen Sitzung geändert, während daneben ein Formular offen ist: Es zeigt weiter den Stand
  beim Öffnen; für das Speichern gilt FR-024.
- Ein Dialog oder Formular verschwindet unerwartet, z. B. nach einem Fehler: Die Seite ist danach wieder bedienbar
  (FR-024).
- „Abmelden“ bei offenem Formular: Eine Rückfrage dazu steht über dem Formular; „Abbrechen“ führt zurück ins Formular,
  die Eingaben sind unverändert.

## Requirements *(mandatory)*

### Functional Requirements

**Grundsätze**

- <a id="fr-001"></a>**FR-001**: Alle Seiten MÜSSEN dieselben Farben, Schriftgrößen, Abstände und Bausteine
  verwenden. Bausteine sind mindestens Schaltfläche, Feld, Hinweis, Fehler, Tabelle, Dialog, Statusmarke und
  Navigation; jeder ist genau einmal festgelegt.
- <a id="fr-002"></a>**FR-002**: Der Hintergrund MUSS hell sein. Blau `#0909e2` MUSS die Akzentfarbe für
  Hauptaktionen, Links, aktuelle Navigation und Fokus sein. Gelb DARF nur als Fläche oder Markierung
  vorkommen, nie als Schrift, Rahmen oder Zeichen auf hellem Grund. Weitere Farben DÜRFEN nur eine Bedeutung
  tragen: Fehler und endgültige Aktion, Warnung, Erfolg.
- <a id="fr-003"></a>**FR-003**: VERA MUSS die Schrift des Betriebssystems verwenden. Einen Dunkelmodus gibt es
  nicht; auch bei dunkel eingestelltem Betriebssystem MUSS VERA einheitlich hell und lesbar bleiben.
- <a id="fr-023"></a>**FR-023**: Fließtext, Felder, Schaltflächen und Tabellen MÜSSEN am Bildschirm eine
  Schriftgröße von 16 Bildpunkten haben (Jochen 2026-12-26), bezogen auf die Grundeinstellung des Browsers; eine
  dort größer gewählte Schrift MUSS wirken. Nur Überschriften sind größer, nur ergänzende Hinweise und
  Statusmarken DÜRFEN kleiner sein, mindestens 14 Bildpunkte. Formulare MÜSSEN großzügigere Abstände haben als
  Tabellen und Positionslisten.
- <a id="fr-004"></a>**FR-004**: Abläufe, Reihenfolge der Eingaben, Rechte und angezeigte Texte DÜRFEN sich
  nicht ändern. Ausgenommen sind nur Texte für Screenreader (FR-014), die Markierung offener Aktionen (FR-007),
  die Bedienung offener Dialoge und Formulare (FR-011, FR-020) und der zusätzliche Link in der Mandatsliste
  (FR-022).
- <a id="fr-005"></a>**FR-005**: Farben, Schriftgrößen, Abstände und Bausteine MÜSSEN dokumentiert sein, mit
  Zweck und erlaubter Verwendung, so dass neue Seiten ohne eigene Festlegungen gleich aussehen. Dokumentation,
  Beispiele, Testdaten und Bildschirmfotos DÜRFEN nur erfundene Personen, Mandate und Organisationen zeigen, auch kein
  Logo einer echten Organisation, weil das Repository öffentlich ist.

**Rahmen und Navigation**

- <a id="fr-006"></a>**FR-006**: Die Kopfzeile MUSS Programm-Logo (falls vorhanden), Titel, Menü und „Abmelden“
  voneinander abgesetzt zeigen. Der Menüpunkt der aktuellen Seite MUSS hervorgehoben sein, nicht nur durch
  Farbe, und für Screenreader als aktuell gelten.
- <a id="fr-007"></a>**FR-007**: Die Navigation der Verwaltung MUSS auf breiten Bildschirmen neben und auf
  schmalen über dem Inhalt stehen. Einträge mit offener Aktion MÜSSEN das Zeichen „!“ tragen, das sich nicht nur
  durch Farbe abhebt. Der Text „Aktion erforderlich“ MUSS beim Darüberfahren mit der Maus und bei Tastaturfokus
  erscheinen und für Screenreader immer vorhanden sein. Auf Touch-Geräten genügt das Zeichen (Jochen 2026-12-26).

**Formulare, Tabellen und Meldungen**

- <a id="fr-008"></a>**FR-008**: In Formularen MUSS jede Beschriftung über ihrem Feld stehen, bei Auswahlknöpfen
  und Kontrollkästchen daneben. Zusammengehörige Felder MÜSSEN als Abschnitt erkennbar sein. Je Formular oder
  Dialog DARF höchstens eine Schaltfläche als Hauptaktion gestaltet sein.
- <a id="fr-009"></a>**FR-009**: Feldfehler MÜSSEN direkt am Feld stehen. Hinweis, Warnung, Fehler und Erfolg
  MÜSSEN sich ohne Farbe unterscheiden lassen.
- <a id="fr-010"></a>**FR-010**: In Tabellen MÜSSEN Beträge rechtsbündig und mit gleich breiten Ziffern stehen.
  Bei Tabellen, die länger als der Bildschirm sind, MÜSSEN die Spaltenüberschriften beim Scrollen sichtbar
  bleiben. Der Status eines Mandats MUSS als Marke mit Text erscheinen.
- <a id="fr-021"></a>**FR-021**: Passt die Mandatsliste nicht in die Breite, MUSS beim seitlichen Scrollen die
  Spalte Versicherungsnehmer (Name oder Firma) stehen bleiben (Jochen 2026-12-26). Reihenfolge der Spalten und
  Sortieren über die Überschriften bleiben gleich. Die stehende Spalte DARF höchstens die halbe Breite des
  Bildschirms einnehmen; lange Namen brechen um.
- <a id="fr-022"></a>**FR-022**: In der Mandatsliste MÜSSEN sowohl Name oder Firma als auch die Mandatsnummer das
  Mandat öffnen (Jochen 2026-12-26). Nur die Links selbst DÜRFEN reagieren, nicht die übrige Zeile. Auf Geräten
  mit Touch-Bedienung MÜSSEN sie mindestens 44 Bildpunkte hoch sein und DÜRFEN sich nicht mit Links der
  Nachbarzeilen überschneiden. Scrollen DARF kein Mandat öffnen, auch wenn die Bewegung auf einem Link beginnt, weil
  jedes Öffnen als Lesezugriff protokolliert wird (001 FR-045). Aus demselben Grund DÜRFEN Darüberfahren,
  Tastaturfokus und vorsorgliches Laden kein Mandat abrufen.

**Dialoge**

- <a id="fr-011"></a>**FR-011**: Rückfragen und Dialoge, außer den Formularen aus FR-020, MÜSSEN als Fenster
  über der abgedunkelten Seite stehen. Solange einer offen ist, DARF die Seite dahinter nicht bedienbar sein,
  und der Fokus MUSS im Dialog bleiben; danach MUSS er auf das auslösende Element oder, falls es nicht mehr
  besteht, auf die Überschrift des umgebenden Abschnitts zurückkehren, nie auf eine Schaltfläche, die ohne weitere
  Rückfrage endgültig wirkt.
  Eingabe- und Escape-Taste sowie der erste Fokus MÜSSEN wirken wie bisher (001 FR-072). Dialoge und Formulare, die
  bisher keinen ersten Fokus setzen, MÜSSEN ihn auf ihre Überschrift setzen. Beim Öffnen MUSS der Anfang des Dialogs
  mit Titel, Mandatsnummer und Versicherungsnehmer zu sehen sein, auch wenn der Fokus weiter unten steht. Ein Klick
  neben den Dialog DARF ihn nicht schließen.
  Ausgenommen ist die Warnung vor dem Sitzungsende (025 FR-013): Sie steht über allem, auch über einem offenen Dialog
  oder Formular, bleibt dabei bedienbar, dunkelt aber nichts ab und sperrt die Seite wie bisher nicht.
- <a id="fr-020"></a>**FR-020**: Die Formulare für Position, Gruppe/Raum und Gebäude MÜSSEN auf breiten
  Bildschirmen neben dem Mandat stehen (Jochen 2026-12-26). Das Mandat MUSS dabei lesbar bleiben und sich mit
  Maus, Tastatur und Screenreader durchgehen lassen; seine Bedienelemente und die der Kopfzeile MÜSSEN gesperrt
  und als gesperrt erkennbar sein. Nur „Abmelden“ MUSS bedienbar bleiben und ungesicherte Eingaben behandeln wie bisher
  (001 FR-004, 025 FR-014). Auf schmalen Bildschirmen MUSS das Formular die ganze Fläche füllen; alles dahinter, auch
  „Abmelden“, ist dann gesperrt, und „Abbrechen“ führt in einem Schritt zurück. Erscheint über dem Formular eine
  Rückfrage, MUSS sie auch das Formular sperren; danach gilt wieder der Zustand davor. Nach dem Schließen gilt für den
  Fokus FR-011; die Leseposition im Mandat MUSS erhalten bleiben.
- <a id="fr-024"></a>**FR-024**: Die Sperren aus FR-011 und FR-020 verhindern nur Bedienfehler. Rechte, Eingaben und
  den Stand des Mandats MUSS weiter allein der Server prüfen; ein Speichern auf veraltetem Stand MUSS er wie bisher
  abweisen (001 FR-026), und die Eingaben MÜSSEN im Formular stehen bleiben. Eine Sperre MUSS enden, sobald ihr Dialog
  oder Formular nicht mehr angezeigt wird, gleich aus welchem Grund.
- <a id="fr-012"></a>**FR-012**: Endgültige Aktionen MÜSSEN sich deutlich von anderen Schaltflächen
  unterscheiden, nicht nur durch Farbe: durch ein eigenes Zeichen und einen stärkeren Rand, auch im Kontrastmodus. Zu
  „Abbrechen“ MÜSSEN sie mindestens 24 Bildpunkte Abstand haben, neben- wie untereinander. Endgültig ist eine
  Aktion, die etwas löscht, verwirft, ablehnt oder archiviert, das VERA nicht zurückholen kann. Das sind abschließend:
  - am Mandat: Ausschluss, Löschen als Fehlanlage, Widerspruch, Widerruf der Einzugsermächtigung, eine Kündigung, die
    sofort archiviert, und die Berichtigung einer irrtümlich erfassten Kündigung oder Rücknahme;
  - im Mandat: Löschen von Position, Gruppe, Raum und Gebäude, Entfernen und Ersetzen eines Fotos oder Schreibens,
    Verwerfen einer Version;
  - an Eingaben: Löschen oder Verwerfen eines Entwurfs, Verwerfen ungespeicherter Änderungen und ein Abmelden, bei dem
    Eingaben verloren gehen;
  - in Verwaltung und Zugang: Ablehnen eines Kontos, Freigeben einer Löschung, Entfernen und Ersetzen eines Logos,
    Entfernen eines Passkeys und Ersetzen der Ersatzcodes;
  - an Vorschlägen für Vorlagen: Ablehnen und Zurückziehen (048).

  Zusätzliche Rückfragen entstehen dadurch nicht (FR-004). „Version abschließen“ gehört nicht dazu, weil nichts
  verloren geht; der Hinweis auf die Unveränderlichkeit bleibt. Neue endgültige Aktionen MÜSSEN hier ergänzt werden.

**Barrierefreiheit und Geräte**

- <a id="fr-013"></a>**FR-013**: Jede Seite MUSS WCAG 2.2 Stufe AA erfüllen, darunter Kontrast von mindestens
  4,5:1 für Text und 3:1 für Bedienelemente und Fokus, sichtbarer und nicht vollständig verdeckter Fokus,
  Bedienflächen von mindestens 24 × 24 Bildpunkten (in der Mandatsliste gilt zusätzlich FR-022) und keine
  Information allein durch Farbe.
- <a id="fr-014"></a>**FR-014**: Texte nur für Screenreader MÜSSEN unsichtbar sein und weiter vorgelesen werden.
  Verlieren Sehende dadurch eine Bedeutung, MUSS sie auf andere Weise erkennbar sein; für offene Aktionen gilt
  FR-007.
- <a id="fr-015"></a>**FR-015**: Alle Seiten MÜSSEN ab 320 Bildpunkten Breite und bei 200 % Schriftgröße ohne
  Verlust von Inhalt oder Funktion bedienbar sein. Waagrecht scrollen DÜRFEN nur breite Tabellen in ihrem
  eigenen Bereich, der auch mit der Tastatur erreichbar ist (028).
- <a id="fr-016"></a>**FR-016**: Die Einstellungen des Betriebssystems für Kontrast und reduzierte Bewegung
  MÜSSEN wirken.

**Druck und Schutz**

- <a id="fr-017"></a>**FR-017**: Alle Ausdrucke aus dem Browser MÜSSEN in Inhalt, Reihenfolge und Aufteilung dem
  Stand vor diesem Feature entsprechen (008 FR-009, 026 FR-012, 029 FR-010). Farbflächen, Navigation und
  Bausteine, die nur dem Bildschirm dienen, DÜRFEN darin nicht neu erscheinen. Das gilt auch, wenn beim Drucken ein
  Dialog, ein Formular oder die Warnung vor dem Sitzungsende offen ist: Sie stehen an derselben Stelle wie bisher,
  verdecken nichts, und Texte nur für Screenreader kommen nicht hinzu.
- <a id="fr-018"></a>**FR-018**: Keine Sicherheitsvorgabe, die der Server dem Browser mitgibt, DARF gelockert werden,
  insbesondere nicht die Content-Security-Policy: Gestaltung, Schriften und Bilder kommen nur vom eigenen Server, und
  in Seiten eingebettete Gestaltung bleibt gesperrt. Die Gestaltung DARF nichts auf dem Endgerät speichern und keine
  Mandatsdaten in Adressen oder Namen von Gestaltungsmerkmalen aufnehmen; diese Namen MÜSSEN aus festen Werten im
  Programm stammen, nie aus Eingaben oder gespeicherten Daten.
- <a id="fr-025"></a>**FR-025**: Nach dem Abmelden und nach dem Sitzungsende DÜRFEN auch in offenen Dialogen, in
  Formularen und im Mandat daneben keine Mandatsdaten sichtbar bleiben (001 FR-004, FR-032). Keine Sperre DARF den
  Wechsel zur Anmeldung oder das Sichern der Entwürfe davor verhindern (025 FR-013).
- <a id="fr-026"></a>**FR-026**: Die ältesten unterstützten Browser MÜSSEN in den Release-Hinweisen stehen. In älteren
  DARF das Aussehen abweichen und die Sperre der Seite fehlen. Anmelden, Lesen, Bearbeiten und Rückfragen MÜSSEN dort
  nutzbar bleiben, soweit sie es heute sind; FR-024 gilt unverändert.

**Einführung in Schritten**

- <a id="fr-019"></a>**FR-019**: Das Feature MUSS in drei einzeln auslieferbaren Schritten kommen. Nach jedem
  Schritt MÜSSEN auch die noch nicht gestalteten Seiten vollständig lesbar und bedienbar sein. Rückfragen vor
  endgültigen Aktionen MÜSSEN dort mindestens so wirken wie bisher (001 FR-072).
  - Schritt 1: Grundlagen, Kopfzeile, alle Seiten vor der vollständigen Anmeldung (Anmelden, Erstanmeldung,
    Konto anlegen, Zugang zurücksetzen, Freigabe ausstehend), die Mandatsliste, die Rückfrage beim Abmelden und
    die Warnung vor dem Sitzungsende.
  - Schritt 2: Mandat anlegen, ansehen und bearbeiten, Positionen, frühere Versionen, Entwürfe, Übernahme aus
    dem Altsystem und alle übrigen Dialoge des Mandats.
  - Schritt 3: Verwaltung, Einstellungen, „Zugang verwalten“, Export und Beitragseinzug, mit ihren
    Dialogen.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Nach Schritt 3 verwenden 100 % der 31 Seiten und alle Dialoge ausschließlich die
  dokumentierten Farben und Bausteine.
- <a id="sc-002"></a>**SC-002**: Die automatische Prüfung auf Barrieren (WCAG 2.2 A und AA) meldet auf jeder Seite
  und in jedem Dialog des Schritts 0 Verstöße; die Bedienung nur mit Tastatur gelingt in 100 % der
  Abnahmeszenarien.
- <a id="sc-003"></a>**SC-003**: Bei 320, 768 und 1280 Bildpunkten Breite scrollt keine Seite waagrecht, und kein
  Bedienelement ist verdeckt oder abgeschnitten.
- <a id="sc-004"></a>**SC-004**: 100 % der vorhandenen Abnahmetests bestehen, ohne dass Erwartungen an Texte,
  Abläufe oder Rechte geändert wurden, ausgenommen die in FR-004 genannten Punkte. Jede Anpassung nennt im Pull Request
  die Regel, die sie nötig macht. Prüfungen zu Rechten, Sicherheit und Bestätigungen werden in keinem Fall
  abgeschwächt.
- <a id="sc-005"></a>**SC-005**: In 100 % der geprüften Ausdrucke stimmen Inhalt, Reihenfolge und Aufteilung mit
  dem Stand vor dem Feature überein.
- <a id="sc-006"></a>**SC-006**: Auf allen Seiten, in allen Dialogen, Formularen und Meldungen und in der Druckansicht
  gibt es 0 Anfragen an fremde Server und 0 Verstöße gegen die unveränderten Sicherheitsvorgaben.
- <a id="sc-007"></a>**SC-007**: Jochen gibt jeden Schritt anhand der laufenden Anwendung mit erfundenen Daten in drei
  Bildschirmbreiten frei, bevor der nächste beginnt.

## Assumptions

- Die Technik ist entschieden (Jochen 2026-12-26): Tailwind CSS. Einzelheiten und die Begründung der neuen
  Abhängigkeit (Constitution VIII) gehören in den Plan.
- Blau und Gelb stammen aus dem Logo der Organisation. Sie gelten fest für jede Instanz; Farben je Organisation
  bleiben ausgeklammert (006).
- Farben, Abstände und Bildschirmbreiten sind keine fachlichen Grenzwerte und stehen deshalb nicht in den
  Einstellungen.
- Das Programm-Logo lädt der Administrator wie bisher hoch (022); dieses Feature liefert keines mit.
- Rollen, gespeicherte Daten und Datenschutzdokumente ändern sich nicht: Das Feature erhebt, speichert und überträgt
  keine zusätzlichen Daten, bindet keinen fremden Dienst ein (FR-018) und zeigt niemandem mehr als bisher.

## Nicht Teil dieses Features

- Dunkelmodus und wählbare Farben.
- Neue Funktionen, geänderte Texte oder andere Reihenfolge der Eingaben.
- Das PDF des Versicherungsscheins (021) und andere vom Server erzeugte Dokumente.
- Nutzung ohne Verbindung (#86).

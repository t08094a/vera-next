# Feature Specification: Logo der Organisation für Programmoberfläche und Versicherungsschein

**Feature Branch**: `022-organisation-logo`

**Created**: 2026-12-22

**Status**: Draft

**Issue**: [#105](https://github.com/t08094a/vera-next/issues/105)

**Input**: User description: "Issue #105 „Logo der Organisation für Programmoberfläche und
Versicherungsschein“. Der Administrator pflegt in den Organisationseinstellungen (006) zwei Logos:
eines für die Programmoberfläche und eines für den Versicherungsschein (021/#70). PNG und SVG bis
höchstens 1 MB je Datei, Höchstgröße in den Einstellungen pflegbar (Vorgabe 1 MB); SVG mit Skripten
oder externen Verweisen wird abgelehnt. Programm-Logo in der Kopfzeile der Anwendung; Logo für den
Versicherungsschein im Kopf aller Seiten und im Probedokument, links neben dem Vereinsnamen.
Passt der Kopf mit Logo nicht, wird das Logo abgelehnt. Abgeschlossene Versionen behalten ihr
gespeichertes PDF. Beide Logos freiwillig, nicht Teil der Sperre vor der Mandatsanlage. …"

## Clarifications

### Session 2026-12-22

- Q: Soll das Programm-Logo auch ohne Anmeldung neben dem Namen der Organisation erscheinen? →
  A (Jochen): Ja, auf Anmeldeseite, Kontoanlage und Zurücksetzen wie der Name (US2, FR-007).
- Q: Soll das Probedokument das ausgewählte Logo schon vor dem Speichern zeigen? → A (Jochen):
  Ja; Datei auswählen, prüfen, Vorschau und Probedokument ohne Speichern, erst „Speichern“
  übernimmt das Logo (US1, FR-001, FR-004).
- Q: Wie groß darf das Logo im Kopf des Versicherungsscheins höchstens werden? → A (Jochen):
  Höchstens 25 mm hoch und 40 mm breit, proportional eingepasst (FR-004).
- Q: Soll die Grenze für die Bildabmessungen in den Einstellungen pflegbar sein? → A (Jochen):
  Nein, fest als technische Schutzgrenze, nicht von Administratoren änderbar (FR-006).
- Q: Darf ein SVG-Logo Text als Schrift enthalten? → A (Jochen): Nein; ein SVG mit Textelementen
  wird mit dem Hinweis „Text im SVG bitte in Pfade umwandeln“ abgelehnt (US3, FR-003).
- Q: In welchem Bereich dürfen Administratoren die Höchstgröße einstellen? → A (Jochen): 0,1 bis
  2,0 MB in Schritten von 0,1 MB, Voreinstellung 1,0 MB (US4, FR-008).
- Sicherheits- und Datenschutz-Checkliste (checklists/security.md) bewertet; Ergänzungen mit
  Zustimmung von Jochen: Abruf des Logos für den Versicherungsschein, Vorschau, Entfernen
  (FR-001); Obergrenze der Anfrage, PNG ohne Zusatzdaten, Meldungen (FR-002); Positivliste an den
  Plan angeglichen (FR-003); Prüfung im Probedokument (FR-004); Höchstgröße mit erneuter
  Anmeldung und Ereignis (FR-008); Auslieferung (FR-011); Nutzungsgrenze (FR-012). Q: Was
  geschieht beim Abschluss, wenn das gespeicherte Logo nicht gezeichnet werden kann? → A
  (Jochen): Das Dokument entsteht ohne Logo, mit technischem Eintrag ohne Inhalte (FR-010).
- Nach dem Code-Review (Jochen 2026-12-22, „ja“ zu allen Korrekturen): Inhalte von Metadaten und
  Editor-Daten werden geprüft, Stilangaben ohne Rückstrich, höchstens ein eingebettetes Bild
  (FR-003); ein Logo, mit dem das Probedokument größer als 4 MB wird, wird abgelehnt (FR-005); beim
  Abschluss entsteht das Dokument auch dann ohne Logo, wenn der Kopf nur ohne Logo passt oder das
  Dokument mit Logo größer als 5 MB wäre (FR-010).
- Beim Umsetzen (Jochen 2026-12-22): Neben einem 40 mm breiten Logo bricht ein üblicher Briefkopf
  um und passt nicht mehr in den Kopf. → A: Mit Logo werden die Zeilen des Kopfes enger gesetzt
  (1,2-fach statt 1,5-fach der Schriftgröße); ohne Logo bleibt der Kopf unverändert (FR-004).

## Ausgangslage

- Die Organisation (006) hat Name, Kurzname und einen Kontakt für Fragen zum Zugang. Der Name steht
  auf der Anmeldeseite, bei der Kontoanlage und beim Zurücksetzen; nach der Anmeldung zeigen
  Kopfzeile und Fenstertitel „VERA next – <Kurzname>“ (006 US2).
- 021 hat den Briefkopf des Versicherungsscheins (Vorstand, Geschäftsführer, Geschäftsstelle,
  Bankverbindung, Webadresse, feste Texte) auf der Seite „Organisation“ ergänzt, ausdrücklich ohne
  Logo (021 FR-011). Das Fax wird nicht mehr unterstützt.
- Der Kopf jeder Seite des Versicherungsscheins enthält Vereinsname, Webadresse, Titel,
  Geschäftsstelle und Vorstand; rechts oben bleibt eine Fläche für den Prüfcode frei (021 FR-010).
  Passt der Kopf nicht, wird der Briefkopf beim Speichern abgelehnt (021 FR-020).
- Das Dokument einer Version entsteht beim Abschluss und wird unveränderlich mit ihr gespeichert
  (021 FR-002, FR-015). Ein Probedokument mit erfundenen Daten lässt sich beim Pflegen des
  Briefkopfs herunterladen (021 FR-020).
- Bisher nimmt VERA nur Fotos von Positionen entgegen (010 FR-020 bis FR-022): JPEG oder PNG, am
  Inhalt erkannt, Abmessungen vor dem Einlesen geprüft und ohne Metadaten neu geschrieben; SVG
  nimmt VERA noch nirgends an.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Logo auf dem Versicherungsschein (Priority: P1)

Ein Administrator wählt auf der Seite „Organisation“ das Logo des Vereins für den
Versicherungsschein aus, prüft mit dem Probedokument, wie es aussieht, und speichert es erst dann.
Jede danach abgeschlossene Version trägt das Logo im Kopf jeder Seite, links neben dem
Vereinsnamen.

**Why this priority**: Der Versicherungsschein ist das Dokument, das die Mitglieder unterschreiben
und aufbewahren; das Logo macht ihn als Schreiben des Vereins erkennbar, wie im Altsystem.

**Independent Test**: Logo (PNG) auswählen, Probedokument herunterladen, speichern, eine Version abschließen
und ihr Dokument herunterladen: Logo im Kopf jeder Seite links neben dem Vereinsnamen; ein vorher
erzeugtes Dokument einer älteren Version ist unverändert.

**Acceptance Scenarios**:

1. **Given** ein Administrator wählt ein gültiges PNG- oder SVG-Logo für den Versicherungsschein
   aus, **When** VERA es geprüft hat, **Then** zeigt die Seite eine Vorschau, und noch ist nichts
   gespeichert; danach abgeschlossene Versionen tragen das bisherige Logo bzw. keines.
2. **Given** ein ausgewähltes, noch nicht gespeichertes Logo, **When** der Administrator das
   Probedokument herunterlädt, **Then** zeigt es dieses Logo im Kopf jeder Seite links neben dem
   Vereinsnamen, unverzerrt, und es wird nichts gespeichert. Ohne ausgewählte Datei zeigt es das
   gespeicherte Logo.
3. **Given** ein ausgewähltes Logo und eine erneute Anmeldung in den letzten 5 Minuten, **When** der
   Administrator „Speichern“ wählt, **Then** wird das Logo übernommen, und ein Sicherheitsereignis
   „Organisation geändert“ sowie ein Eintrag im Änderungsverlauf entstehen.
4. **Given** ein gespeichertes Logo, **When** eine Vertrauensperson danach eine Version abschließt,
   **Then** trägt deren Dokument das Logo im Kopf jeder Seite (Versicherungsschein und Inhalt).
5. **Given** eine Version, die vor dem Hochladen, Ersetzen oder Entfernen abgeschlossen wurde,
   **When** ihr Dokument abgerufen wird, **Then** ist es dieselbe Datei wie bei ihrem Abschluss.
6. **Given** ein Logo, mit dem Vereinsname und Briefkopf nicht mehr in den Kopf passen, **When**
   der Administrator es auswählt, **Then** wird es schon bei der Prüfung mit dem Hinweis abgelehnt,
   dass der Kopf mit diesem Logo zu lang ist; es lässt sich nicht speichern, das bisherige Logo
   bleibt.
7. **Given** ein gespeichertes Logo, **When** der Administrator es entfernt, **Then** tragen danach
   abgeschlossene Versionen kein Logo, und der Kopf sieht aus wie vor diesem Feature.

---

### User Story 2 - Logo in der Programmoberfläche (Priority: P2)

Ein Administrator lädt ein Logo für die Programmoberfläche hoch. Danach sehen alle Benutzer es in
der Kopfzeile der Anwendung neben „VERA next – <Kurzname>“ und schon auf der Anmeldeseite neben dem
Namen der Organisation, und erkennen ihre Instanz auf einen Blick.

**Why this priority**: Das Logo stärkt das Erkennen der eigenen Instanz (006 US2), ist aber für die
Arbeit nicht nötig.

**Independent Test**: Programm-Logo hochladen, als Vertrauensperson anmelden: Logo in der
Kopfzeile; Logo entfernen: Kopfzeile wie vorher.

**Acceptance Scenarios**:

1. **Given** ein gespeichertes Programm-Logo, **When** ein angemeldeter Benutzer (jede Rolle) eine
   beliebige Seite öffnet, **Then** zeigt die Kopfzeile das Logo links neben „VERA next –
   <Kurzname>“, mit dem Namen der Organisation als Alternativtext.
2. **Given** kein Programm-Logo, **Then** zeigt die Kopfzeile nur den Text wie bisher, ohne
   Platzhalter.
3. **Given** ein neues oder entferntes Programm-Logo, **When** ein Benutzer danach eine Seite neu
   lädt, **Then** sieht er den neuen Stand.
4. **Given** die Anmeldeseite, die Kontoanlage oder das Zurücksetzen ohne Anmeldung, **Then**
   steht das Programm-Logo neben dem Namen der Organisation (Jochen 2026-12-22); es ist damit wie
   der Name ohne Anmeldung abrufbar, Zeitpunkt und Urheber der Änderung nicht.

---

### User Story 3 - Ungültige und gefährliche Dateien abweisen (Priority: P1)

Ein Administrator wählt versehentlich eine falsche Datei, oder ein übernommenes
Administratorkonto versucht, eine präparierte Datei einzuschleusen. VERA nimmt nur echte PNG- und
SVG-Bilder bis zur Höchstgröße an und lehnt alles andere mit einer verständlichen Meldung ab.

**Why this priority**: Das Programm-Logo erscheint jedem Benutzer; eine Datei mit ausführbarem
Inhalt würde bei allen laufen. SVG ist ein neues, besonders heikles Format (010 kennt nur JPEG und
PNG).

**Independent Test**: Nacheinander eine zu große Datei, ein umbenanntes PDF mit Endung `.png`, ein
SVG mit Skript, ein SVG mit externem Bild und eine beschädigte PNG hochladen: alle abgelehnt, das
bisherige Logo bleibt, keine Inhalte der Datei in Logs oder Meldungen.

**Acceptance Scenarios**:

1. **Given** eine Datei über der Höchstgröße, **When** sie hochgeladen wird, **Then** wird sie mit
   „Die Datei ist größer als <Höchstgröße>“ abgelehnt.
2. **Given** eine Datei, deren Inhalt kein PNG oder SVG ist (unabhängig von Endung und angegebenem
   Typ), **Then** wird sie mit „Nur PNG oder SVG“ abgelehnt.
3. **Given** ein SVG mit Skript, Ereignis-Attribut (z. B. `onload`), eingebettetem HTML, Verweis
   auf externe Inhalte (Bilder, Schriften, Stylesheets, Links) oder externen Entitäten, **Then**
   wird es mit „Das SVG enthält nicht erlaubte Inhalte“ abgelehnt und nicht bereinigt
   gespeichert.
4. **Given** ein SVG mit Textelementen, **Then** wird es mit „Text im SVG bitte in Pfade
   umwandeln“ abgelehnt.
5. **Given** eine beschädigte oder nicht lesbare Bilddatei oder ein Bild mit unzulässigen
   Abmessungen (FR-006), **Then** wird sie mit „Die Datei kann nicht gelesen werden“ abgelehnt.
6. **Given** eine abgelehnte Datei, **Then** bleibt das bisherige Logo unverändert, und weder der
   Inhalt noch der Dateiname erscheinen in technischen Logs oder Fehlermeldungen.

---

### User Story 4 - Höchstgröße der Logos pflegen (Priority: P3)

Ein Administrator ändert die Höchstgröße für Logo-Dateien in den Einstellungen, etwa weil der
Verein nur ein großes Logo hat.

**Why this priority**: Grenzwerte gehören in die Einstellungen, nicht in den Code; die Vorgabe
1 MB reicht in der Regel.

**Independent Test**: Höchstgröße auf 0,5 MB setzen, ein Logo mit 0,8 MB hochladen: abgelehnt;
wieder 1 MB setzen: angenommen.

**Acceptance Scenarios**:

1. **Given** die Einstellungen, **When** ein Administrator eine gültige Höchstgröße speichert,
   **Then** gilt sie für alle danach hochgeladenen Logos, mit Änderungsverlauf wie die übrigen
   Einstellungen; bereits gespeicherte Logos bleiben.
2. **Given** ein Wert außerhalb des zulässigen Bereichs (FR-008), **Then** wird er mit Feldfehler
   abgelehnt.

---

### Edge Cases

- Sehr breites oder sehr hohes Logo: Es wird unverzerrt in die Logo-Fläche von 25 × 40 mm
  eingepasst (FR-004), ein Querformat-Logo also höchstens 40 mm breit und entsprechend niedriger;
  wird der Platz für Vereinsname und Briefkopf dadurch zu klein, wird das Logo abgelehnt
  (US1 Szenario 6).
- Briefkopf oder Vereinsname werden später länger, sodass sie mit dem gespeicherten Logo nicht mehr
  passen: Das Speichern des Briefkopfs bzw. Namens wird wie heute abgelehnt (021 FR-020), mit dem
  Hinweis, dass der Kopf zu lang ist; das Entfernen des Logos ist eine Lösung.
- SVG ohne Angabe von Breite und Höhe, aber mit Ansichtsbereich: wird nach dem Ansichtsbereich
  eingepasst; SVG ohne beides wird als nicht lesbar abgelehnt.
- PNG mit Transparenz: Transparenz bleibt erhalten, im Dokument auf weißem Grund.
- Zwei Administratoren ändern gleichzeitig: Die zweite Änderung wird als veraltet abgelehnt (006
  US3 Szenario 3).
- Ohne erneute Anmeldung in den letzten 5 Minuten: Hochladen und Entfernen werden abgelehnt und
  eine erneute Anmeldung verlangt (006).
- Keine Organisation angelegt: Logos können erst nach der Organisation hochgeladen werden.
- Das Dokument einer Version mit Logo wäre größer als 5 MB: Der Abschluss wird abgelehnt (021
  FR-002); durch die Höchstgröße der Logos (FR-008) tritt das praktisch nicht ein.
- Wiederherstellung aus einer Sicherung: Logos sind Teil der Organisationsdaten und werden mit
  ihnen gesichert und wiederhergestellt.

## Requirements *(mandatory)*

### Functional Requirements

- <a id="fr-001"></a>**FR-001**: Administratoren MÜSSEN auf der Seite „Organisation“ je ein Logo
  für die Programmoberfläche und für den Versicherungsschein hochladen, ersetzen und entfernen
  können (Jochen 2026-12-22): Eine ausgewählte Datei wird zuerst geprüft (FR-002, FR-003, FR-005,
  FR-006) und als Vorschau gezeigt, ohne gespeichert zu werden; die Vorschau erscheint erst nach
  erfolgreicher Prüfung und nur als Bild. Erst „Speichern“ übernimmt die Datei. Das
  Speichern prüft erneut und geschieht mit erneuter Anmeldung, Schutz vor gleichzeitiger Änderung, Sicherheitsereignis
  „Organisation geändert“ und Änderungsverlauf wie in 006. Der Verlauf nennt, welches Logo
  hochgeladen, ersetzt oder entfernt wurde, mit Dateityp, Größe und Prüfsumme, nicht das Bild
  selbst; frühere Logos werden nicht aufbewahrt, und Entfernen löscht das Bild vollständig. Nur
  Administratoren DÜRFEN Logos prüfen und ändern und das gespeicherte Logo für den
  Versicherungsschein abrufen (das Programm-Logo ist öffentlich, FR-007); Zugriffe anderer Rollen
  werden verweigert und als Sicherheitsereignis protokolliert (006 FR-002).
- <a id="fr-002"></a>**FR-002**: VERA MUSS nur Dateien annehmen, deren Inhalt ein gültiges PNG oder
  SVG ist; Endung und vom Browser angegebener Typ allein genügen nicht. Anfragen über 2 MB (der
  größten einstellbaren Höchstgröße, 2.000.000 Byte) MÜSSEN abgelehnt werden, ohne dass ihr Inhalt gelesen wird;
  Dateien über der eingestellten Höchstgröße (FR-008), bevor sie verarbeitet werden. Ein PNG MUSS
  ohne Zusatzdaten (Metadaten, Textblöcke) neu geschrieben werden; gespeichert und ausgeliefert
  wird nur das neu geschriebene Bild. Jede Ablehnung nennt den Grund (zu groß, falscher Typ, nicht
  erlaubte Inhalte, Text im SVG, nicht lesbar, Kopf zu lang), aber keine technischen Einzelheiten
  wie Fehler des Lesens oder Stellen in der Datei; das bisherige Logo bleibt unverändert.
- <a id="fr-003"></a>**FR-003**: Ein SVG MUSS abgelehnt (nicht bereinigt) werden, wenn es Skripte,
  Ereignis-Attribute, eingebettetes HTML oder andere Fremdinhalte, Animationen mit Verweisen,
  Verweise auf externe Inhalte (Bilder, Schriften, Stylesheets, Links, auch `data:` mit anderem
  Inhalt als PNG) oder Dokumenttyp- bzw. Entitätsdeklarationen enthält. Ein SVG mit Textelementen
  MUSS mit dem Hinweis „Text im SVG bitte in Pfade umwandeln“ abgelehnt werden (Jochen
  2026-12-22), damit das Logo in Kopfzeile, Vorschau und Versicherungsschein gleich aussieht.
  Angenommen werden nur Zeichenelemente (Pfade und Grundformen), Gruppen, Definitionen, Symbole
  und deren Verwendung über interne Verweise, Farbverläufe, Muster, Masken, Beschneidungen, Titel
  und Beschreibung, Stilangaben ohne `url()` außer auf interne Ziele, ohne `@import` und ohne
  `javascript:`, sowie eingebettete PNG-Bilder, die wie ein PNG-Logo geprüft werden (Typ,
  Abmessungen nach FR-006), höchstens eines je SVG. Stilangaben dürfen keinen Rückstrich enthalten
  (CSS-Maskierung). Metadaten und Angaben von Grafikprogrammen (z. B. Inkscape) sind erlaubt, weil
  sie nicht dargestellt werden; SVG- oder HTML-Elemente, Skripte und Ereignis-Attribute sind auch
  darin verboten. Die Prüfung MUSS vollständig erfolgen, bevor das SVG
  zum Zeichnen gelesen wird; beim Zeichnen (Vorschau im Server, Versicherungsschein) DÜRFEN keine
  externen Inhalte geladen werden.
- <a id="fr-004"></a>**FR-004**: Das Logo für den Versicherungsschein MUSS im Kopf jeder Seite
  (Versicherungsschein und Inhalt) links neben dem Vereinsnamen stehen (Jochen 2026-12-22), in
  einer Logo-Fläche von höchstens 25 mm Höhe und 40 mm Breite (Jochen 2026-12-22), proportional
  eingepasst (so groß wie möglich, ohne eine der beiden Grenzen zu überschreiten) und nie
  verzerrt; Vereinsname und Briefkopf rücken um die Breite des eingepassten Logos nach rechts, die Fläche für den
  Prüfcode (021 FR-010) bleibt frei; neben dem Logo stehen die Zeilen des Kopfes enger (1,2-fach
  statt 1,5-fach der Schriftgröße, Jochen 2026-12-22). Ohne Logo bleibt der Kopf wie in 021. Das Probedokument (021
  FR-020) zeigt das ausgewählte, noch nicht gespeicherte Logo, sonst das gespeicherte, und speichert
  nichts; die ausgewählte Datei durchläuft dabei dieselben Prüfungen wie beim Prüfen und Speichern
  (FR-002, FR-003, FR-005, FR-006).
- <a id="fr-005"></a>**FR-005**: Beim Prüfen und beim Speichern des Logos für den Versicherungsschein MUSS VERA
  prüfen, dass Vereinsname und Briefkopf mit diesem Logo in den Kopf passen (wie 021 FR-020);
  sonst wird es mit dem Hinweis „Mit diesem Logo ist der Kopf des Versicherungsscheins zu lang“
  abgelehnt. Wird das Probedokument mit dem Logo größer als 4 MB, wird es als zu groß abgelehnt,
  damit Dokumente unter 5 MB bleiben (021 FR-002). Beim Speichern des Briefkopfs und beim Ändern des Vereinsnamens gilt die Prüfung aus
  021 FR-020 mit dem gespeicherten Logo.
- <a id="fr-006"></a>**FR-006**: Bilder MÜSSEN Abmessungen von mindestens 16 und höchstens 5.000
  Bildpunkten je Seite haben (Schutz vor speicherfressenden Bildern); SVG werden nach ihrer Breite
  und Höhe bzw. ihrem Ansichtsbereich beurteilt. Diese technische Schutzgrenze ist kein fachlicher
  Grenzwert, ist fest und wird nicht von Administratoren gepflegt (Jochen 2026-12-22), damit
  auch ein übernommenes Administratorkonto sie nicht abschalten kann; sie ist in der
  Betriebsdokumentation beschrieben.
- <a id="fr-007"></a>**FR-007**: Das Programm-Logo MUSS nach der Anmeldung auf jeder Seite in der
  Kopfzeile links neben „VERA next – <Kurzname>“ stehen und ohne Anmeldung auf der Anmeldeseite,
  bei der Kontoanlage und beim Zurücksetzen neben dem Namen der Organisation (006 US2; Jochen
  2026-12-22); ohne Anmeldung ist nur das Bild abrufbar, nicht Zeitpunkt oder Urheber der
  Änderung. Es wird auf eine einheitliche Höhe eingepasst,
  unverzerrt, mit dem Namen der Organisation als Alternativtext; ohne Logo bleibt die Kopfzeile wie
  bisher. Ein SVG MUSS so angezeigt werden, dass enthaltene Inhalte nie als Skript oder Markup im
  Kontext der Anwendung ausgeführt werden können, auch wenn die Prüfung nach FR-003 versagt.
  Nach einer Änderung sehen Benutzer beim nächsten Laden einer Seite den neuen Stand.
- <a id="fr-008"></a>**FR-008**: Administratoren MÜSSEN die Höchstgröße für Logo-Dateien in den
  Einstellungen pflegen können: 0,1 bis 2,0 MB in Schritten von 0,1 MB (1 MB = 1.000.000 Byte), Voreinstellung 1,0 MB
  (beides Jochen 2026-12-22), mit erneuter Anmeldung, Schutz vor gleichzeitiger Änderung,
  Sicherheitsereignis „Organisation geändert“ und Änderungsverlauf wie die Logos (FR-001). Eine
  Änderung gilt für danach hochgeladene Logos; gespeicherte Logos bleiben.
- <a id="fr-009"></a>**FR-009**: Beide Logos sind freiwillig und DÜRFEN NICHT zu den
  Pflichtangaben gehören, ohne die keine Mandate angelegt und keine Versionen abgeschlossen werden
  (021 FR-021).
- <a id="fr-010"></a>**FR-010**: Das Logo für den Versicherungsschein MUSS beim Abschluss einer
  Version so in ihr Dokument eingehen, wie es dann gespeichert ist; spätere Änderungen oder das
  Entfernen ändern gespeicherte Dokumente nicht (021 FR-002, FR-015). Das Dokument bleibt ohne
  aktive Inhalte (021 FR-019); ein SVG wird als Zeichnung eingebettet, nicht als Datei. Kann das
  gespeicherte Logo beim Abschluss nicht gezeichnet werden, passt der Kopf nur ohne Logo (etwa nach
  gleichzeitigen Änderungen von Logo und Briefkopf) oder wäre das Dokument mit Logo größer als
  5 MB, MUSS das Dokument ohne Logo entstehen und der Abschluss gelingen; ein technischer Eintrag ohne Inhalte hält das fest (Jochen
  2026-12-22).
- <a id="fr-011"></a>**FR-011**: Inhalte und Dateinamen hochgeladener Dateien DÜRFEN nicht in
  technischen Logs, Fehlermeldungen oder Sicherheitsereignissen erscheinen; Logos werden
  außerhalb ausführbarer Pfade gespeichert und nur als Bild ausgeliefert, nie als Seite oder
  Download zum Öffnen: mit dem Inhaltstyp des geprüften Typs, ohne dass der Browser den Typ raten
  darf, zur Anzeige statt zum Herunterladen und mit einer Sicherheitsrichtlinie, die auch beim
  direkten Öffnen der Adresse jedes Skript und jedes Nachladen verhindert.
- <a id="fr-012"></a>**FR-012**: Prüfungen, Probedokumente mit ausgewählter Datei und Speicherungen
  von Logos MÜSSEN je Konto auf höchstens 60 je Stunde begrenzt sein; darüber wird mit „Zu viele
  Versuche, bitte später erneut“ abgelehnt. Diese technische Schutzgrenze ist fest und wird nicht
  von Administratoren gepflegt (wie FR-006).

### Key Entities

- **Logo**: Bild der Organisation in einer von zwei Verwendungen (Programmoberfläche,
  Versicherungsschein); Dateityp (PNG oder SVG), Inhalt, Größe, Abmessungen, Prüfsumme, Zeitpunkt
  und Benutzerkennung der letzten Änderung. Höchstens ein Logo je Verwendung; gehört zur
  Organisation (006).
- **Höchstgröße für Logos**: Einstellung in MB mit Voreinstellung 1,0 und Änderungsverlauf.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ein Administrator wählt ein Logo aus, prüft es im Probedokument und speichert es in
  unter 2 Minuten.
- **SC-002**: 100 % der Testdateien mit ausführbarem oder externem Inhalt (Skripte,
  Ereignis-Attribute, externe Verweise, Entitäten, falscher Typ) werden abgelehnt; keine davon wird
  gespeichert oder angezeigt.
- **SC-003**: Jedes Dokument einer nach dem Hochladen abgeschlossenen Version zeigt das Logo auf
  jeder Seite; jedes vorher gespeicherte Dokument ist nach Hochladen, Ersetzen oder Entfernen
  byte-gleich.
- **SC-004**: Das Programm-Logo erscheint nach einer Änderung spätestens beim nächsten Laden einer
  Seite für alle Benutzer.
- **SC-005**: Ohne Logo sehen Kopfzeile und Versicherungsschein genauso aus wie vor diesem Feature.

## Assumptions

- Ein Logo je Verwendung genügt; mehrere Logos zur Auswahl oder je Druckprofil (#71) sind nicht
  Teil dieses Features.
- Frühere Logos werden nicht aufbewahrt; der Verlauf hält nur fest, dass und wann sich ein Logo
  geändert hat. Ein Logo ist ein Zeichen des Vereins, kein Bild einer Person; für seinen Inhalt ist
  der Administrator verantwortlich. VERA behandelt es nicht als personenbezogene Angabe, es
  unterliegt keiner Löschfrist nach 004. Personenbezogen ist nur die Benutzerkennung im Verlauf;
  sie wird wie in 006 nach 731 Tagen gelöscht.
- Für den Druck genügt ein PNG mit etwa 300 Bildpunkten pro Zoll in der Logo-Fläche; VERA weist
  nicht auf eine geringe Auflösung hin.
- Fensterabbild (Favicon) und Titel des Browserfensters bleiben unverändert.
- Mit höchstens 2,0 MB je Logo bleibt das Dokument einer Version sicher unter der Grenze von 5 MB
  (021 FR-002).

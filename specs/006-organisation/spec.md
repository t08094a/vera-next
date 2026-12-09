# Feature Specification: Organisation

**Feature Branch**: `006-organisation`

**Created**: 2026-12-09

**Status**: Draft

**Input**: User description: "Anlage und Pflege der Organisation durch den Administrator. Aus Spec 001 ausgelagert (001 Clarifications, Out of Scope, Annahmen: Die Organisation der Instanz ist angelegt, bevor Vertrauenspersonen das System nutzen; bis dahin wird sie für Entwicklung und Test vorbereitet bereitgestellt). Letzter offener Teil von Freigabepunkt P-13 (docs/operations/production-readiness.md)."

## Ausgangslage

- Eine Instanz dient genau einer Organisation (001 FR-009); für eine weitere Organisation
  wird eine neue Instanz mit eigener Datenhaltung angelegt. Mehrere Organisationen je Instanz
  sind und bleiben ausgeschlossen.
- Heute kennt VERA die Organisation nur an fest hinterlegten Stellen: im Titel der Anwendung
  („VERA next“), in der Liste der Kontextwörter für Passwörter (001 FR-054,
  `identity/context-words.txt`) und im freigegebenen Text der Datenschutzhinweise (002 FR-025).
  Keine Funktion liest Angaben der Organisation aus der Datenhaltung.
- Der Schlüsselsatz der Organisation (ADR 0005) gehört zum Betrieb, nicht zu diesem Feature.

## Clarifications

### Session 2026-12-09

- Q (Annahme, bestätigt 2026-12-09): Wer legt die Organisation an? → A: Ein Administrator über
  die Oberfläche, nicht der Betreiber per Konfiguration (001 Clarifications).
- Q (Annahme, bestätigt 2026-12-09): Muss die Organisation angelegt sein, bevor
  Vertrauenspersonen VERA nutzen? → A: Ja. Solange sie fehlt, können keine Einladungscodes
  erzeugt werden; die Ersteinrichtung des ersten Administrators (002 US5) bleibt möglich
  (FR-004).
- Q (Annahme, bestätigt 2026-12-09): Bleiben die Datenschutzhinweise statische, vom Verantwortlichen freigegebene
  Texte? → A: Ja (002 research R16). Dieses Feature setzt keine Angaben der Organisation in die
  Hinweise ein; der Platzhalter in den Hinweisen zum Zurücksetzen bleibt ein eigener
  Freigabepunkt (P-16).
- Q: Welche Angaben gehören zur Organisation? → A: Name, Kurzname und ein Kontakt für Fragen zum
  Zugang (Bezeichnung, E-Mail-Adresse und/oder Telefonnummer), öffentlich angezeigt; keine
  weiteren Stammdaten (FR-005, FR-009).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Organisation bei der Einrichtung anlegen (Priority: P1)

Auf einer neuen Instanz hat sich der erste Administrator mit dem Einrichtungscode ein Konto
angelegt (002 US5). Bevor er Vertrauenspersonen einladen kann, fordert VERA ihn auf, die
Angaben der Organisation zu erfassen. Nach dem Speichern ist die Organisation angelegt, und
Einladungscodes können erzeugt werden.

**Why this priority**: Ohne angelegte Organisation darf keine Vertrauensperson VERA nutzen
(001 Annahmen). Bisher wird sie nur für Entwicklung und Test vorbereitet; für den
Produktivbetrieb fehlt der Weg, sie anzulegen (P-13).

**Independent Test**: Neue Instanz ohne Organisation einrichten, als erster Administrator
anmelden, prüfen, dass das Erzeugen eines Einladungscodes abgewiesen wird, die Angaben
erfassen und prüfen, dass danach ein Einladungscode erzeugt werden kann.

**Acceptance Scenarios**:

1. **Given** eine Instanz ohne Organisation und ein angemeldeter Administrator, **When** er
   die Verwaltung öffnet, **Then** zeigt VERA als ersten Schritt die Erfassung der Organisation
   und weist darauf hin, dass ohne sie keine Einladungscodes erzeugt werden können.
2. **Given** eine Instanz ohne Organisation, **When** ein Administrator einen Einladungscode
   erzeugen will (über die Oberfläche oder direkt über die Schnittstelle), **Then** wird kein
   Code erzeugt, und die Antwort nennt als Grund die fehlende Organisation.
3. **Given** eine Instanz ohne Organisation, **When** der Administrator alle Pflichtangaben
   gültig erfasst und speichert, **Then** ist die Organisation angelegt, ein Sicherheitsereignis
   „Organisation angelegt“ mit Benutzerkennung und Zeitpunkt ist gespeichert, und
   Einladungscodes können erzeugt werden.
4. **Given** eine Instanz mit angelegter Organisation, **When** jemand eine zweite
   Organisation anlegen will, **Then** wird das abgewiesen; es gibt höchstens eine Organisation
   je Instanz (001 FR-009).
5. **Given** eine Eingabe mit fehlender Pflichtangabe, zu langem Wert, unzulässigen Zeichen
   (z. B. Steuerzeichen, Markup) oder unbekannten Feldern, **When** sie gespeichert werden soll,
   **Then** wird nichts gespeichert, und VERA nennt je Feld den Fehler, ohne die Eingabe zu
   verändern.

---

### User Story 2 - Organisation erkennen (Priority: P1)

Eine Vertrauensperson öffnet VERA. Schon auf der Anmeldeseite und bei der Kontoanlage sieht
sie den Namen ihrer Organisation und weiß, dass sie richtig ist. Nach der Anmeldung steht der
Kurzname in der Kopfzeile und im Titel des Browserfensters.

**Why this priority**: Wer mehrere Instanzen kennt oder einen gefälschten Link erhält, soll
die eigene Instanz erkennen. Der Name ist bisher nirgends zu sehen.

**Independent Test**: Organisation anlegen, Anmeldeseite, Kontoanlage und eine Seite nach der
Anmeldung öffnen und prüfen, dass Name bzw. Kurzname angezeigt und als Text (nicht als Markup)
dargestellt werden.

**Acceptance Scenarios**:

1. **Given** eine angelegte Organisation, **When** jemand ohne Anmeldung die Anmeldeseite,
   die Kontoanlage oder das Zurücksetzen öffnet, **Then** sieht er den Namen der Organisation
   und den Kontakt für Fragen zum Zugang; Zeitpunkt und Urheber von Änderungen sieht er nicht.
2. **Given** ein angemeldeter Benutzer, **When** er eine beliebige Seite öffnet, **Then**
   zeigen Kopfzeile und Fenstertitel „VERA next – <Kurzname>“.
3. **Given** ein Name mit Zeichen wie `<`, `&` oder Anführungszeichen, **When** er angezeigt
   wird, **Then** erscheint er wörtlich und wird nirgends als Markup oder Skript ausgeführt.
4. **Given** eine Instanz ohne Organisation, **When** jemand die Anmeldeseite öffnet, **Then**
   zeigt sie nur „VERA next“ und keinen Platzhalter oder Fehler.

---

### User Story 3 - Angaben der Organisation ändern (Priority: P2)

Die Organisation ändert ihre Anschrift oder ihren Namen. Ein Administrator passt die Angaben
in VERA an. Die Änderung ist nachvollziehbar: wer, wann, welches Feld, alter und neuer Wert.

**Why this priority**: Die Angaben ändern sich selten, müssen aber korrigierbar sein. Weil
Benutzer dem angezeigten Namen und Kontakt vertrauen, ist eine unbemerkte Änderung durch ein
übernommenes Administratorkonto ein Risiko.

**Independent Test**: Angelegte Organisation ändern, prüfen, dass die neue Angabe sofort
angezeigt wird, das Sicherheitsereignis alten und neuen Wert enthält und eine Änderung ohne
erneute Anmeldung abgewiesen wird.

**Acceptance Scenarios**:

1. **Given** ein Administrator mit erneuter Anmeldung in den letzten 5 Minuten, **When** er
   eine Angabe gültig ändert und speichert, **Then** gilt die neue Angabe für alle
   nachfolgenden Seitenaufrufe, ein Sicherheitsereignis „Organisation geändert“ enthält
   Benutzerkennung, Zeitpunkt und geänderte Felder, und der Änderungsverlauf zeigt alte und neue
   Werte.
2. **Given** ein Administrator ohne erneute Anmeldung in den letzten 5 Minuten, **When** er
   eine Änderung speichern will, **Then** wird nichts geändert und eine erneute Anmeldung
   verlangt (wie 003).
3. **Given** zwei Administratoren ändern gleichzeitig dieselbe Organisation, **When** der
   zweite speichert, **Then** wird seine Änderung abgewiesen, weil er einen veralteten Stand
   bearbeitet hat; keine Änderung geht unbemerkt verloren.
4. **Given** ein Benutzer ohne Rolle Administrator (auch eine Vertrauensperson oder ein
   Benutzer mit Rolle Export), **When** er die Angaben ändern oder die Verwaltungsansicht der
   Organisation abrufen will, **Then** wird der Zugriff verweigert und als Sicherheitsereignis
   protokolliert.
5. **Given** ein Administrator, **When** er die Verwaltungsansicht öffnet, **Then** sieht er
   alle Angaben sowie Zeitpunkt und Benutzerkennung der letzten Änderung.

---

### User Story 4 - Name der Organisation im Passwort abweisen (Priority: P3)

Ein Benutzer wählt ein Passwort, das den Namen oder Kurznamen seiner Organisation enthält.
VERA weist es ab, ohne dass jemand die Liste der Kontextwörter von Hand ergänzen muss.

**Why this priority**: 001 FR-054 verlangt das schon; heute stehen die Wörter fest in einer
Datei, die für jede weitere Organisation von Hand ergänzt werden müsste.

**Independent Test**: Organisation mit Kurzname „Musterverein“ anlegen und prüfen, dass
„MusterVerein2026!x“ bei Kontoanlage und Passwortwechsel abgewiesen wird.

**Acceptance Scenarios**:

1. **Given** eine Organisation mit Kurzname „Musterverein“, **When** ein Benutzer ein Passwort
   wählt, das „musterverein“ ohne Rücksicht auf Groß- und Kleinschreibung enthält, **Then**
   wird es nach 001 FR-054 abgewiesen.
2. **Given** ein Name aus mehreren Wörtern, **When** die Kontextwörter bestimmt werden,
   **Then** zählt jedes Wort ab 4 Zeichen einzeln; Füllwörter wie „für“, „und“, „der“ zählen
   nicht.
3. **Given** eine Änderung des Namens, **When** danach ein Passwort gewählt wird, **Then**
   gelten die Wörter des neuen Namens; bestehende Passwörter bleiben gültig.

---

### Edge Cases

- Die Datenhaltung ist beim Speichern nicht erreichbar oder das Sicherheitsereignis kann nicht
  gespeichert werden: Die Anlage oder Änderung unterbleibt vollständig (wie 003 FR-016).
- Eine Instanz, auf der die Organisation für Entwicklung und Test vorbereitet bereitgestellt
  wurde (001 Annahmen), wird aktualisiert: Die vorbereitete Organisation gilt als angelegt;
  sie wird nicht ein zweites Mal verlangt.
- Eine bestehende Produktivinstanz ohne Organisation wird aktualisiert: Bereits freigeschaltete
  Vertrauenspersonen arbeiten weiter; nur das Erzeugen neuer Einladungscodes ist gesperrt, bis
  ein Administrator die Organisation anlegt.
- Ein Administrator gibt Unicode-Zeichen in verschiedener Zusammensetzung ein (z. B. „ü“ als ein
  oder zwei Zeichen): Gespeichert und verglichen wird in einer einheitlichen Normalform.
- Nach einer Wiederherstellung aus einer Sicherung gilt der Stand der Organisation aus der
  Sicherung; Änderungen danach sind über die Sicherheitsereignisse nachvollziehbar, soweit
  diese erhalten sind.
- Die Organisation kann nicht gelöscht werden. Endet die Nutzung, wird die ganze Instanz
  außer Betrieb genommen (Betrieb, nicht Teil dieses Features).

## Requirements *(mandatory)*

### Functional Requirements

#### Anlage

- **FR-001**: Eine Instanz MUSS höchstens eine Organisation haben (001 FR-009). Eine zweite
  Anlage MUSS abgewiesen werden; es gibt keine Funktion zum Löschen der Organisation.
- **FR-002**: Nur angemeldete Benutzer mit der Rolle Administrator DÜRFEN die Organisation
  anlegen, ändern und ihre Verwaltungsansicht abrufen. Jede dieser Funktionen MUSS unabhängig
  von der Oberfläche Anmeldung und Rolle prüfen; verweigerte Zugriffe MÜSSEN als
  Sicherheitsereignis protokolliert werden.
- **FR-003**: Fehlt die Organisation, MUSS die Verwaltung den Administrator als ersten Schritt
  zur Anlage führen.
- **FR-004**: Solange keine Organisation angelegt ist, DÜRFEN keine Einladungscodes erzeugt
  werden (002); die Ersteinrichtung mit Einrichtungscode (002 FR-026, FR-027) und alle übrigen
  Funktionen bereits freigeschalteter Konten bleiben möglich.

#### Angaben

- **FR-005**: Die Organisation MUSS mindestens folgende Angaben haben:
  - **Name** (Pflicht, 3 bis 150 Zeichen), z. B. „Versicherungsverein für Brandfälle Buchheim“
  - **Kurzname** (Pflicht, 2 bis 30 Zeichen), für Kopfzeile und Fenstertitel
  - **Kontakt für Fragen zum Zugang** (Pflicht): Bezeichnung (2 bis 80 Zeichen) und mindestens
    eins aus E-Mail-Adresse und Telefonnummer; angezeigt auf Anmeldeseite, Kontoanlage und
    Zurücksetzen, damit gesperrte Vertrauenspersonen wissen, an wen sie sich wenden.
  - Weitere Stammdaten (Anschrift, Rechtsform, Aufsicht, Geschäftsjahr) gehören nicht dazu,
    solange keine Funktion sie braucht (Verfassung VIII).
- **FR-006**: Jede Angabe MUSS serverseitig gegen eine Positivliste geprüft werden: Länge,
  Buchstaben und Ziffern (Unicode), Leerzeichen und eine dokumentierte Auswahl an Satzzeichen;
  keine Steuerzeichen, keine führenden oder folgenden Leerzeichen. E-Mail-Adressen und
  Telefonnummern MÜSSEN einem dokumentierten Format entsprechen. Unbekannte Felder MÜSSEN
  abgewiesen werden. Ungültige Eingaben MÜSSEN mit einer Fehlermeldung je Feld abgewiesen und
  DÜRFEN nicht stillschweigend korrigiert werden.
- **FR-007**: Angaben MÜSSEN in Unicode-Normalform NFC gespeichert werden.

#### Anzeige

- **FR-008**: Der Name MUSS auf Anmeldeseite, Kontoanlage und Zurücksetzen angezeigt werden,
  der Kurzname nach der Anmeldung in Kopfzeile und Fenstertitel („VERA next – <Kurzname>“).
  Ohne Organisation erscheint nur „VERA next“.
- **FR-009**: Ohne Anmeldung DÜRFEN nur Name und die ausdrücklich als öffentlich festgelegten
  Angaben abrufbar sein (Name, Kurzname und Kontakt für Fragen zum Zugang);
  Zeitpunkt und Urheber von Änderungen DÜRFEN nur Administratoren sehen.
- **FR-010**: Angaben der Organisation MÜSSEN überall als Text ausgegeben und für den
  jeweiligen Kontext kodiert werden; sie DÜRFEN nie als Markup, Skript oder Teil einer URL
  interpretiert werden.

#### Änderung

- **FR-011**: Administratoren MÜSSEN alle Angaben ändern können. Anlage und Änderung MÜSSEN
  eine erneute Anmeldung innerhalb der letzten 5 Minuten voraussetzen (wie 003).
- **FR-012**: Eine Änderung auf Grundlage eines veralteten Stands MUSS abgewiesen werden
  (keine verlorene Änderung bei gleichzeitiger Bearbeitung).
- **FR-013**: Anlage und jede Änderung MÜSSEN als Sicherheitsereignis mit Benutzerkennung,
  Zeitpunkt und betroffenen Feldern gespeichert werden; alte und neue Werte MÜSSEN in einem nur
  für Administratoren lesbaren Änderungsverlauf stehen, auf den das Ereignis verweist (Werte
  erscheinen nie im Sicherheitsereignis selbst, research R4). Kann Ereignis oder Verlauf nicht
  gespeichert werden, MUSS der Vorgang vollständig unterbleiben.
- **FR-014**: Eine geänderte Angabe MUSS spätestens beim nächsten Seitenaufruf überall
  angezeigt werden.

#### Kontextwörter für Passwörter

- **FR-015**: Die Kontextwörter nach 001 FR-054 MÜSSEN zusätzlich zur dokumentierten Liste den
  Kurznamen und jedes Wort des Namens mit mindestens 4 Zeichen enthalten, ausgenommen eine
  dokumentierte Liste von Füllwörtern. Verglichen wird ohne Rücksicht auf Groß- und
  Kleinschreibung, Umlaute auch in Umschreibung (ä = ae). Nach einer Änderung gelten die neuen
  Wörter für jede danach geprüfte Passwortwahl; bestehende Passwörter bleiben gültig.

#### Aufbewahrung und Betrieb

- **FR-016**: Die Angaben der Organisation MÜSSEN so lange gespeichert bleiben, wie die
  Instanz besteht. Die Sicherheitsereignisse zu Anlage und Änderung unterliegen den Fristen für
  Sicherheitsereignisse aus 004 (2 Jahre); enthalten sie personenbezogene Angaben (z. B. Name
  einer Kontaktperson), gilt dieselbe Frist.
- **FR-017**: Eine für Entwicklung und Test vorbereitete Organisation (001 Annahmen) MUSS als
  angelegt gelten. Für Produktivinstanzen DARF es keinen Weg geben, die Organisation ohne
  Administrator über Konfiguration anzulegen oder zu überschreiben.

### Key Entities

- **Organisation**: Die eine Organisation der Instanz. Angaben nach FR-005, Zeitpunkt der
  Anlage, Zeitpunkt und Benutzerkennung der letzten Änderung, Versionsstand zur Erkennung
  gleichzeitiger Änderungen. Enthält keine Mandatsinhalte und keine Schlüssel.
- **Sicherheitsereignis „Organisation angelegt“ / „Organisation geändert“**: Benutzerkennung,
  Zeitpunkt, betroffene Felder, alte und neue Werte (FR-013).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ein Administrator legt die Organisation auf einer neuen Instanz in unter
  3 Minuten an; zusammen mit 002 SC-006 bleibt die Einrichtung bis zum ersten Einladungscode
  unter 15 Minuten.
- **SC-002**: In 100 % der Versuche ohne angelegte Organisation wird kein Einladungscode
  erzeugt.
- **SC-003**: Jede Anlage und Änderung ist über ein Sicherheitsereignis mit altem und neuem
  Wert nachvollziehbar; Abweisungen durch fehlende Rolle oder fehlende erneute Anmeldung
  ändern in 100 % der Fälle nichts.
- **SC-004**: Keine der Testeingaben mit Markup-, Skript- oder Steuerzeichen wird gespeichert
  oder an irgendeiner Stelle ausgeführt.
- **SC-005**: Ein Passwort, das Kurzname oder ein Wort des Namens enthält, wird in 100 % der
  Fälle abgewiesen.
- **SC-006**: Nach diesem Feature ist P-13 vollständig erfüllt.

## Out of Scope

- Mehrere Organisationen je Instanz oder ein Wechsel der Organisation einer Instanz.
- Schlüsselsatz der Organisation und sein Wechsel (ADR 0005, Betrieb).
- Inhalt der Datenschutzhinweise und Freigabe des Platzhalters `TODO-VERANTWORTLICHER`
  (002 R16, P-16).
- Logo, Farben oder sonstiges Erscheinungsbild je Organisation.
- Löschen der Organisation und Außerbetriebnahme einer Instanz.

## Assumptions

- Die Rolle Administrator, die erneute Anmeldung und die Sicherheitsereignisse aus 002 und 003
  werden wiederverwendet.
- Name und Kurzname sind keine vertraulichen Angaben; ihre Anzeige vor der Anmeldung verrät nur,
  zu welcher Organisation die Instanz gehört.
- Bisher gibt es keine Produktivinstanz mit echten Konten ohne Organisation; der Fall ist
  dennoch geregelt (Edge Cases).
- Die feste Liste der Kontextwörter (`identity/context-words.txt`) bleibt für Produkt- und
  Rollennamen bestehen; organisationsbezogene Einträge können nach Umsetzung daraus entfallen.

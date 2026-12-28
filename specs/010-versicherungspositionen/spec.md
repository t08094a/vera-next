# Feature Specification: Versicherungspositionen

**Feature Branch**: `010-versicherungspositionen`

**Created**: 2026-12-13

**Status**: Draft

**Input**: User description: "Einzelne Versicherungspositionen bestehen aus einem Titel,
optional einer Sortierreihenfolge, Betrag, optional Foto, Bemerkung intern, Bemerkung extern,
Anzahl (default: 1), Beschreibung. Es kann spezielle Positionen, wie z. B. Kfz, [geben]. Bei
diesem soll es möglich sein, auch das Kennzeichen, den Hersteller, Zulassung etc. einzugeben."

## Ausgangslage

- Ein Mandat hat neun feste Versicherungssummen (Erntewert, Totes Inventar, Totes Inventar
  Gewerbebetrieb, Totes Inventar Einzelstücke, Lebendes Inventar, Häusliches Inventar,
  Vorsorgeversicherung, Feuerwehrkosten, Aufräumungs- und Rettungskosten), je ein Euro-Betrag,
  den die Vertrauensperson von Hand erfasst (001 FR-016). „Gesamte Versicherungssumme neu“ und
  „alt“ berechnet der Server (001 FR-018, FR-019); daraus berechnet 009 den Jahresbeitrag.
- Woraus sich eine Summe zusammensetzt (welche Maschinen, Fahrzeuge, Geräte), hält VERA bisher
  nicht fest. Einzelne Positionen gibt es weder im Datenmodell noch in der Oberfläche.
- Mandatsinhalte liegen verschlüsselt im Mandat (001 R20); jede Änderung steht mit alten und
  neuen Werten im Änderungsprotokoll. Anfragen an den Server sind auf 64 KB begrenzt
  (001 FR-044); Bilder gibt es in VERA bisher nicht.
- Ändert eine Vertrauensperson „Optierend“ auf „Ja“, rechnet 008 die Summen außer Häuslichem
  Inventar auf netto um.

## Clarifications

### Session 2026-12-13

- Q: Wie hängen Positionen mit den neun Versicherungssummen zusammen? → A (Jochen): Positionen
  bilden die Summe. Jede Position gehört zu genau einer der neun Summen; hat eine Summe
  mindestens eine Position, berechnet VERA sie als Summe von Betrag × Anzahl ihrer Positionen,
  sonst bleibt sie frei erfassbar. (FR-004, FR-005)
- Q: Welche Sonderarten außer Kfz, mit welchen Feldern? → A (Jochen): „Es kommen zukünftig noch
  weitere hinzu. Aktuell bleibt es dabei.“ Also jetzt „Allgemein“ und „Kfz“ mit Kennzeichen,
  Hersteller, Modell/Typ, Fahrzeugart, Erstzulassung und Fahrzeug-Identnummer; das Modell muss
  weitere Arten ohne Umbau aufnehmen. (FR-010, FR-011)
- Q: Erscheint die Bemerkung extern wie die öffentliche Bemerkung am Mandat, also für den
  Versicherungsnehmer (später im Versicherungsschein)? → A (Jochen): Ja; die interne nie.
  (FR-003)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Positionen eines Mandats erfassen (Priority: P1)

Eine Vertrauensperson öffnet ein eigenes aktives Mandat und legt unter einer Versicherungssumme,
z. B. „Totes Inventar“, Positionen an: Titel, Betrag, Anzahl (vorbelegt 1), Beschreibung,
Bemerkung intern und extern, optional eine Sortierreihenfolge. VERA zeigt je Position Betrag ×
Anzahl und berechnet daraus die Summe.

**Why this priority**: Das ist der Wunsch; ohne Positionen bleibt unklar, wofür eine Summe steht,
und im Schadenfall fehlt der Nachweis.

**Independent Test**: An einem Testmandat drei Positionen unter „Totes Inventar“ anlegen, ändern,
umsortieren und eine entfernen; Summe, Gesamtsumme und Änderungsprotokoll nachrechnen.

**Acceptance Scenarios**:

1. **Given** ein eigenes aktives Mandat ohne Positionen, **When** die Vertrauensperson unter
   „Totes Inventar“ die Position „Mähwerk“ mit 12.500,00 € und Anzahl 2 speichert, **Then** ist
   „Totes Inventar“ 25.000,00 € und nicht mehr von Hand änderbar, und die Gesamtsummen sind nach
   001 FR-018/FR-019 fortgeschrieben.
2. **Given** eine Summe mit Positionen, **When** die letzte Position entfernt wird, **Then** ist
   die Summe wieder von Hand erfassbar und behält ihren letzten Wert. *(Geändert durch 017: Die
   Summe zeigt dann 0,00 €; die Summen 1 bis 4 sind nie von Hand erfassbar.)*
3. **Given** Positionen mit und ohne Sortierreihenfolge, **Then** zeigt VERA zuerst die mit
   Reihenfolge aufsteigend, danach die übrigen nach Titel.
4. **Given** eine gespeicherte Änderung an Positionen, **Then** steht sie im Änderungsprotokoll
   mit Position (Titel), Feld, altem und neuem Wert; ein Foto erscheint dort nur als „Foto
   hinzugefügt/ersetzt/entfernt“.
5. **Given** ein archiviertes Mandat, **Then** sind seine Positionen nur lesbar.

---

### User Story 2 - Kfz mit Fahrzeugangaben erfassen (Priority: P1)

Beim Anlegen einer Position wählt die Vertrauensperson die Art „Kfz“ und erfasst zusätzlich
Kennzeichen, Hersteller, Modell/Typ, Fahrzeugart, Erstzulassung und Fahrzeug-Identnummer.

**Why this priority**: Fahrzeuge sind ausdrücklich gewünscht; ohne Kennzeichen oder
Identnummer lässt sich ein Fahrzeug im Schadenfall nicht eindeutig zuordnen.

**Independent Test**: Eine Kfz-Position mit allen Angaben anlegen, mit ungültigen Angaben
(Erstzulassung in der Zukunft, FIN mit falscher Länge) abweisen lassen, Art auf „Allgemein“
ändern.

**Acceptance Scenarios**:

1. **Given** eine neue Position, **When** „Kfz“ gewählt wird, **Then** erscheinen die
   Fahrzeugfelder; sie sind optional, mindestens Kennzeichen oder Identnummer ist Pflicht.
2. **Given** eine Kfz-Position, **When** die Erstzulassung in der Zukunft liegt, **Then** wird
   das Feld mit Begründung abgewiesen.
3. **Given** eine Kfz-Position, **When** die Art auf „Allgemein“ geändert wird, **Then** fragt
   VERA nach, dass die Fahrzeugangaben entfernt werden, und entfernt sie erst nach Bestätigung.
4. **Given** die Liste der Positionen, **Then** zeigt eine Kfz-Position Titel, Kennzeichen und
   Hersteller.

---

### User Story 3 - Foto zu einer Position (Priority: P2)

Die Vertrauensperson nimmt mit dem Mobiltelefon ein Foto auf oder wählt eines aus und hängt es an
die Position. VERA zeigt es als Vorschaubild in der Liste und groß beim Öffnen; seit 032 in der
Vorschau von VERA mit Zoom, Drehen, Herunterladen und Drucken statt in einem neuen Tab.

**Why this priority**: Hilft im Schadenfall, ist aber für die Summen nicht nötig.

**Independent Test**: Auf dem Mobiltelefon ein Foto aufnehmen, hochladen, ersetzen, entfernen;
eine Datei, die kein Bild ist, und ein zu großes Bild abweisen lassen; prüfen, dass
Standortdaten nicht gespeichert sind.

**Acceptance Scenarios**:

1. **Given** eine Position, **When** ein JPEG- oder PNG-Foto bis 10 MB gewählt wird, **Then**
   speichert VERA es verkleinert (längste Seite höchstens 2.000 Pixel) als JPEG ohne
   Metadaten (kein Standort, kein Gerät).
2. **Given** eine Datei, die kein JPEG oder PNG ist oder sich nicht als Bild lesen lässt,
   **Then** wird sie abgewiesen und als Sicherheitsereignis protokolliert.
3. **Given** ein Foto, **Then** sieht es nur die zuständige Vertrauensperson; die Adresse des
   Bildes ist ohne Anmeldung und für andere Konten nicht abrufbar.
4. **Given** ein Foto, **When** sein Vorschaubild gewählt wird, **Then** öffnet es sich in der
   Vorschau über der Seite, nicht in einem neuen Tab (032 US4).

---

### Edge Cases

- Betrag 0 € oder Anzahl 0: Betrag 0 zulässig, Anzahl mindestens 1.
- Betrag × Anzahl oder Summe der Positionen über 999.999.999,99 €: abgewiesen wie eine zu große
  Summe (001).
- Mehr als 200 Positionen je Mandat: abgewiesen.
- Gleichzeitige Bearbeitung in zwei Fenstern: das zweite Speichern wird mit „inzwischen
  geändert“ abgewiesen.
- Position mit Foto wird entfernt: Foto wird mit entfernt.
- Mandat wird gelöscht (Fehlanlage, Widerspruch) oder nach Frist bereinigt (004): Positionen und
  Fotos werden mit entfernt; Fotos bleiben nicht als Waisen zurück.
- „Optierend“ wird auf „Ja“ gesetzt (008): die Vorschau rechnet die Beträge der Positionen um,
  nicht nur die Summen; Positionen unter Häuslichem Inventar bleiben unverändert.
- Kennzeichen in Kleinbuchstaben oder mit Leerzeichen: VERA speichert es in Großbuchstaben, mit
  Bindestrich und Leerzeichen wie eingegeben.
- Gleiche Fahrzeug-Identnummer zweimal im selben Mandat: Hinweis, kein Abweisen.

## Requirements *(mandatory)*

### Functional Requirements

#### Position

- **FR-001**: Eine Vertrauensperson MUSS zu jedem eigenen aktiven Mandat Positionen anlegen,
  ändern, umsortieren und entfernen können; dieselben Zugriffsregeln wie für das Mandat gelten
  (001 FR-011 ff.), unabhängig von der Oberfläche geprüft.
- **FR-002**: Eine Position MUSS haben: Art (FR-010), Versicherungssumme, zu der sie gehört
  (FR-004), Titel (1 bis 200 Zeichen), Betrag (0 bis 999.999.999,99 €, höchstens zwei
  Nachkommastellen), Anzahl (ganze Zahl 1 bis 9.999, vorbelegt 1). Optional: Sortierreihenfolge
  (ganze Zahl 0 bis 9.999), Beschreibung (bis 2.000 Zeichen, mit Zeilenumbrüchen), Bemerkung
  intern und Bemerkung extern (je bis 2.000 Zeichen), ein Foto (FR-020). Für Texte gelten die
  Regeln der Mandatsfelder (001 data-model). (Ergänzt durch 037: Eine neue Position kann aus einer
  Vorlage der Auswahlliste stammen und merkt sich diese.)
- **FR-003**: Bemerkung extern ist für den Versicherungsnehmer bestimmt und darf in Ausgaben an
  ihn erscheinen; Bemerkung intern DARF nie in solchen Ausgaben erscheinen.
- **FR-004**: Jede Position MUSS genau einer der neun Versicherungssummen zugeordnet sein.
- **FR-005**: Hat eine Versicherungssumme mindestens eine Position, MUSS der Server sie als
  Summe von Betrag × Anzahl ihrer Positionen berechnen; eine von außen gesendete abweichende
  Summe wird abgewiesen. Ohne Positionen bleibt sie frei erfassbar. Die Gesamtsummen folgen
  001 FR-018/FR-019. *(Geändert durch 017 FR-001: Ohne Positionen ist die Summe 0,00 €; frei
  erfasst werden nur die Einzelwerte 5 bis 7.)*
- **FR-006**: Positionen MÜSSEN angezeigt werden: zuerst mit Sortierreihenfolge aufsteigend,
  dann ohne, jeweils nach Titel; Gleichstand nach Anlagezeitpunkt.
- **FR-007**: Je Mandat höchstens 200 Positionen.
- **FR-008**: Jede Änderung an Positionen MUSS im Änderungsprotokoll mit Position, Feld, altem
  und neuem Wert stehen (verschlüsselt wie die übrigen Werte); Fotos nur als Vorgang.

#### Arten

- **FR-010**: Es MUSS die Arten „Allgemein“ und „Kfz“ geben. Weitere Arten kommen mit einer
  neuen Version von VERA hinzu; das Datenmodell trennt gemeinsame Felder und Felder je Art, so
  dass eine neue Art bestehende Positionen nicht ändert.
- **FR-011**: Eine Kfz-Position MUSS zusätzlich haben können: Kennzeichen (bis 15 Zeichen,
  Buchstaben, Ziffern, Bindestrich, Leerzeichen; gespeichert in Großbuchstaben), Hersteller
  (bis 100), Modell/Typ (bis 100), Fahrzeugart (Pkw, Lkw, Traktor/Zugmaschine, Anhänger,
  selbstfahrende Arbeitsmaschine, Motorrad, Sonstiges), Erstzulassung (Datum, ab 1900-01-01,
  nicht in der Zukunft), Fahrzeug-Identnummer (17 Zeichen ohne I, O, Q; ältere Fahrzeuge bis
  17 Zeichen frei). Mindestens Kennzeichen oder Fahrzeug-Identnummer ist Pflicht.
- **FR-012**: Wechselt die Art, MUSS VERA vor dem Entfernen der artspezifischen Angaben
  nachfragen.

#### Foto

- **FR-020**: Je Position MUSS ein Foto möglich sein: JPEG oder PNG bis 10 MB und höchstens
  40 Megapixel, über die Kamera des Mobiltelefons oder aus Dateien (iPhones liefern beim
  Hochladen im Browser JPEG, research R4). Der Server prüft den Inhalt (nicht nur Endung oder
  Typangabe), verkleinert auf höchstens 2.000 Pixel an der längsten Seite, speichert als JPEG
  ohne Metadaten und erzeugt ein Vorschaubild.
- **FR-021**: Fotos MÜSSEN mit dem Schlüssel des Mandats verschlüsselt gespeichert werden
  (001 R20) und nur für die zuständige Vertrauensperson abrufbar sein; jeder Abruf prüft die
  Berechtigung; Antworten sind nicht zwischenspeicherbar.
- **FR-022**: Der Upload eines Fotos ist eine eigene Anfrage mit eigener Größengrenze (10 MB)
  und eigenem Nutzungslimit; die Grenze von 64 KB für alle übrigen Anfragen bleibt.
- **FR-023**: Abgewiesene Uploads (Format, Größe, Limit) MÜSSEN als Sicherheitsereignis
  protokolliert werden, ohne Bildinhalt.

#### Zusammenspiel mit anderen Features

- **FR-030**: 008: Die Vorschau „auf optierend wechseln“ MUSS die Beträge der Positionen
  mit umrechnen (außer unter Häuslichem Inventar); übernommen werden die umgerechneten
  Positionsbeträge, die Summen ergeben sich nach FR-005.
- **FR-031**: 004: Fristen und Löschung von Positionen und Fotos folgen dem Mandat. Art,
  Zuordnung, Titel, Betrag, Anzahl und Kfz-Angaben belegen die Versicherungssumme und gelten
  als aufbewahrungspflichtig (004 FR-002, bis X+10); Beschreibung, Bemerkungen,
  Sortierreihenfolge und Foto nicht (004 FR-003, Löschung ab X+4). Bei Löschung des Mandats
  (Fehlanlage, Widerspruch, X+11) werden Positionen und Fotos mit entfernt.
- **FR-032**: 005: Der Export enthält die Positionen ohne Fotos und ohne Bemerkung intern.
- **FR-033**: 009: unverändert; der Beitrag folgt der Gesamtsumme.

### Key Entities

- **Position** (neu, im verschlüsselten Inhalt des Mandats): Kennung, Art, Versicherungssumme,
  Titel, Betrag, Anzahl, Sortierreihenfolge, Beschreibung, Bemerkung intern/extern, Angaben je
  Art, Verweis auf Foto, Anlagezeitpunkt.
- **Kfz-Angaben** (Teil der Position bei Art „Kfz“): Kennzeichen, Hersteller, Modell/Typ,
  Fahrzeugart, Erstzulassung, Fahrzeug-Identnummer.
- **Foto** (neu, eigene Sammlung `mandate_photos`): Mandat, Position, Bild und Vorschaubild
  verschlüsselt, Größe, Zeitpunkt. Die Atlas-Rolle `veraApp` braucht Rechte darauf
  (docs/operations/atlas-rolle-veraapp.md).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Vertrauensperson legt eine Kfz-Position mit Foto auf dem Mobiltelefon in
  unter 2 Minuten an.
- **SC-002**: Für alle Testfälle stimmt jede berechnete Summe auf den Cent mit Betrag × Anzahl
  der Positionen.
- **SC-003**: Kein Konto außer der zuständigen Vertrauensperson erhält eine Position oder ein
  Foto (Tests je Rolle über die Schnittstelle).
- **SC-004**: Gespeicherte Fotos enthalten keine EXIF-, XMP- oder GPS-Daten (automatisierte
  Prüfung).

## Assumptions

- Positionen gehören zum Mandat und teilen dessen Version; es gibt keine Positionen ohne Mandat.
- Betrag ist der Wert je Stück; der Positionswert ist Betrag × Anzahl.
- Ein Foto je Position genügt.
- Fotos werden in MongoDB gespeichert (kein externer Speicher); bei 2.000 Pixeln und JPEG
  liegt ein Foto meist unter 1 MB.

## Out of Scope

- Weitere Arten außer „Allgemein“ und „Kfz“ (kommen später je als eigenes Feature).
- Mehrere Fotos oder Dokumente (PDF) je Position.
- Abfrage von Fahrzeugdaten bei externen Diensten (z. B. aus Kennzeichen oder FIN).
- Versicherungsschein und andere Ausgaben an den Versicherungsnehmer.
- Positionen für Konten außer der zuständigen Vertrauensperson.

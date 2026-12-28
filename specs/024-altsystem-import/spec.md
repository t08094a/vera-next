# Feature Specification: Mandate aus dem Altsystem übernehmen

**Feature Branch**: `024-altsystem-import`

**Created**: 2026-12-23

**Status**: Draft

**Issue**: [#76](https://github.com/t08094a/vera-next/issues/76)

**Input**: User description: "Issue #76 „Mandate aus dem Altsystem importieren (*.vera und ZIP)“.
Jede Vertrauensperson übernimmt ihre Mandate aus dem Altsystem VERA (Xojo) selbst: einzelne
*.vera-Dateien oder das ZIP-Paket des Altsystems (eine *.vera je Mandat). Eine *.vera ist eine
mit Xojo verschlüsselte SQLite-Datenbank (Verfahren wie vera-decrypt); der Schlüssel kommt nur in
die Konfiguration des Betriebs. Abbildung der Stammdaten, Positionen und Summen auf VERA next;
letzte Gesamtsumme aus dem letzten Ausdruck als Gesamtsumme alt. Übernommenes Mandat mit offener
Version 1; Notizen in die öffentliche Bemerkung; Import in den Einstellungen ein- und
ausschaltbar. Vorschau je Datei, Fehler je Datei, keine Doppelanlage, nur eigene Mandate,
Änderungsprotokoll, Abgleich der Gesamtsumme, Schutz vor ZIP-Bomben und Pfadangriffen,
entschlüsselte Daten nur im Speicher, Tests nur mit künstlichen Dateien. …"

## Clarifications

### Session 2026-12-23

- Q: Als was entsteht ein übernommenes Mandat? → A (Jochen): Als Mandat mit offener Version 1;
  die Vertrauensperson prüft es und schließt es selbst ab, erst dann entsteht der
  Versicherungsschein (FR-007).
- Q: Wohin kommen die Notizen eines Mandats aus dem Altsystem? → A (Jochen): In die öffentliche
  Bemerkung (FR-006). Fotos gibt es im Altsystem nicht.
- Q: Wie lange ist der Import verfügbar? → A (Jochen): Ein Administrator schaltet ihn in den
  Einstellungen ein und aus, Voreinstellung aus, mit Verlauf; ohne Schlüssel in der Konfiguration
  bleibt er aus (FR-001).
- Q: Was bedeutet „Ersetzen“, wenn das vorhandene Mandat schon abgeschlossene Versionen hat? →
  A (Jochen): Ersetzen nur, solange das vorhandene eigene Mandat noch keine abgeschlossene Version
  hat; sonst nur „Überspringen“ (US3, FR-010).
- Q: Wie wird der Name der Vertrauensperson in der Datei mit der importierenden abgeglichen? →
  A (Jochen): Gar nicht; wer die Datei hat, darf sie übernehmen. Das ersetzt das Kriterium „nur
  Mandate der importierenden Vertrauensperson“ aus #76 (FR-011).
- Q: Was geschieht mit einer Position, deren Artikel-ID sich keiner Summe und Gruppe zuordnen
  lässt? → A (Jochen): Übernahme als allgemeine Position in der Summe, die sich aus dem Anfang der
  Artikel-ID ergibt, mit der Bezeichnung aus dem Altsystem, gekennzeichnet zur Prüfung; lässt sich
  auch die Summe nicht erkennen, wird die Datei abgelehnt (FR-008).

### Session 2026-12-23 (`/speckit-clarify`)

- Q: Woher kommt „gültig ab“? → A (Jochen): Es muss immer ein echtes „gültig ab“ geben; es steht
  je Ausdruck im Altsystem (`print.GueltigAb`). Übernommen wird das des letzten Ausdrucks. Bei einem
  Mandat ohne Ausdruck (1 von 50 in einer Sicherung) gibt die Vertrauensperson das Datum in der
  Vorschau ein; ohne Datum lässt sich die Datei nicht übernehmen (FR-003, FR-007).
- Q: Woher kommen die Beträge der Summen 5 bis 7? → A (Jochen): Aus dem aktuellen Stand des
  Altsystems (`sums`), passend zu den Positionen; der letzte Ausdruck dient nur dem Vergleich und
  liefert Gesamtsumme alt und „gültig ab“ (FR-008, FR-009).
- Beim Planen (Jochen 2026-12-23): Erntewerte werden als berechnete Erntewerte übernommen; das
  Altsystem speichert Fläche, Ertrag und Preis bzw. Menge und Preis (FR-008). Einzelstücke (Summe
  2c) beginnen die Abschreibung am 1.1. des Folgejahres von „gültig ab“ (FR-008). Ohne gültige
  Mandatsnummer (auch „unbekannt“) fragt die Vorschau, ob es inzwischen eine zugewiesene Nummer
  gibt; dann gibt die Vertrauensperson sie ein, sonst vergibt VERA eine neue (FR-003, FR-010).
- Sicherheits- und Datenschutz-Checkliste (checklists/security.md) bewertet; Ergänzungen mit
  Zustimmung von Jochen (2026-12-23): Grenzen mit Zahlen (FR-012), Typ am Inhalt und Schutz vor
  manipulierten Datenbankdateien (FR-004), Schlüssel nur als „vorhanden“ in den Einstellungen
  (FR-001), Dateinamen nicht in Logs (FR-013), Risikoakzeptanz (FR-011), Datenschutz (FR-015),
  Dokumentation (FR-016), Speicherziel (SC-004).

### Session 2026-12-23 (nach der Umsetzung)

- Q: Mandate mit mehr als 200 Positionen (3 von 50 in einer Sicherung)? → A (Jochen): Es müssen
  mehr als 200 Positionen möglich sein; neue Grenze 5000, in den Einstellungen pflegbar (FR-017).
- Q: Eigene Information der Mitglieder über die Übernahme? → A (Jochen): Nein (FR-015).
- Q: Wie vermeiden neue Mandate Nummern noch nicht übernommener Dateien? → A (Jochen): Neue
  Mandatsnummern beginnen ab 30000, in den Einstellungen änderbar (FR-018). Wer trotzdem vor der
  Übernahme Mandate anlegt, kann eine Nummer bekommen, die eine noch nicht übernommene Datei trägt;
  diese Datei fragt dann nach einer anderen Nummer. Die Release-Hinweise empfehlen, vorher keine
  neuen Mandate anzulegen.

## Ausgangslage

- Die Vertrauenspersonen führen ihre Mandate bisher im Altsystem VERA, einer Desktop-Anwendung.
  Es speichert je Mandat eine verschlüsselte Datei (`*.vera`) und exportiert den ganzen Bestand als
  ZIP-Paket. Das Verfahren der Verschlüsselung ist bekannt (Werkzeug `vera-decrypt`); der Schlüssel
  steht fest im Quellcode des Altsystems und ist ein Betriebsgeheimnis.
- Eine Datei enthält die Stammdaten des Mitglieds (Anrede, Firma, Vorname, Nachname, Anschrift in
  einem Feld, Telefon, Mobil, E-Mail, Fax, Bank, IBAN, Mandatsnummer, Name der Vertrauensperson,
  Mitglied seit, Telefon der Vertrauensperson, Notizen, netto), die Positionen mit Artikel-ID und
  Werten, die Summen und die bisherigen Ausdrucke (Art, Datum, gültig ab, Summen, Gesamtsumme).
- Der Artikelkatalog des Altsystems ordnet jeder Artikel-ID eine Summe, Gruppe und Bezeichnung zu;
  Mandate aus noch älteren Fassungen nutzen alte Artikelnummern, für die das Altsystem eine
  Umschlüsselung mitbringt.
- VERA next legt Mandate nur einzeln über das Formular an (001), höchstens 10 je Tag und Person
  (Nutzungsgrenze). Ein Mandat beginnt mit offener Version 1 (020); erst der Abschluss erzeugt den
  Versicherungsschein (021). Mandate anlegen setzt einen vollständigen Briefkopf (021) und Name und
  Telefon der Vertrauensperson (023) voraus.
- Mandatsnummern sind über den ganzen Bestand eindeutig (001).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Mandate aus einem ZIP-Paket übernehmen (Priority: P1)

Eine Vertrauensperson lädt das ZIP-Paket aus ihrem Altsystem hoch. VERA zeigt je Datei eine
Vorschau: Mandatsnummer, Name des Mitglieds, Gesamtsumme, Anzahl der Positionen und, falls
vorhanden, Abweichungen oder Fehler. Sie wählt aus, welche Mandate übernommen werden, und
bestätigt. Danach stehen die Mandate mit offener Version 1 in ihrer Liste.

**Why this priority**: Das ist der Umstieg vom Altsystem. Ohne ihn müsste jede Vertrauensperson
ihren Bestand von Hand neu erfassen.

**Independent Test**: Mit einem künstlichen ZIP-Paket aus drei gültigen Dateien und einer
beschädigten: Die Vorschau zeigt drei übernehmbare Mandate und einen Fehler; nach der Bestätigung
stehen drei Mandate mit offener Version 1 in der Liste, mit Stammdaten, Positionen und
Gesamtsumme wie im letzten Ausdruck.

**Acceptance Scenarios**:

1. **Given** ein eingeschalteter Import und ein ZIP-Paket mit gültigen Dateien, **When** die
   Vertrauensperson es hochlädt, **Then** sieht sie je Datei Mandatsnummer, Name, Gesamtsumme und
   Anzahl der Positionen, und noch ist nichts gespeichert.
2. **Given** die Vorschau, **When** sie die Übernahme bestätigt, **Then** entstehen die gewählten
   Mandate mit offener Version 1, sie ist für sie zuständig, und jede Übernahme steht im
   Änderungsprotokoll.
3. **Given** eine Datei, die sich nicht entschlüsseln oder lesen lässt, **When** das Paket
   hochgeladen wird, **Then** zeigt die Vorschau für diese Datei einen verständlichen Fehler, und
   die übrigen Dateien lassen sich trotzdem übernehmen.
4. **Given** ein übernommenes Mandat, **When** die Vertrauensperson es öffnet, **Then** stimmt
   die Gesamtsumme mit dem letzten Ausdruck im Altsystem überein, oder die Vorschau und das Mandat
   haben die Abweichung mit beiden Beträgen genannt.
5. **Given** ein übernommenes Mandat mit offener Version 1, **When** sie es prüft, korrigiert und
   abschließt, **Then** entsteht der Versicherungsschein wie bei jedem neuen Mandat (020, 021).

---

### User Story 2 - Einzelne Datei übernehmen (Priority: P2)

Eine Vertrauensperson lädt eine einzelne `*.vera`-Datei hoch, etwa für ein Mandat, das im Paket
fehlte. Ablauf wie bei einem Paket mit genau einer Datei.

**Why this priority**: Nachzügler und einzelne Korrekturen ohne erneutes Hochladen des ganzen
Bestands.

**Independent Test**: Eine künstliche `*.vera`-Datei hochladen, Vorschau prüfen, übernehmen.

**Acceptance Scenarios**:

1. **Given** eine gültige `*.vera`-Datei, **When** sie hochgeladen und bestätigt wird, **Then**
   entsteht genau ein Mandat wie in US1.
2. **Given** eine Datei anderer Art (z. B. ein PDF mit Endung `.vera`), **When** sie hochgeladen
   wird, **Then** wird sie mit „keine gültige VERA-Datei“ abgelehnt, ohne Inhalte zu nennen.

---

### User Story 3 - Doppelte Mandatsnummern (Priority: P1)

Ein Mandat mit derselben Mandatsnummer gibt es schon. VERA legt nichts doppelt an; ein eigenes,
noch nie abgeschlossenes Mandat lässt sich ersetzen.

**Why this priority**: Doppelte Mandate würden den Bestand verfälschen, und ein Mandat einer
anderen Vertrauensperson darf nicht berührt werden (001).

**Independent Test**: Ein Paket mit einer schon übernommenen, nie abgeschlossenen Datei, einer
schon übernommenen und abgeschlossenen Datei und einer Datei mit der Mandatsnummer eines Mandats
einer anderen Vertrauensperson hochladen; die Vorschau bietet je Datei nur die zulässigen
Entscheidungen an.

**Acceptance Scenarios**:

1. **Given** ein eigenes Mandat mit derselben Mandatsnummer ohne abgeschlossene Version, **When**
   die Datei in der Vorschau erscheint, **Then** wählt die Vertrauensperson „Überspringen“ oder
   „Ersetzen“; Ersetzen überschreibt Stammdaten und Positionen der offenen Version 1.
2. **Given** ein eigenes Mandat mit derselben Mandatsnummer und mindestens einer abgeschlossenen
   Version, **When** die Datei in der Vorschau erscheint, **Then** ist nur „Überspringen“ möglich,
   mit dem Hinweis, dass das Mandat schon abgeschlossen wurde.
3. **Given** eine Mandatsnummer, die ein Mandat einer anderen Vertrauensperson trägt, **When** die
   Datei in der Vorschau erscheint, **Then** wird sie mit „Mandatsnummer bereits vergeben“
   abgelehnt, ohne etwas über das andere Mandat preiszugeben.

---

### User Story 4 - Import ein- und ausschalten (Priority: P2)

Ein Administrator schaltet den Import für die Umstellung ein und danach wieder aus.

**Why this priority**: Der Import ist ein zusätzlicher Weg für große, verschlüsselte Dateien; er
soll nur während der Umstellung offen sein (Jochen 2026-12-23).

**Independent Test**: Als Administrator den Import einschalten; die Vertrauensperson sieht die
Seite und kann hochladen. Ausschalten; die Seite zeigt „derzeit nicht verfügbar“, und Uploads
werden abgelehnt.

**Acceptance Scenarios**:

1. **Given** der Import ist aus (Voreinstellung), **When** eine Vertrauensperson die Seite des
   Imports öffnet oder eine Datei sendet, **Then** sieht sie „Die Übernahme aus dem Altsystem ist
   derzeit nicht verfügbar“, und der Server nimmt nichts an.
2. **Given** ein Administrator, **When** er den Import einschaltet, **Then** verlangt VERA eine
   erneute Anmeldung, und die Änderung steht mit Zeitpunkt und Administrator im Verlauf und als
   Sicherheitsereignis.
3. **Given** im Betrieb ist kein Schlüssel konfiguriert, **When** der Administrator die
   Einstellung öffnet, **Then** ist der Import aus und lässt sich nicht einschalten, mit einem
   Hinweis an den Betrieb.

---

### Edge Cases

- Die Datei enthält mehrere Mandate oder keines: abgelehnt mit Grund.
- Das ZIP-Paket enthält andere Dateien (z. B. `vera.pref`), Unterordner oder versteckte Dateien:
  nur `*.vera`-Dateien werden betrachtet, der Rest wird übersprungen und in der Vorschau genannt.
- Das ZIP-Paket enthält Pfade wie `../` oder absolute Pfade: Es wird nichts in ein Verzeichnis
  geschrieben; solche Einträge werden abgelehnt.
- Das ZIP-Paket ist größer als erlaubt, enthält zu viele Einträge oder entpackt sich zu einem
  Vielfachen seiner Größe (ZIP-Bombe): Es wird vor dem Entpacken bzw. beim Überschreiten der Grenze
  abgelehnt, ohne den Server zu belasten.
- Eine Datei ist verschlüsselt, aber nach dem Entschlüsseln keine gültige Datenbank (falscher
  Schlüssel, beschädigt): Fehler „Datei kann nicht gelesen werden“.
- Eine Position hat eine Artikel-ID, die VERA next keiner Gruppe zuordnen kann: Sie wird als
  allgemeine Position in der Summe übernommen, die sich aus dem Anfang der Artikel-ID ergibt, und in
  Vorschau und offener Version zur Prüfung gekennzeichnet; lässt sich auch die Summe nicht
  erkennen, wird die Datei abgelehnt (FR-008).
- Der Name der Vertrauensperson in der Datei weicht von der importierenden ab: kein Hindernis
  (FR-011); die Vorschau zeigt ihn nicht.
- Pflichtangaben des Mandats fehlen oder sind ungültig (z. B. PLZ mit vier Ziffern, IBAN mit
  falscher Prüfziffer, Anschrift ohne Hausnummer): Die Datei zeigt in der Vorschau die betroffenen
  Felder und wird nicht übernommen; ungültige freiwillige Angaben (z. B. E-Mail, Telefon) werden
  weggelassen und in der Vorschau genannt.
- Die Datei hat keine gültige Mandatsnummer (leer, „unbekannt“): Die Vorschau fragt nach einer
  inzwischen zugewiesenen Nummer; ohne sie vergibt VERA eine neue (FR-003).
- Notizen länger als die öffentliche Bemerkung (2.000 Zeichen): Die Datei wird mit Hinweis
  abgelehnt; nichts wird gekürzt.
- Das Mandat hat im Altsystem keinen Ausdruck: Gesamtsumme alt ist 0, und die Vertrauensperson
  gibt „gültig ab“ in der Vorschau ein; ohne Datum wird die Datei nicht übernommen (FR-007).
- Ein Ausdruck hat ein „gültig ab“, das sich nicht als Datum lesen lässt: Die Datei wird wie ohne
  Ausdruck behandelt, die Vorschau nennt den Grund.
- Die Summe der Positionen weicht von der letzten Gesamtsumme ab (z. B. weil im Altsystem nach dem
  letzten Ausdruck geändert wurde): Die Vorschau zeigt beide Beträge; übernommen wird trotzdem.
- Die Vertrauensperson hat ihre Angaben (023) nicht gepflegt oder der Briefkopf ist unvollständig
  (021): Der Import ist wie das Anlegen gesperrt, mit demselben Hinweis.
- Während der Vorschau schaltet ein Administrator den Import aus oder eine andere Übernahme legt
  dieselbe Mandatsnummer an: Die Bestätigung prüft erneut und lehnt die betroffenen Dateien ab.
- Ein ZIP-Paket mit über 100 Mandaten: Die Nutzungsgrenze für das Anlegen einzelner Mandate
  (10 je Tag) gilt für den Import nicht; es gilt eine eigene Grenze (FR-012).

## Requirements *(mandatory)*

### Functional Requirements

- <a id="fr-001"></a>**FR-001**: Der Import MUSS nur verfügbar sein, wenn ein Administrator ihn in
  den Einstellungen eingeschaltet hat (Voreinstellung aus) und im Betrieb der Schlüssel des
  Altsystems konfiguriert ist (Jochen 2026-12-23). Ein- und Ausschalten verlangt eine erneute
  Anmeldung, steht mit Zeitpunkt und Administrator im Verlauf und erzeugt ein Sicherheitsereignis.
  Ohne Schlüssel lässt sich der Import nicht einschalten. Die Einstellungen erfahren vom Schlüssel
  nur, ob er vorhanden ist; der Schlüssel selbst verlässt den Import nie.
- <a id="fr-002"></a>**FR-002**: Eine Vertrauensperson MUSS einzelne `*.vera`-Dateien oder ein
  ZIP-Paket mit `*.vera`-Dateien hochladen können. Nur die Rolle Vertrauensperson darf importieren;
  übernommene Mandate gehören immer der importierenden Vertrauensperson.
- <a id="fr-003"></a>**FR-003**: Vor jeder Übernahme MUSS VERA je Datei eine Vorschau zeigen:
  Mandatsnummer, Name des Mitglieds, Gesamtsumme nach Übernahme, Gesamtsumme des letzten Ausdrucks,
  Anzahl der Positionen, „gültig ab“, weggelassene Angaben, Abweichungen und Fehler. Hat die Datei
  keinen Ausdruck, MUSS die Vertrauensperson „gültig ab“ in der Vorschau eingeben, sonst lässt sich
  die Datei nicht übernehmen. Hat die Datei keine gültige Mandatsnummer (leer, nicht numerisch,
  z. B. „unbekannt“, oder außerhalb des Nummernbereichs), MUSS die Vorschau fragen, ob es inzwischen
  eine zugewiesene Nummer gibt: Dann gibt die Vertrauensperson sie ein, sonst wählt sie „neue
  Nummer vergeben“ (Jochen 2026-12-23). Die Vorschau speichert nichts; erst die Bestätigung übernimmt die
  gewählten Dateien.
- <a id="fr-004"></a>**FR-004**: Dateien MÜSSEN mit dem Verfahren des Altsystems entschlüsselt und
  als Datenbank geprüft werden. Entschlüsselte Inhalte DÜRFEN nur im Arbeitsspeicher verarbeitet und
  nie im Klartext abgelegt werden (weder Datei noch Datenbank noch Log, auch nicht als temporäre
  Datei einer Bibliothek). Die Art einer Datei wird am Inhalt erkannt, nie an der Endung: ein Paket
  an der ZIP-Signatur, eine VERA-Datei am Datenbankkopf nach dem Entschlüsseln. Manipulierte
  Datenbankdateien (Zyklen, falsche Längen, zu tiefe Strukturen) werden als „nicht lesbar“
  abgelehnt, ohne Endlosschleife und ohne Speicherüberlauf. Eine Datei, die sich nicht entschlüsseln
  oder lesen lässt, wird mit einem Fehler ohne Inhalte abgelehnt.
- <a id="fr-005"></a>**FR-005**: Fehler einer Datei DÜRFEN die Übernahme der übrigen Dateien nicht
  verhindern. Jede Datei wird für sich übernommen oder nicht; eine teilweise übernommene Datei gibt
  es nicht.
- <a id="fr-006"></a>**FR-006**: Die Stammdaten MÜSSEN auf das Mandat (001) abgebildet werden:
  Name aus Firma oder Vorname und Nachname *(geändert durch
  [028 FR-024](../028-mandatsliste-filtern/spec.md#fr-024): alle drei Felder einzeln; ohne Nachname wird
  der Vorname Nachname, mit Hinweis)*; Anschrift (Straße und Hausnummer getrennt), PLZ, Ort;
  Telefon, Mobil, E-Mail; Bankverbindung mit IBAN (Lastschrift, wenn eine IBAN vorhanden ist);
  Mandatsnummer; Mitglied seit; „netto“ als optierend (008); Notizen als öffentliche Bemerkung
  (Jochen 2026-12-23). Fax und Telefon der Vertrauensperson werden nicht übernommen. Alle Angaben
  durchlaufen die Prüfungen des Mandats (001, 007); ungültige Pflichtangaben verhindern die
  Übernahme der Datei, ungültige freiwillige Angaben werden weggelassen und genannt.
- <a id="fr-007"></a>**FR-007**: Ein übernommenes Mandat MUSS mit offener Version 1 entstehen
  (Jochen 2026-12-23); „gültig ab“ ist das „gültig ab“ des letzten Ausdrucks (nach Druckdatum),
  ohne Ausdruck das in der Vorschau eingegebene Datum (Jochen 2026-12-23); die Gesamtsumme alt ist
  die Gesamtsumme des letzten Ausdrucks (0 ohne Ausdruck). Die Vertrauensperson prüft und schließt Version 1
  selbst ab; erst dann entsteht der Versicherungsschein (020, 021). Die Aushändigung der Unterlagen
  wird dabei nicht abgefragt ([033 FR-013](../033-mandatsanlage-aushaendigung/spec.md); Jochen 2026-12-27).
- <a id="fr-008"></a>**FR-008**: Die Positionen MÜSSEN nach ihrer Artikel-ID auf Summen, Gruppen,
  Räume und Ställe und Positionsarten von VERA next abgebildet werden (010 bis 012, 015, 016),
  Erntewerte mit Fläche, Ertrag und Preis (014). Alte Artikelnummern werden über die Umschlüsselung
  des Altsystems abgebildet. Lässt sich eine Artikel-ID keiner Gruppe zuordnen, wird die Position
  als allgemeine Position der Summe übernommen, die sich aus dem Anfang der Artikel-ID ergibt, mit
  der Bezeichnung aus dem Altsystem, und in Vorschau und offener Version zur Prüfung
  gekennzeichnet; lässt sich auch die Summe nicht erkennen, wird die Datei abgelehnt (Jochen
  2026-12-23). Die Summen 1 bis 4 ergeben sich wie immer aus den Positionen (017); die Summen 5 bis
  7 (Vorsorge, Feuerwehrkosten, Aufräumungs- und Rettungskosten) kommen aus dem aktuellen Stand des
  Altsystems, nicht aus dem letzten Ausdruck (Jochen 2026-12-23). Erntewerte werden als
  berechnete Erntewerte mit Fläche, Ertrag und Preis bzw. Menge und Preis übernommen; Einzelstücke
  (Summe 2c) beginnen die Abschreibung am 1.1. des Folgejahres von „gültig ab“ und werden zur
  Prüfung gekennzeichnet (Jochen 2026-12-23). Gibt es zur Artikel-ID eine Vorlage der Auswahlliste,
  merkt sich die Position diese Vorlage ([037 FR-017](../037-auswahllisten-positionen/spec.md)).
- <a id="fr-009"></a>**FR-009**: VERA MUSS die Gesamtsumme nach Übernahme mit der Gesamtsumme des
  letzten Ausdrucks vergleichen und jede Abweichung in Vorschau und Mandat mit beiden Beträgen
  nennen; übernommen wird trotzdem.
- <a id="fr-010"></a>**FR-010**: Ein Mandat DARF nicht doppelt entstehen. Gibt es ein eigenes
  Mandat mit der Mandatsnummer ohne abgeschlossene Version, entscheidet die Vertrauensperson über
  „Überspringen“ oder „Ersetzen“ (überschreibt Stammdaten und Positionen der offenen Version 1);
  hat es eine abgeschlossene Version, ist nur „Überspringen“ möglich (Jochen 2026-12-23). Eine in
  der Vorschau eingegebene Nummer wird wie eine Nummer aus der Datei behandelt und vor der
  Übernahme in einer aktualisierten Vorschau geprüft. Trägt ein
  Mandat einer anderen Vertrauensperson die Nummer, wird die Datei mit „Mandatsnummer bereits
  vergeben“ abgelehnt, ohne Angaben über das andere Mandat.
- <a id="fr-011"></a>**FR-011**: Der Name der Vertrauensperson in der Datei wird nicht abgeglichen;
  wer die Datei hat, darf sie übernehmen (Jochen 2026-12-23, ersetzt das Kriterium aus #76). Das
  übernommene Mandat gehört immer der importierenden Vertrauensperson (FR-002); der Name aus der
  Datei wird nicht gespeichert. Das Restrisiko (eine Vertrauensperson übernimmt eine Datei aus dem
  Bestand einer anderen) steht mit dieser Entscheidung in `docs/risk-acceptance.md`.
- <a id="fr-012"></a>**FR-012**: Feste technische Schutzgrenzen, nicht von Administratoren
  änderbar: Anfrage höchstens 25 MB, je `*.vera` nach dem Entpacken höchstens 2 MB, höchstens 500
  Einträge je Paket, entpackt insgesamt höchstens 200 MB (gezählt beim Lesen), Verhältnis von
  entpackter zu gepackter Größe je Eintrag höchstens 100, höchstens 30 Importe (Vorschau oder
  Übernahme) je Stunde und Konto. Einträge mit Pfadangaben außerhalb des
  Pakets werden abgelehnt; nichts wird auf die Festplatte entpackt. Die Grenzen gelten nur für den
  Import; alle anderen Anfragen bleiben bei den Grenzen aus 001 FR-044.
- <a id="fr-013"></a>**FR-013**: Jede Übernahme MUSS im Änderungsprotokoll des Mandats als Anlage
  „aus dem Altsystem übernommen“ stehen, mit Benutzer und Zeitpunkt; ein Ersetzen wie eine
  Änderung. Ein Sicherheitsereignis je Import nennt Zahl der Dateien, übernommene, übersprungene
  und abgelehnte, ohne Inhalte. Inhalte und Dateinamen der Dateien DÜRFEN nicht in Logs,
  Fehlermeldungen oder Ereignissen erscheinen; Dateinamen zeigt nur die Vorschau der
  Vertrauensperson.
- <a id="fr-014"></a>**FR-014**: Der Import MUSS wie das Anlegen eines Mandats gesperrt sein,
  solange der Briefkopf (021 FR-021) oder Name und Telefon der Vertrauensperson (023 FR-007) fehlen,
  mit denselben Hinweisen.
- <a id="fr-015"></a>**FR-015**: Rechtsgrundlage der Übernahme ist die Fortführung der bestehenden
  Verträge (Art. 6 Abs. 1 lit. b DSGVO); Verantwortlicher (der Verein) und Zweck bleiben gleich,
  deshalb ist keine eigene Information der Mitglieder vorgesehen (Jochen 2026-12-23,
  bestätigt). Tests verwenden nur künstliche Dateien; echte Sicherungen werden nur lokal und nur
  mit Zahlen ausgewertet, nie ins Repository übernommen.
- <a id="fr-016"></a>**FR-016**: Sicherheitsinventar, Aufbewahrung und Release-Hinweise MÜSSEN die
  Übernahme nennen; die Betriebsdokumentation beschreibt, wie der Schlüssel gesetzt wird, und dass er
  nach der Umstellung wieder entfernt und der Import ausgeschaltet werden soll.
- <a id="fr-017"></a>**FR-017**: Die Höchstzahl der Positionen je Mandat MUSS von Administratoren in
  den Prüfgrenzen gepflegt werden können (100 bis 10.000, Voreinstellung 5.000, mit Verlauf und
  erneuter Anmeldung); sie gilt beim Hinzufügen von Positionen und bei der Übernahme (ersetzt die
  feste Grenze von 200 aus 010 FR-007; Jochen 2026-12-23).
- <a id="fr-018"></a>**FR-018**: Die erste Nummer neuer Mandate MUSS in den Prüfgrenzen änderbar sein
  (10.000 bis 99.999, Voreinstellung 30.000). Übernommene Mandate behalten ihre Nummer; der Zähler
  bleibt über jeder vergebenen oder übernommenen Nummer, keine Nummer wird doppelt vergeben (Jochen
  2026-12-23). Ein Mandat, dessen Inhalt größer als 7 MB würde, wird mit „zu groß zum Speichern“
  abgelehnt statt mit einem technischen Fehler (feste Schutzgrenze, Jochen 2026-12-23).

### Key Entities

- **Importdatei**: eine `*.vera`-Datei, einzeln oder aus einem Paket; nur im Arbeitsspeicher
  entschlüsselt.
- **Vorschau je Datei**: Mandatsnummer, Name, Summen, Zahl der Positionen, Hinweise, Fehler,
  Entscheidung (übernehmen, überspringen, ersetzen); nichts gespeichert.
- **Einstellung „Import aus dem Altsystem“**: an oder aus, mit Verlauf; nur Administratoren.
- **Abbildung der Artikel**: Zuordnung Artikel-ID → Summe, Gruppe, Positionsart, Bezeichnung und
  Detailfelder; aus Katalog und Umschlüsselung des Altsystems.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Eine Vertrauensperson übernimmt ein Paket mit 100 Mandaten in
  höchstens 10 Minuten, einschließlich Vorschau.
- <a id="sc-002"></a>**SC-002**: Bei 100 % der künstlichen Testdateien stimmt die Gesamtsumme
  nach Übernahme mit dem letzten Ausdruck überein, oder die Abweichung ist genannt.
- <a id="sc-003"></a>**SC-003**: 0 entschlüsselte Inhalte in Dateien, Datenbank oder Logs nach
  einem Import (geprüft an Markerwerten).
- <a id="sc-004"></a>**SC-004**: 100 % der Angriffsdateien (ZIP-Bombe, Pfadangriff, falscher Typ,
  zu groß, zu viele Einträge, manipulierte Datenbank) werden abgelehnt; ein Import bis zur
  Höchstgröße belegt höchstens 100 MB zusätzlichen Arbeitsspeicher, weil die Dateien nacheinander
  verarbeitet werden.
- <a id="sc-005"></a>**SC-005**: 0 doppelte Mandatsnummern und 0 veränderte Mandate einer anderen
  Vertrauensperson in den Testfällen.

## Assumptions

- Die Abbildung der Artikel-IDs wird im Plan aus dem Artikelkatalog und der Umschlüsselung des
  Altsystems abgeleitet; Katalog und Umschlüsselung sind keine Mitgliederdaten und dürfen ins
  Repository.
- Das Altsystem speichert Straße und Hausnummer in einem Feld; VERA trennt die Hausnummer am Ende
  ab. Lässt sie sich nicht erkennen, gilt die Anschrift als ungültig (FR-006).
- Übernommene Mandate behalten ihre Mandatsnummer aus dem Altsystem; der Zähler für neue
  Mandatsnummern bleibt davon unberührt, sofern die Nummern nicht kollidieren.
- Die Nutzungsgrenze für das Anlegen einzelner Mandate (10 je Tag) gilt nicht für den Import; er
  hat eigene feste Grenzen (FR-012).
- Fotos gibt es im Altsystem nicht.
- Der Schlüssel des Altsystems ist für alle Dateien derselbe und kommt nur über die Konfiguration
  des Betriebs (Secret), nie ins Repository, in Issues oder Logs.

## Nicht Teil dieses Features

- Übernahme von Mandaten für eine andere Vertrauensperson oder durch Administratoren
- Rückweg (Export in das Altsystem)
- Fotos und Dokumente aus dem Altsystem
- Übernahme der Ausdrucke selbst als Versionen; nur der letzte Ausdruck liefert Gesamtsumme alt und
  „gültig ab“

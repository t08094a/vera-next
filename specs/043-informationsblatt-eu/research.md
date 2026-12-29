# Research: Informationsblatt im EU-Layout

## R1 Vorgaben der VO

Quellen: Wortlaut der Durchführungsverordnung (EU) 2017/1469, englische Fassung
(<https://www.fsma.be/sites/default/files/legacy/content/wg/ver/2017_1469_11082017_en.pdf>), deutsche Vorlage der EIOPA vom Dezember
2017 (<https://register.eiopa.europa.eu/Publications/Technical%20Standards/DE_EIOPA_IPID_template_Dec_2017.pdf>) und § 4 VVG-InfoV
(<https://www.gesetze-im-internet.de/vvg-infov/__4.html>).

| Artikel | Vorgabe | Umsetzung |
|---------|---------|-----------|
| 1 | Titel, darunter Name, Mitgliedstaat, Status, ggf. Zulassungsnummer; Logo rechts vom Titel erlaubt | Felder „Unternehmen“, „Status“ und „Aufsichtsbehörde“ (gehört zum Status), Zulassungsnummer aus der Organisation, vorhandenes Logo des Versicherungsscheins |
| 2 | hervorgehobener Hinweis auf die vollständigen Informationen | Feld „Hinweis“, fett auf hellem Grund |
| 3 | zwei Seiten A4, ausnahmsweise höchstens drei | mehr als drei werden nicht veröffentlicht |
| 4 | Aufbau nach Anhang, x-Höhe mindestens 1,2 mm, Zusatzleistungen ohne Zeichen | R3, R4, Zeilenanfang `+ ` |
| 5 | einfache Sprache | Hinweis auf der Seite, liegt beim Verein |
| 6 | Überschriften und Zeichen vor den Punkten, Zwischenüberschriften erlaubt | feste Überschriften, Zeichen aus dem Abschnitt |
| 7 | acht Bildzeichen mit Farbe; der erste Abschnitt hat keines; Schwarz-Weiß erlaubt | R5 |

Der Anhang (Bild der Vorlage) war aus der Arbeitsumgebung nicht als Bild abrufbar. Zweispaltig sind nach Art. 4 Abs. 4 und der
üblichen Ausführung „Was ist versichert?“ links, „Was ist nicht versichert?“ und „Gibt es Deckungsbeschränkungen?“ rechts. Der Verein
vergleicht das Ergebnis bei der rechtlichen Prüfung mit der Vorlage.

## R2 Eigene Felder statt Auszeichnung im Text

**Entscheidung**: Ein Blatt hat 14 Felder. Eine Fassung in `annex_texts` enthält entweder `text` oder `sheet`.

**Begründung**: Überschriften und Reihenfolge können so nicht falsch sein, und jeder Fehler steht am richtigen Feld. Fassungen,
Nummern, Rechte und Ereignisse aus 041 gelten unverändert, auch die Rechte der Datenbankrolle.

**Verworfen**: ein Text mit den neun Überschriften als Zeilen (leicht zu beschädigen, Fehler nicht zuzuordnen); eigene Sammlung (neue
Rechte in Atlas, doppelte Regeln für Fassungen); Umschalter Text oder Blatt (ohne Bedarf, zwei Wege zum selben Dokument).

## R3 Satz des PDFs

**Entscheidung**: OpenPDF wie bisher, eigene Klasse `SheetDocument` mit `ColumnText`. Die beiden Spalten laufen unabhängig über
Seiten; danach geht es unter der tieferen weiter. Eine Überschrift braucht darunter Platz für zwei Zeilen, sonst beginnt sie auf der
nächsten Seite.

**Verworfen**: Tabelle mit zwei Zellen (bricht lange Zellen an Seitenenden unzuverlässig um); HTML nach PDF (neue Abhängigkeit).

## R4 Schriftgröße

Helvetica hat eine x-Höhe von 0,523 der Schriftgröße. Text 9 pt ergibt 1,66 mm, Fußzeile 8 pt 1,48 mm; Grenze ist 1,2 mm
(6,5 pt). Der Entwurf des Vereins muss damit auf zwei Seiten passen (SC-002); das wird mit einem gleich langen erfundenen Text geprüft.

## R5 Zeichen und Bildzeichen

**Entscheidung**: SVG-Dateien unter `backend/src/main/resources/annex/icons`, mit dem vorhandenen JSVG als Vektoren in das PDF
gezeichnet. Umrisse aus `@mdi/svg` 7.4.47 (Apache-2.0), zusammengesetzt mit dem farbigen Grund; Herkunft und Lizenz stehen in
`annex/icons/README.md`. Das Paket selbst wird keine Abhängigkeit.

**Begründung**: Helvetica kennt weder Häkchen noch Kreuz. Die Formen unterscheiden sich ohne Farbe.

## R6 Logo

**Entscheidung**: Logo des Versicherungsscheins über den vorhandenen Port `OrganisationLogo`, höchstens 30 × 18 mm. Für das Logo
bleibt immer derselbe Platz frei, auch ohne Logo. `SvgForms` in `annex` zeichnet SVG für Logo und Zeichen; die ähnliche Stelle in
`mandate` (`LogoDrawing`) bleibt, weil Module nicht auf interne Klassen zugreifen und es erst die zweite Stelle ist (Prinzip VIII).

## R7 Seitenzahl beim Veröffentlichen

**Entscheidung**: Vor dem Speichern wird das Blatt gesetzt und gezählt, mit der längsten möglichen Zulassungsnummer. Mit R6 kann eine
spätere Änderung an Nummer oder Logo die Seitenzahl nicht über drei heben. Gezählt wird erst nach Rolle und erneuter Anmeldung.

## R8 Zulassungsnummer

**Entscheidung**: Eigenes Dokument `_id: "licence"` in der Sammlung `organisation`, wie die übrigen Einstellungen, eigener Dienst und
Endpunkt, Abschnitt auf der Seite „Organisation“. Veröffentlicht über den Port `InsurerLicence`. Gespeichert wird über
`OrganisationService.replaceSetting` mit Verlauf und Ereignis.

**Verworfen**: Feld im Blatt (Jochen: „was für die Einstellungen“); Feld im öffentlichen Organisationsdokument (ohne Anmeldung
lesbar, dort nicht nötig); Gültigkeitsdatum (die Nummer ist weder Grenzwert noch Satz noch Frist).

## R9 Keine Angaben zum Mitglied

Das Blatt beschreibt das Produkt, nicht den Vertrag; Kopf und Aufbau sind abschließend geregelt. Ohne Namen ist es außerdem für alle
Mitglieder gleich. Den Empfang belegt die Empfangsbestätigung mit der Nummer der Fassung.

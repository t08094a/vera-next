# ADR 0038: Informationsblatt im EU-Layout

**Status**: Vorgeschlagen (Grundlage research R1 bis R9 in `specs/043-informationsblatt-eu`). Ergänzt ADR 0036.

## Kontext

§ 4 VVG-InfoV verlangt für Verbraucher das Informationsblatt zu Versicherungsprodukten im Standardformat der Durchführungsverordnung
(EU) 2017/1469: feste Überschriften in fester Reihenfolge, farbige Bildzeichen und höchstens drei Seiten. Mit dem gegliederten Text
aus ADR 0036 ließ sich das nicht abbilden. Jochen hat am 2026-12-29 entschieden, dass VERA das Blatt selbst druckt.

## Entscheidung

- **13 Felder statt eines Textes**: vier für den Kopf, neun für die Abschnitte. Eine Fassung in `annex_texts` enthält entweder
  `text` oder `sheet`. Neue Fassungen des Produktinformationsblatts entstehen nur aus Feldern; alle übrigen Anlagen bleiben Text.
- **Das Programm setzt, was die Verordnung vorschreibt**: Titel, Überschriften, Reihenfolge, Bildzeichen und die Zeichen vor den
  Punkten. Niemand kann sie in den Einstellungen verändern.
- **OpenPDF mit `ColumnText`** und SVG-Zeichen über JSVG, beide schon vorhanden. Die Umrisse stammen aus `@mdi/svg` (Apache-2.0) und
  liegen als Dateien im Programm.
- **Vor dem Veröffentlichen wird gesetzt und gezählt**: Mehr als drei Seiten weist VERA ab. Platz für Logo und Zulassungsnummer ist
  dabei immer eingerechnet, damit spätere Änderungen daran das Blatt nicht verlängern.
- **Die Zulassungsnummer ist eine Einstellung der Organisation** (Port `InsurerLicence`), freiwillig und ohne Gültigkeitsdatum. Sie
  steht wie das Logo mit dem heutigen Stand auf dem Blatt.
- **Keine Angaben zum Mitglied**: Das Blatt beschreibt das Produkt. Den Empfang belegt die Empfangsbestätigung mit der Fassung.

## Verworfen

- Ein Text mit den neun Überschriften als Zeilen: leicht zu beschädigen, Fehler keinem Abschnitt zuzuordnen.
- Eigene Sammlung für Blätter: neue Rechte in Atlas und doppelte Regeln für Fassungen.
- Wahl zwischen Text und Blatt: zwei Wege zum selben Dokument, einer davon nicht im Format der Verordnung.
- HTML nach PDF: neue Abhängigkeit für ein einziges Dokument.
- Zulassungsnummer im öffentlichen Organisationsdokument: wäre ohne Anmeldung lesbar.

## Folgen

- Vorhandene Textfassungen bleiben gültig und erscheinen zu ihren Versionen weiter als Text. Erst eine neue Fassung bringt das Layout.
- Zu alten Versionen erscheint das Blatt mit heutiger Zulassungsnummer und heutigem Logo; Wortlaut und Nummer der Fassung bleiben.
- Ändert sich die Verordnung, ändert sich der Code (`SheetField`, Zeichen, Satz).
- Den Inhalt verantwortet der Verein. VERA prüft Aufbau und Umfang, nicht die Richtigkeit.
- Keine neuen Rechte der Datenbankrolle.

# UI-Vertrag 019

## Positionsformular

- Toter Inventar (2a, 2b, 2c), Betrag je Stück über der heute gültigen Wertgrenze (aus
  `GET /api/organisation/single-item-rules`): Abschnitt „Einzelstück über [Wertgrenze]“
  (`fieldset` mit `legend`) mit
  - „Mehr als [Anteil] % außerhalb des Versicherungsbetriebs eingesetzt“ (Ja/Nein, Nein
    vorausgewählt),
  - „Gehört zu einer fremdarbeitenden Bruchteilsgemeinschaft“ (Ja/Nein, Nein vorausgewählt),
  - nur in 2c: „Erste Abschreibung zum“ (Datum, vorbelegt 01.01. des Jahres nach „gültig ab“
    des Mandats; Hinweis „nur ein 1. Januar“), Anzahl fest 1,
  - optional „Anschaffungsdatum“, „Preis in Euro“ (mit Hinweis netto/brutto nach 018),
  - nur bei Art „Allgemein“: „Bauart/Typ“, „Baujahr“, „Polizeiliches Kennzeichen“,
    „Maschinen- bzw. Fahrgestellnummer“.
- Fällt der Betrag auf oder unter die Wertgrenze oder wechselt die Summe aus dem Toten Inventar,
  verschwindet der Abschnitt; gesendet wird kein `singleItem`.
- 2a/2b mit einer Bedingung Ja oder „gewerblich“ am Mandat: Hinweis (`notice`) „Dieser
  Gegenstand gehört nach 2c (Totes Inventar Einzelstücke) und wird dort abgeschrieben.“
- Feldfehler der API erscheinen am jeweiligen Feld.

## Mandatsformular

- Gruppe mit „Optierend“: „Versicherungsbetrieb ist gewerblich“ (Ja/Nein, Nein vorausgewählt).

## Mandatsseite

- Summen 2c und 5: zusätzlich „heute: [Betrag]“ (Stil `hint`), wenn `depreciation` vorhanden.
- Abschnitt „Abschreibung der Einzelstücke“ (`section` mit `aria-label`): je Plan Titel der
  Position, „Erste Abschreibung zum“, Regeln (Satz, Untergrenze) und Tabelle mit Spalten „ab“,
  „Abschreibung“, „Versicherungssumme“, „in die Vorsorge (kumuliert)“; gekappte Zeilen mit
  „(gekappt)“; die Zeile, die heute gilt, ist markiert (`aria-current="date"`). Bei
  optierenden Mandaten tragen die Beträge „netto“ (018). Auch im Druck.
- Abschnitt Positionen: Hinweis „gehört nach 2c“ wie im Formular.
- Hinweise und Vorschlag der Vorsorge (013) rechnen nur mit den erfassten Werten.

## Administration „Einzelstücke“

- Neue Seite in der Navigation der Administration, Aufbau wie „Umsatzsteuersätze“: Liste der
  Zeiträume mit Wertgrenze, Anteil, Satz, Untergrenze; Zeitraum hinzufügen, ändern, entfernen;
  Speichern mit erneuter Anmeldung; Feldfehler je Zeile; „inzwischen geändert“ bei
  `STALE_VERSION`.

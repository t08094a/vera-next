# Contract: Oberfläche

## Verwaltung → „Anlagen zum Antrag“, Abschnitt „Produktinformationsblatt“

Stand, „Fassungen“, erneute Anmeldung und Schaltflächen wie 041. Ohne Fassung: „Noch kein Text. Diese Anlage lässt sich nicht
ausgeben.“ Gilt noch eine Textfassung: „Diese Fassung ist ein einfacher Text. Im EU-Layout erscheint das Blatt, sobald Sie es neu
eingeben und veröffentlichen.“

Formular statt des einen Textfeldes:

- Einleitung: „VERA druckt das Blatt im Layout der Verordnung (EU) 2017/1469: Titel, Überschriften und Bildzeichen stehen fest. Zwei
  Seiten sind die Regel, mehr als drei nicht erlaubt. Bitte in einfacher Sprache schreiben.“
- Auszeichnung: „In den neun Abschnitten gilt: Leerzeile: neuer Absatz. „# “ am Zeilenanfang: Zwischenüberschrift. „- “: Punkt mit dem
  Zeichen des Abschnitts. „+ “: wählbare Zusatzleistung, ohne Zeichen.“
- Gruppe „Kopf“: „Unternehmen (Name, Sitz und Mitgliedstaat)“, „Aufsichtsrechtlicher Status“, „Aufsichtsbehörde“, „Produkt“, „Hinweis auf die
  vollständigen Informationen“. Dazu: „Die Zulassungsnummer kommt aus „Verwaltung“ → „Organisation“.“
- Gruppe „Abschnitte“: neun mehrzeilige Felder mit den Überschriften der VO als Beschriftung und je einem Hinweis zum Inhalt
- Fehler stehen am Feld, Fehler zum ganzen Blatt über den Schaltflächen
- „Probedokument ansehen“, „Veröffentlichen“, „Abbrechen“ wie 041

| Code | Text |
|------|------|
| `REQUIRED` | „Bitte einen Text eingeben.“ |
| `TOO_LONG` (Feld) | „Der Text ist zu lang. Die Grenze steht unter dem Feld.“ (auch für die übrigen Anlagen) |
| `TOO_LONG` (Blatt) | „Das Blatt ist zu lang. Zusammen sind 20.000 Zeichen erlaubt.“ |
| `TOO_MANY_LINES` | „Der Text hat zu viele Zeilen.“ (auch für die übrigen Anlagen) |
| `ITEM_REQUIRED` | „Hier braucht es mindestens einen Punkt, also eine Zeile, die mit „- “ beginnt.“ |
| `TOO_MANY_PAGES` | „Das Blatt hat mehr als drei Seiten. Bitte kürzen.“ |

„Ansehen“ bei einer Fassung zeigt alle 14 Angaben mit ihrer Bezeichnung.

## Verwaltung → „Organisation“, Abschnitt „Zulassung als Versicherer“

- Text: „Die Zulassungsnummer steht im Kopf des Informationsblatts zu Versicherungsprodukten. Ohne Nummer entfällt die Zeile.“
- Feld „Zulassungsnummer (freiwillig)“, Schaltfläche „Zulassungsnummer speichern“, gesperrt ohne erneute Anmeldung mit dem Hinweis „Zum
  Ändern bitte zuerst erneut anmelden.“
- „Zuletzt geändert am … von …“

| Fall | Text |
|------|------|
| gespeichert | „Die Zulassungsnummer wurde gespeichert.“ |
| entfernt | „Die Zulassungsnummer wurde entfernt.“ |
| `STALE_VERSION` | „Die Zulassungsnummer wurde inzwischen geändert. Der aktuelle Stand wurde geladen.“ |
| `TOO_LONG` | „Höchstens 60 Zeichen.“ |
| `INVALID_CHARACTERS` | „Erlaubt sind Buchstaben, Ziffern, Leerzeichen und . - / ( ).“ |

Verlauf: „Zulassungsnummer: vorher …, jetzt …“.

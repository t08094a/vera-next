# Data Model: Informationsblatt im EU-Layout

## Sammlung `annex_texts` (041), ergänzt

Eine Fassung hat genau eines der Felder `text` und `sheet`. `PRODUCT_INFORMATION` erhält neue Fassungen nur mit `sheet`; vorhandene mit
`text` bleiben. Rechte der Datenbankrolle unverändert (lesen, einfügen). Weiterhin keine Person.

`sheet` ist ein Unterdokument mit diesen 14 Texten, alle Pflicht:

| Feld | Bezeichnung im Formular | Höchstlänge | Zeilen | Punkt mit `- ` nötig |
|------|-------------------------|-------------|--------|----------------------|
| `company` | Unternehmen (Name, Sitz und Mitgliedstaat) | 200 | 1 | |
| `status` | Aufsichtsrechtlicher Status | 200 | 1 | |
| `authority` | Aufsichtsbehörde | 200 | 1 | |
| `product` | Produkt | 150 | 1 | |
| `notice` | Hinweis auf die vollständigen Informationen | 500 | 10 | |
| `type` | Um welche Art von Versicherung handelt es sich? | 5.000 | 200 | |
| `insured` | Was ist versichert? | 5.000 | 200 | ja |
| `notInsured` | Was ist nicht versichert? | 5.000 | 200 | ja |
| `restrictions` | Gibt es Deckungsbeschränkungen? | 5.000 | 200 | ja |
| `area` | Wo bin ich versichert? | 5.000 | 200 | ja |
| `obligations` | Welche Verpflichtungen habe ich? | 5.000 | 200 | |
| `payment` | Wann und wie zahle ich? | 5.000 | 200 | |
| `term` | Wann beginnt und endet die Deckung? | 5.000 | 200 | |
| `cancellation` | Wie kann ich den Vertrag kündigen? | 5.000 | 200 | |

## Prüfregeln (422 mit Feldfehlern)

| Feld | Regel | Code |
|------|-------|------|
| `sheet` | bei `PRODUCT_INFORMATION` vorhanden, sonst nicht erlaubt | `REQUIRED`, `NOT_ALLOWED` |
| `text` | bei `PRODUCT_INFORMATION` nicht erlaubt, sonst 041 | `NOT_ALLOWED` |
| `sheet.<Feld>` | vorhanden, nicht nur Leerraum | `REQUIRED` |
| `sheet.<Feld>` | Höchstlänge | `TOO_LONG` |
| `sheet.<Feld>` | Höchstzahl der Zeilen; einzeilige Felder ohne Umbruch | `TOO_MANY_LINES` |
| `sheet.<Feld>` | Zeichenvorrat wie 041 | `INVALID_CHARACTERS` |
| `sheet.<Feld>` | mindestens eine Zeile mit `- `, wo verlangt | `ITEM_REQUIRED` |
| `sheet` | zusammen höchstens 20.000 Zeichen | `TOO_LONG` |
| `sheet` | höchstens 3 Seiten, nur beim Veröffentlichen | `TOO_MANY_PAGES` |

Leerraum an beiden Enden entfällt wie in 041. Unbekannte Felder: 400.

## Auszeichnung in den neun Abschnitten

| Zeile | Wirkung |
|-------|---------|
| leer | beendet den Absatz |
| `# Text` | Zwischenüberschrift |
| `- Text` | Punkt mit dem Zeichen des Abschnitts |
| `+ Text` | wählbare Zusatzleistung, neutraler Punkt |
| sonst | Teil des Absatzes |

In den fünf Feldern des Kopfes wirkt nichts davon.

## Zeichen

| Abschnitt | Bildzeichen | Grund | Punkt mit `- ` |
|-----------|-------------|-------|----------------|
| `type` | keines | | neutral |
| `insured` | Schirm | grün | grünes Häkchen |
| `notInsured` | X im Dreieck | rot | rotes X |
| `restrictions` | Ausrufezeichen im Dreieck | orange | oranges Ausrufezeichen |
| `area` | Globus | blau | blaues Häkchen |
| `obligations` | Händedruck | grün | neutral |
| `payment` | Münzen | gelb | neutral |
| `term` | Sanduhr | blau | neutral |
| `cancellation` | Hand auf Schild | schwarz | neutral |

## Sammlung `organisation`, Dokument `_id: "licence"`

| Feld | Bedeutung |
|------|-----------|
| `entries` | leer oder ein Unterdokument `{number}` (Form der übrigen Einstellungen) |
| `version` | ab 1; ohne Dokument gilt Version 0 ohne Nummer |
| `lastChangedAt`, `lastChangedBy`, `lastChangedByName` | letzte Änderung |

Prüfung von `number`: leer oder 1 bis 60 Zeichen aus Buchstaben (A bis Z, Umlaute, ß), Ziffern, Leerzeichen, `. - / ( )`, beginnend
mit Buchstabe oder Ziffer (`TOO_LONG`, `INVALID_CHARACTERS`). Leerzeichen an beiden Enden entfallen. `version`: `REQUIRED`, `OUT_OF_RANGE`.

Verlauf: Feld `LICENCE_NUMBER` mit altem und neuem Wert. Ereignis `ORGANISATION_CHANGED` mit der Art `LICENCE_NUMBER`, ohne Wert.

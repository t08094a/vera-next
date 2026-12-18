# UI-Vertrag: Standardgruppen, Räume und Gebäude im Häuslichen Inventar

Ändert den UI-Vertrag von 015 nur für „4. Häusliches Inventar“; andere Summen bleiben wie 015.

## Positionsliste (Detailseite, Abschnitt „Versicherungspositionen“)

- „4. Häusliches Inventar“ erscheint immer, auch ohne Positionen, weil die Standardgruppen
  bestehen.
- **Ein Gebäude**: keine Gebäudeebene. Zuerst die Räume in ihrer Reihenfolge (FR-006b), dann „Sonstiges
  häusliches Inventar“, dann „Nicht Hauseigent. o. häusliches Inventar“, je mit
  „Zwischensumme: … €“. „ohne Raum“ gibt es unter 4 nicht mehr.
- **Mehrere Gebäude**: je Gebäude ein Abschnitt (`section`, zugänglicher Name = Bezeichnung) mit
  Überschrift „Altenteilerhaus: Zwischensumme 12.345,00 €“, darin seine Räume und seine zwei
  Standardgruppen wie oben.
- Leere Räume und Standardgruppen zeigen am Bildschirm „Keine Positionen zugeordnet.“
- Standardgruppen haben keine Schaltflächen „Bearbeiten“ und „Löschen“.

## Schaltflächen

- Neben „Position hinzufügen“ und „Raum oder Gruppe hinzufügen“ (015) neu „Gebäude
  hinzufügen“.
- Bei mehreren Gebäuden je Gebäude „Bearbeiten“ und „Löschen“ (zugänglicher Name z. B.
  „Gebäude „Altenteilerhaus“ löschen“). Bei nur einem Gebäude gibt es keine Gebäudeschaltflächen.

## Reihenfolge von Gebäuden und Räumen (research R13)

- Jeder Raum unter 4 hat ein Zieh-Symbol „⠿“ (Tooltip „Zum Verschieben ziehen“, für
  Screenreader ausgeblendet), bei mehreren Gebäuden auch jeder Gebäudeabschnitt. Nur das Symbol ist
  ziehbar, nicht der ganze Abschnitt, damit sich der Text der Positionen weiter markieren lässt.
  Ziehen mit Maus oder Stift, auf dem Mobiltelefon nach langem Drücken mit dem Finger, zeigt die
  Einfügestelle als Linie; Loslassen speichert die neue Reihenfolge (Pragmatic Drag and Drop,
  research R13).
- Räume lassen sich innerhalb ihres Gebäudes und in ein anderes Gebäude ziehen, dort nur
  zwischen die Räume, nie hinter die Standardgruppen. Ein Raum in einem anderen Gebäude wechselt
  mit seinen Positionen dorthin.
- Daneben an jedem Gebäude und jedem Raum „Nach oben“ und „Nach unten“ (am ersten bzw. letzten
  Platz deaktiviert) als Alternative ohne Ziehen, auch per Tastatur; ein Raum wechselt das
  Gebäude ohne Ziehen über die Auswahl „Gebäude“ im Raumdialog.
- Während des Speicherns sind Griffe und Schaltflächen gesperrt; ein Fehler erscheint als
  Meldung, bei veralteter Version wie bei Positionen „Das Mandat wurde inzwischen geändert. Bitte
  die Seite neu laden.“
- Ein neues Gebäude erscheint am Ende, ein neuer Raum als letzter Raum seines Gebäudes. Die
  Standardgruppen haben keinen Ziehgriff und stehen immer nach den Räumen.

## Dialog Gebäude

- Titel „Gebäude hinzufügen“ bzw. „Gebäude bearbeiten“; Feld Bezeichnung (Pflicht).
- Legt die Vertrauensperson das zweite Gebäude an, steht im Dialog: „Das bisherige Gebäude
  heißt „Wohnhaus“. Sie können es danach umbenennen.“
- Fehlertexte: `DUPLICATE` „Diese Bezeichnung gibt es schon.“, `TOO_MANY` „Ein Mandat kann
  höchstens 20 Gebäude haben.“

## Löschen eines Gebäudes

- Ohne Positionen: Bestätigung „Das Gebäude „Altenteilerhaus“ wird gelöscht.“
- Mit Positionen: „Das Gebäude „Altenteilerhaus“, seine 3 Räume und alle 12 Positionen werden
  gelöscht, auch die Fotos.“ und „Die Versicherungssumme wird neu berechnet.“
- Danach bei nur noch einem Gebäude: Liste ohne Gebäudeebene.

## Dialog Raum (015, geändert unter 4)

- Bei mehreren Gebäuden Auswahl „Gebäude“ (Pflicht; beim Anlegen vorbelegt mit dem ersten
  Gebäude, beim Ändern mit dem Gebäude des Raums). Bei einem Gebäude ausgeblendet. Es bleibt bei
  der einen Schaltfläche „Raum oder Gruppe hinzufügen“; eine eigene Schaltfläche je Gebäude gibt
  es nicht, weil der Raum danach per Drag & Drop an seinen Platz kommt.
- Ändern des Gebäudes verschiebt den Raum mit seinen Positionen; er steht dann als letzter Raum
  im neuen Gebäude.
- Unter 4 kein Feld „Sortierreihenfolge“ mehr (Reihenfolge per Drag & Drop).
- Die Arten „Sonstiges häusliches Inventar“ und „Nicht Hauseigent. o. häusliches Inventar“
  werden nicht angeboten.
- `DUPLICATE` unter 4 (nur Bezeichnung einer Standardgruppe): „Diese Bezeichnung gibt es in
  diesem Gebäude schon.“
- Namenskonflikt (FR-007a): Ist die eingegebene Bezeichnung im gewählten Gebäude schon an einem
  anderen Raum vergeben, steht unter dem Feld der Hinweis „Diesen Namen hat schon ein anderer Raum
  in diesem Gebäude. Bitte einen eindeutigen Namen wählen, zum Beispiel „Küche 2“.“ Speichern
  bleibt möglich.

## Namenskonflikt in der Positionsliste (FR-007a)

- Jeder Raum, dessen Bezeichnung im selben Gebäude ein weiterer Raum hat (ohne
  Groß-/Kleinschreibung), zeigt unter der Überschrift den Hinweis „Namenskonflikt: In diesem
  Gebäude gibt es mehrere Räume „Küche“. Bitte den Raum umbenennen.“ (`role="status"`).
- Der Hinweis verschwindet, sobald die Bezeichnungen verschieden sind; im Druck erscheint er
  nicht.

## Positionsformular (unter 4)

- Auswahl „Raum“ ohne Eintrag „ohne Raum“. Einträge: Räume, dann die beiden Standardgruppen;
  bei mehreren Gebäuden gegliedert nach Gebäude (`optgroup` mit der Gebäudebezeichnung).
- Vorbelegt: bei neuen Positionen „Sonstiges häusliches Inventar“ des ersten Gebäudes; beim
  Wechsel der Summe nach 4 ebenso.

## Druck (Browser-Druck der Detailseite)

- Unter 4 werden Räume, Standardgruppen und Gebäude ohne Positionen nicht gedruckt.
- Hat Summe 4 keine Positionen, druckt VERA unter „4. Häusliches Inventar“ lediglich
  „0,00 €“ (die Überschrift „4. Häusliches Inventar: 0,00 €“, keine Unterabschnitte).
- Bei einem Gebäude keine Gebäudebezeichnung im Druck.
- Andere Summen drucken wie 015.

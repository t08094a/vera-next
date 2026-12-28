# UI-Vertrag: Summen nur aus Positionen

## Mandatsformular (Anlegen und Bearbeiten, `MandateForm.tsx`)

Abschnitt „Versicherungssummen in Euro“, Reihenfolge wie bisher:

| Zeile | Darstellung |
|-------|-------------|
| 1. Erntewerte | Anzeige ohne Eingabefeld: Beschriftung, Betrag (z. B. „12.500,00 €“), Hinweis „aus Positionen berechnet“ |
| Zwischensumme 2a bis 2c | wie bisher |
| 2a, 2b, 2c, 3, 4 | wie 1 |
| 5. Vorsorgeversicherung | Eingabefeld wie bisher, Hinweis „nur ein Betrag, keine Positionen“, Vorschlag nach 013 |
| 6. Feuerwehrkosten | Eingabefeld wie bisher |
| 7. Aufräumungs- und Rettungskosten | Eingabefeld wie bisher, Höchstbetrag und Kürzung nach 013 |

- Beim Anlegen zeigen 1 bis 4 „0,00 €“ (US2 Szenario 1). *(Geändert durch 033: Beim Anlegen fehlt der ganze
  Abschnitt; der Hinweis „nur ein Betrag, keine Positionen“ entfällt auch beim Bearbeiten.)*
- Beim Bearbeiten zeigen 1 bis 4 die Werte des Mandats aus den Positionen (US2 Szenario 2).
- Hinweis über den Summen, immer sichtbar: „Die Summen 1 bis 4 ergeben sich aus Betrag × Anzahl
  ihrer Positionen und werden auf der Mandatsseite über die Positionen geändert.“ Beim
  Bearbeiten eines Mandats, das optierend wird, folgt der vorhandene Satz zur Umrechnung der
  Positionen.
- Optierend-Hinweis: „Optierend: Die Einzelwerte 5 bis 7 ohne Umsatzsteuer (netto) eintragen.“
- Barrierefreiheit: Die Anzeige ist ein `output` mit zugeordnetem `<label for>`. Sie ist kein
  fokussierbares Feld und wird vom Bildschirmleser mit Beschriftung und Betrag vorgelesen.
- Fehler `COMPUTED_FROM_POSITIONS` (nur bei veraltetem Formular möglich): „Diese Summe ergibt
  sich aus den Positionen. Bitte die Seite neu laden.“ Er steht an der Anzeige der betroffenen
  Summe und im Sammelhinweis.

## Mandatsseite (`MandateDetailPage.tsx`)

- 1 bis 4 immer mit dem Zusatz „(aus Positionen)“, auch bei 0,00 €.
- Nach dem Löschen der letzten Position (einzeln, Raum, Gruppe, Gebäude) zeigt die Summe ohne
  Neuladen 0,00 €, die Gesamtsumme passt sich an (US1 Szenarien 1 bis 3).

## Umrechnung auf optierend (`VatConversionPreview.tsx`, `vatConversion.ts`)

- Die Vorschau zeigt 1 bis 4 aus den umgerechneten Positionen. Summen ohne Positionen bleiben
  0,00 €. Mit dem gewählten Satz umgerechnet werden nur noch die Einzelwerte 5 bis 7, wie in 008.

## Druck

Unverändert (016). Summen ohne Positionen erscheinen mit 0,00 €.

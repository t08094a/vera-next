# Data Model: Summen nur aus Positionen

Keine neue Sammlung, kein neues Feld und keine Migration. Der verschlüsselte `MandateContent`
(001, 010, 015, 016) behält sein Format. Es ändert sich nur die Regel, nach der die Summen 1
bis 4 entstehen.

## Versicherungssumme 1 bis 4 (`InsuredSums`, Positionssummen)

| Feld (`insuredSums.*`) | Summe | Regel |
|------------------------|-------|-------|
| `harvestValue` | 1 Erntewerte | Σ Betrag × Anzahl der Positionen dieser Summe; ohne Positionen `0.00` |
| `deadStock` | 2a Totes Inventar | wie oben |
| `deadStockCommercial` | 2b Totes Inventar gewerblich | wie oben |
| `deadStockSingleItems` | 2c Einzelstücke | wie oben |
| `livestock` | 3 Lebendes Inventar | wie oben |
| `householdContents` | 4 Häusliches Inventar | wie oben; alle Gebäude, Räume und Standardgruppen (015, 016) |

- Neue Konstante `InsuredSums.POSITION_SUMS` mit diesen sechs Feldnamen, disjunkt zu
  `InsuredSums.SINGLE_VALUES`. Zusammen ergeben sie `InsuredSums.FIELDS`.
- Gespeichert wird immer der berechnete Wert, zwei Nachkommastellen, höchstens
  `PositionSums.MAX_SUM` (999 999 999,99). Wer den Höchstwert überschreitet, scheitert schon an
  der Positionsänderung (`SUM_TOO_LARGE`, 010).
- **Berechnet** in `PositionSums.apply`, aufgerufen von `MandateContent.withPositions` und
  `withBuildings`, also bei jeder Änderung an Positionen, Gruppen, Räumen und Gebäuden (FR-003)
  und beim Lesen gespeicherter Inhalte: `ContentProtection.decrypt` gibt
  `StoredContent.withSumsFromPositions()` zurück (Inhalt über `withPositions`, Gesamtsummen über
  `afterChange`; FR-006, research R2).
- **Eingabe** (`MandateInput.insuredSums`, Anlegen und Bearbeiten): Pflichtfeld wie bisher. Der
  Wert muss gleich dem berechneten Wert sein, beim Anlegen also `0.00`. Sonst Feldfehler
  `COMPUTED_FROM_POSITIONS`, nie still korrigiert (FR-002, Prinzip II).

## Einzelwert 5 bis 7 (`InsuredSums.SINGLE_VALUES`)

`precautionaryCover`, `fireBrigadeCosts`, `clearanceAndSalvageCosts`: unverändert von Hand
erfasst, ohne Positionen (012 FR-005). Prüfung, Hinweise, Vorschlag und Höchstbetrag nach 013,
mit den berechneten Summen 1 bis 4 als Grundlage (FR-004, FR-007).

## Gesamtsummen neu und alt (`TotalSums`, 001)

Unverändert aus allen neun Beträgen (001 FR-018, FR-019). Beim Lesen eines gespeicherten
Inhalts, dessen berechnete Summen von den gespeicherten abweichen, gilt `afterChange`: Die
berechnete Gesamtsumme wird „neu“, die gespeicherte „alt“. Gespeichert wird das mit der
nächsten Änderung (research R2).

## Zustände

Keine neuen. Archivierte und reduzierte Mandate (004) zeigen ihre Summen ebenfalls aus den
Positionen. Betrag und Anzahl der Positionen sind aufbewahrungspflichtig und bleiben bei der
Reduzierung erhalten (`RetentionFields`), die Summen ändern sich dadurch also nicht.

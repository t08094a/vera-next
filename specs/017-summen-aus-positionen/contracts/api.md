# API-Delta (openapi.yaml 1.19.0 → 1.20.0)

Keine neuen Operationen und keine Änderung an Schemas. Es ändern sich nur Beschreibungen und
Fehlerfälle in `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

## Geänderte Beschreibungen

- `MandateInput.insuredSums`: „`harvestValue`, `deadStock`, `deadStockCommercial`,
  `deadStockSingleItems`, `livestock` und `householdContents` ergeben sich immer aus Betrag ×
  Anzahl der Positionen ihrer Summe, ohne Positionen `0.00` (017 FR-001). In der Eingabe sind
  sie Pflicht und müssen genau diesen Wert haben, beim Anlegen also `0.00` (017 FR-002). Von
  Hand erfasst werden nur `precautionaryCover`, `fireBrigadeCosts` und
  `clearanceAndSalvageCosts`.“
- `Mandate.positions`: Der Satz „Eine Versicherungssumme mit Positionen ist die Summe von Betrag ×
  Anzahl (FR-005)“ wird zu „Die Versicherungssummen 1 bis 4 sind die Summe von Betrag × Anzahl
  ihrer Positionen, ohne Positionen 0,00 (017 FR-001)“.
- `Mandate.content`: Werte gespeicherter Mandate werden beim Lesen aus den Positionen berechnet;
  `totalSumNew`/`totalSumPrevious` folgen nach 001 FR-019 (017 FR-006).

## Fehler (422, Problem Details mit Feldcodes)

| Operation | Feld | Code | Wann |
|-----------|------|------|------|
| `POST /api/mandates` (neu) | `insuredSums.<Positionssumme>` | `COMPUTED_FROM_POSITIONS` | Wert ≠ `0.00` |
| `PUT /api/mandates/{mandateId}` (erweitert) | `insuredSums.<Positionssumme>` | `COMPUTED_FROM_POSITIONS` | Wert ≠ Summe der Positionen, auch wenn die Summe keine Positionen hat (dann ≠ `0.00`) |

Ein Feldfehler je abweichender Summe. Geprüft wird nach dem Schema und vor dem Höchstbetrag der
Aufräumungskosten (`ABOVE_LIMIT`, 013). Der Code ist in der 422-Beschreibung beider Operationen
zu ergänzen.

## Unverändert

- Positionen, Gruppen, Gebäude, Reihenfolge (010, 015, 016): gleiche Endpunkte. Jede Antwort
  enthält die neu berechneten Summen und Gesamtsummen.
- Export (005, `export-format.md`): gleiche Felder, die Summen haben ihren berechneten Wert.
- Beitrag (009): gleiche Schnittstelle `ContributionMandates`, Gesamtsumme nach research R6.

# Data Model: Netto oder brutto bei optierenden Mandaten

Keine neuen Felder, keine Änderung an Schnittstellen oder Export (FR-007). Geändert ist nur die
Aufbewahrungsklasse von `MandateContent.vatDeductible`: pflichtig wie die Summen, Löschung erst ab
X+11 (FR-008, research R9).

## Wertansatz (abgeleitet, nie gespeichert)

| Eingabe | Wert |
|---------|------|
| `MandateContent.vatDeductible` ≠ `true` (Nein oder keine Angabe) | kein Wertansatz angezeigt (alles brutto wie bisher) |
| `vatDeductible` = `true`, Summe `householdContents` (4) | `brutto` |
| `vatDeductible` = `true`, jede andere Summe (1, 2a–2c, 3, 5–7) | `netto` |

- Eine Position hat den Wertansatz ihrer Summe (`Position.insuredSum`).
- Quelle von `vatDeductible`: im Positionsformular und auf der Mandatsseite der gespeicherte Wert,
  im Mandatsformular der aktuelle Formularwert (research R2).

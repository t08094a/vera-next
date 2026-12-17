# Data Model: Prüfgrenzen der Einzelwerte

## Höchstanteil der Aufräumungskosten (neu)

Dokument in der bestehenden Sammlung `organisation`:

| Feld | Typ | Regel |
|---|---|---|
| `_id` | String | fest `"sum_limits"` |
| `clearanceMaxPercent` | String | `^[0-9]{1,2}(\.[0-9])?$`, 1–50, normalisiert (`"15"`, `"12.5"`) |
| `version` | Long | ab 1, +1 je Änderung |
| `lastChangedAt` | Date | Zeitpunkt der letzten Änderung |
| `lastChangedBy` | String | Konto-ID des Administrators |
| `lastChangedByName` | String | Anzeigename des Administrators |

Fehlt das Dokument, gilt `clearanceMaxPercent = "15"` mit `version = 0` (research R3). Die
erste Änderung legt es an (`insert`), jede weitere ändert es nur bei passender Version.

**Verlauf**: Eintrag in `organisation_history` wie bei den Umsatzsteuersätzen, Änderung
`{ field: "CLEARANCE_LIMIT", before: "15", after: "12" }`; Ereignis `ORGANISATION_CHANGED` mit
Feldgruppe `CLEARANCE_LIMIT`.

## Mandat (unverändert)

Keine neuen Felder. Neue Regel beim Anlegen und Ändern (FR-012):

```
übrige     = Summe aller neun Summen − clearanceAndSalvageCosts
höchstbetrag = floor(übrige × p10 ÷ (1000 − p10))   # Cent, p10 = Anteil in Zehntelprozent
clearanceAndSalvageCosts > höchstbetrag  →  422 insuredSums.clearanceAndSalvageCosts ABOVE_LIMIT
```

## Feste Grenzen (Konstanten, Frontend)

| Regel | Grenze | Vergleich |
|---|---|---|
| Vorsorge | 20 % der Grundlage | streng größer |
| Feuerwehrkosten | 5.000,00 € | streng kleiner (auch 0) |
| Aufräumung (unten) | 7,5 % der Grundlage | streng kleiner |
| Aufräumung (oben) | Höchstanteil p | Deckel, streng größer |
| Vorsorge-Vorschlag | 15 %, Gesamtsumme auf volle 1.000 € aufgerundet | – |

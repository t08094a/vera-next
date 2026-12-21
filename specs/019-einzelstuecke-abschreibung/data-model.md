# Data Model: Einzelstücke über 50.000 € mit jährlicher Abschreibung

Grundlage: [research.md](research.md) R1–R5, R8. Pflichtig bis X+10 (004 FR-002) sind alle neuen
Felder des Mandats.

## MandateContent (bestehend, verschlüsselt)

| Feld | Typ | Regel |
|------|-----|-------|
| `commercialOperation` | Boolean, nullable | „Versicherungsbetrieb ist gewerblich“; `null` oder `false` = Nein (FR-003, R2) |

## Position (bestehend)

| Feld | Typ | Regel |
|------|-----|-------|
| `singleItem` | `SingleItemDetails`, nullable | nur bei `insuredSum` ∈ {`deadStock`, `deadStockCommercial`, `deadStockSingleItems`}; Pflicht, wenn `amount` > `SingleItemRulesPeriod.valueLimit` der heute gültigen Fassung; darunter erlaubt, damit Angaben bei Regeländerung oder Umrechnung erhalten bleiben (FR-001, FR-002, R7; Code-Review) |
| `quantity` | int | in 2c mit `singleItem` genau 1 (FR-005) |

## SingleItemDetails (neu)

| Feld | Typ | Regel |
|------|-----|-------|
| `mostlyUsedOutside` | boolean | „mehr als [Anteil] außerhalb des Versicherungsbetriebs eingesetzt“ (FR-002) |
| `contractingCommunity` | boolean | „gehört zu einer fremdarbeitenden Bruchteilsgemeinschaft“ (FR-002) |
| `firstDepreciationOn` | LocalDate, nullable | „Erste Abschreibung zum“; in 2c Pflicht, ein 1. Januar, Jahr 1900 bis laufendes Jahr + 1; in 2a/2b nicht erlaubt (FR-007) |
| `acquiredOn` | LocalDate, nullable | Anschaffungsdatum, nicht in der Zukunft |
| `price` | BigDecimal, nullable | Preis, > 0, höchstens 999.999.999,99, zwei Nachkommastellen; Wertansatz nach 018 |
| `model` | String, nullable | Bauart/Typ, bis 100 Zeichen; nur bei Art `GENERAL` |
| `yearOfManufacture` | Integer, nullable | 1900 bis laufendes Jahr; nur bei Art `GENERAL` |
| `registrationPlate` | String, nullable | Format wie 010 FR-011; nur bei Art `GENERAL` |
| `serialNumber` | String, nullable | Format wie 011 FR-002 (Großbuchstaben); nur bei Art `GENERAL` |

Bei Art `VEHICLE` und `MACHINE` gelten deren Felder (`vehicle.*`, `machine.*`) für Typ, Baujahr,
Kennzeichen und Nummer (FR-004).

## SingleItemRulesPeriod (neu, Modul `organisation`)

| Feld | Typ | Regel |
|------|-----|-------|
| `validFrom` | LocalDate | Beginn |
| `validUntil` | LocalDate, nullable | Ende einschließlich; nur der letzte Zeitraum offen |
| `valueLimit` | BigDecimal | Wertgrenze, 1 bis 999.999.999 €, ganze Cent; Voreinstellung 50.000 |
| `outsideSharePercent` | BigDecimal | Anteil außerhalb, 1 bis 99, eine Nachkommastelle; Voreinstellung 50 |
| `depreciationPercent` | BigDecimal | Satz je Kalenderjahr, 0,1 bis 100, eine Nachkommastelle; Voreinstellung 10 |
| `floor` | BigDecimal | Untergrenze, 1 bis `valueLimit`; Voreinstellung 50.000 |

Dokument `organisation/_id: "single_item_rules"`: `periods` (lückenlos, ohne Überschneidung,
aufsteigend), `version`, `lastChangedAt`, `lastChangedBy`. Ohne Dokument: Voreinstellung ab
01.01.1900 offen, Version 0; der erste Zeitraum beginnt immer am 01.01.1900, damit jedes
zulässige Datum der ersten Abschreibung eine Fassung hat. Verlauf in `organisation_history`, Feld `SINGLE_ITEM_RULES`.

## Abschreibungsplan (berechnet, nie gespeichert)

Entsteht für eine Position, wenn `insuredSum` = `deadStockSingleItems`, `singleItem` vorhanden,
`amount` > `valueLimit` der Fassung an `firstDepreciationOn` und mindestens eines von
`mostlyUsedOutside`, `contractingCommunity`, `MandateContent.commercialOperation` wahr ist
(FR-006). Regeln = Fassung an `firstDepreciationOn` (FR-011).

| Feld einer Zeile | Bedeutung |
|------------------|-----------|
| `from` | `firstDepreciationOn` + n Jahre (n ≥ 0) |
| `amount` | min(`amount` × `depreciationPercent` / 100 HALF_UP auf Cent, Summe davor − `floor`) |
| `capped` | `amount` kleiner als die volle Abschreibung |
| `insuredSum` | Summe des Gegenstands ab `from` |
| `precautionaryTotal` | kumulierte Abschreibung bis `from` |

Der Plan endet mit der Zeile, deren `insuredSum` = `floor` ist; ist `amount` ≤ `floor`, gibt es
keine Zeilen.

**Werte zum Stichtag d** (FR-010, FR-013): Σ = Summe von `precautionaryTotal` der letzten Zeile
mit `from` ≤ d über alle Pläne; 2c(d) = gespeicherte `deadStockSingleItems` − Σ; Vorsorge(d) =
gespeicherte `precautionaryCover` + Σ; Gesamtsumme unverändert.

## Zustände

- Bedingung fällt weg, Position entfernt oder aus 2c verschoben → kein Plan (FR-019).
- Betrag geändert → Plan mit neuem Betrag ab `firstDepreciationOn`.

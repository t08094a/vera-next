# Datenmodell: Versicherungspositionen

**Spec**: [spec.md](spec.md) · Ergänzt [001 data-model.md](../001-mandatsverwaltung/data-model.md).

## Begriffe (Oberfläche → Code)

| Fachbegriff | Code |
|-------------|------|
| Position | `MandateContent.positions[]` (`Position`) |
| Art (Allgemein, Kfz) | `kind` (`GENERAL`, `VEHICLE`) |
| Versicherungssumme der Position | `insuredSum` (Feldname aus `insuredSums`, z. B. `deadStock`) |
| Titel, Betrag, Anzahl | `title`, `amount`, `quantity` |
| Sortierreihenfolge | `sortOrder` |
| Beschreibung | `description` |
| Bemerkung intern / extern | `internalNote` / `publicNote` |
| Foto | `photoId` → Sammlung `mandate_photos` |
| Kfz-Angaben | `vehicle` (`kind: VEHICLE`) |
| Kennzeichen, Hersteller, Modell/Typ | `vehicle.registrationPlate`, `.manufacturer`, `.model` |
| Fahrzeugart | `vehicle.vehicleType` (`CAR`, `TRUCK`, `TRACTOR`, `TRAILER`, `SELF_PROPELLED_MACHINE`, `MOTORCYCLE`, `OTHER`) |
| Erstzulassung | `vehicle.firstRegistration` |
| Fahrzeug-Identnummer | `vehicle.vin` |

## `Position` (im verschlüsselten `MandateContent`)

| Feld | Pflicht | Regel |
|------|---------|-------|
| `id` | System | 22 Zeichen Base64url, 128 Bit Zufall |
| `kind` | ja | `GENERAL` \| `VEHICLE` |
| `insuredSum` | ja | einer der neun Feldnamen von `insuredSums` |
| `title` | ja | ≤ 200 |
| `amount` | ja | 0 bis 999999999.99, ≤ 2 Nachkommastellen |
| `quantity` | ja | 1 bis 9999, Vorgabe 1 |
| `sortOrder` | nein | 0 bis 9999 |
| `description` | nein | ≤ 2.000, Zeilenumbrüche erlaubt |
| `internalNote`, `publicNote` | nein | ≤ 2.000, Zeilenumbrüche erlaubt |
| `photoId` | System | gesetzt nur über den Foto-Endpunkt |
| `vehicle` | genau bei `VEHICLE` | siehe unten |
| `createdAt` | System | Instant, für die Reihenfolge bei Gleichstand |

Höchstens 200 Positionen je Mandat. `amount × quantity` und die Summe je Versicherungssumme
≤ 999999999.99. Textregeln wie 001.

### `vehicle` bei `VEHICLE`

| Feld | Pflicht | Regel |
|------|---------|-------|
| `registrationPlate` | eins von beiden | ≤ 15; Buchstaben, Ziffern, `-`, Leerzeichen; gespeichert in Großbuchstaben |
| `vin` | eins von beiden | Ziffern und Großbuchstaben; genau 17 ohne I, O, Q bei Erstzulassung ab 1981-01-01 oder ohne Erstzulassung, sonst 1–17 (R9) |
| `manufacturer`, `model` | nein | je ≤ 100 |
| `vehicleType` | nein | Aufzählung oben |
| `firstRegistration` | nein | Datum ab 1900-01-01, nicht in der Zukunft (Europe/Berlin) |

## Regel Summen

```text
für jede der neun Versicherungssummen s:
  P = Positionen mit insuredSum = s
  falls P nicht leer:  insuredSums.s = Σ (amount × quantity)   (vom Server, nicht eingebbar)
  sonst:               insuredSums.s = Eingabe wie bisher
danach Gesamtsummen nach 001 (totalSumNew / totalSumPrevious)
```

## Änderungsprotokoll

Feldpfade: `positions.<id>.<feld>` bzw. `positions.<id>.vehicle.<feld>`; Anlage und Entfernen
einer Position: alle Werte mit `oldValue` bzw. `newValue = null`. Foto: Feld
`positions.<id>.photo` mit der zufälligen Kennung des Fotos (Hinzufügen: nur neuer Wert,
Ersetzen: alter und neuer, Entfernen: nur alter), nie Bildinhalt. Die betroffene
Versicherungssumme und die Gesamtsummen erscheinen wie bei jeder Änderung.

## Aufbewahrung (004)

| Klasse | Felder |
|--------|--------|
| MANDATORY (bis X+10) | `positions.*.kind`, `.insuredSum`, `.title`, `.amount`, `.quantity`, `.vehicle.*` |
| NOT_MANDATORY (ab X+4) | `positions.*.description`, `.internalNote`, `.publicNote`, `.sortOrder`, `.photo` (Foto wird gelöscht) |
| TECHNICAL | `positions.*.id`, `.createdAt`, `.photoId` |

## Sammlung `mandate_photos` (Modul `mandate`, neu)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Text (22) | 128 Bit Zufall |
| `mandateId` | Text | Mandat |
| `positionId` | Text | Position |
| `image` 🔒 | Binär | JPEG ≤ 2.000 px, ohne Metadaten, mit `dataKey` des Mandats |
| `thumbnail` 🔒 | Binär | JPEG ≤ 320 px |
| `width`, `height`, `bytes` | int | des gespeicherten Bildes |
| `createdAt` | Instant | |

**Indizes**: (`mandateId`). Ein Foto je Position; Ersetzen löscht das alte Dokument.
Verwaiste Fotos (die Position verweist nicht mehr darauf, älter als eine Stunde) entfernt ein
täglicher Lauf; Ersetzen, Entfernen der Position und jede Löschung des Mandats entfernen die
Dokumente sofort.

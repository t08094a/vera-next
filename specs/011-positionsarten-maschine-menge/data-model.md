# Datenmodell: Positionsarten Maschine und Menge mit Einheit

**Spec**: [spec.md](spec.md) · Ergänzt [010 data-model.md](../010-versicherungspositionen/data-model.md).

## Begriffe (Oberfläche → Code)

| Fachbegriff | Code |
|-------------|------|
| Art Maschine | `kind: MACHINE` |
| Maschinenangaben | `machine` (`MachineDetails`) |
| Fabrikat, Typ | `machine.manufacturer`, `.model` |
| Fahrgestell- / Seriennummer | `machine.serialNumber` |
| Baujahr | `machine.yearOfManufacture` |
| Ausführung | `machine.variant` |
| Maschinenart | `machine.machineType` (`SOIL_AND_CROP_CARE`, `HARVESTER`, `LOADING_AND_TRANSPORT`, `INDOOR_AND_INSTALLATIONS`, `WORKSHOP`, `OTHER`) |
| Menge mit Einheit | `measure` (`Measure`): `value`, `unit` |
| Einheit | `TONNE` (t), `QUINTAL` (dt), `KILOGRAM` (kg), `CUBIC_METRE` (m³), `LITRE` (l), `SQUARE_METRE` (m²), `METRE` (m), `KILOWATT` (kW) |

## `machine` bei `MACHINE`

| Feld | Pflicht | Regel |
|------|---------|-------|
| `manufacturer` | ja | ≤ 100, Textregeln 001 |
| `model` | nein | ≤ 100 |
| `serialNumber` | nein | ≤ 30; Buchstaben, Ziffern, `-`, `/`, `.`, Leerzeichen; gespeichert in Großbuchstaben |
| `yearOfManufacture` | nein | ganze Zahl 1900 bis laufendes Jahr (Europe/Berlin) |
| `variant` | nein | ≤ 200 |
| `machineType` | nein | Aufzählung oben |

## `measure` bei `GENERAL` und `MACHINE`

| Feld | Pflicht | Regel |
|------|---------|-------|
| `value` | mit `unit` | > 0, ≤ 999999999, ≤ 3 Nachkommastellen; gespeichert ohne nachgestellte Nullen |
| `unit` | mit `value` | Aufzählung oben |

Regeln der Position: `machine` genau bei `MACHINE`; `measure` nie bei `VEHICLE`.

## Änderungsprotokoll

Feldpfade `positions.<id>.machine.<feld>` und `positions.<id>.measure.value` / `.unit`.

## Aufbewahrung (004)

| Klasse | Felder |
|--------|--------|
| MANDATORY (bis X+10) | `positions.*.machine.*`, `positions.*.measure.value`, `positions.*.measure.unit` |

## Export (005)

Gruppen `maschine` (`fabrikat`, `typ`, `seriennummer`, `baujahr`, `ausfuehrung`, `art`) und
`menge` (`wert`, `einheit`), siehe
[export-format.md](../005-export-finanzbehoerde/contracts/export-format.md).

# Datenmodell: Erntewert-Berechnung

**Spec**: [spec.md](spec.md) · Ergänzt [010 data-model.md](../010-versicherungspositionen/data-model.md)
und [011 data-model.md](../011-positionsarten-maschine-menge/data-model.md) · Entscheidungen:
[research.md](research.md).

## Begriffe (Oberfläche → Code)

| Fachbegriff | Code |
|-------------|------|
| Art Erntewert | `kind: HARVEST` |
| Erntewert-Angaben | `harvest` (`HarvestDetails`) |
| Fruchtart | `harvest.cropType` |
| Fläche (ha) | `harvest.area` |
| Ertrag je ha | `harvest.yieldPerHectare` |
| Einheit des Ertrags (Sonderkultur) | `harvest.yieldUnit` |
| Menge (dt bzw. m³) | `harvest.quantity` |
| Preis (€ je Einheit) | `harvest.price` |
| ungerundeter Wert (nur Antwort) | `harvest.unroundedAmount` |
| Aufräumarbeiten im Erntewert (nicht Summe 7 `clearanceAndSalvageCosts`) | `cropType: CLEARANCE_WORK` |
| Spanne der Aufräumarbeiten | `sum_limits.harvestClearanceMinPercent`, `.harvestClearanceMaxPercent` |
| Referenzertrag | `ReferenceYield` (Sammlung `reference_yields`) |
| Ausgabe des Preistelegramms | `ReferencePriceIssue` (Sammlung `reference_price_issues`) |
| Stand der Abrufe | `ReferenceStatus` (Sammlung `reference_status`) |

## HarvestDetails (in `MandateContent`, verschlüsselt)

| Feld | Typ | Pflicht | Regel |
|------|-----|---------|-------|
| `cropType` | Aufzählung | ja | `GRAIN`, `STRAW`, `FORAGE`, `ROOT_CROPS`, `SPECIAL_CROP`, `PURCHASED_FEED`, `SILAGE_MAIZE`, `OLD_HARVEST_STOCKS`, `CLEARANCE_WORK` |
| `area` | Dezimal | bei `GRAIN`, `STRAW`, `FORAGE`, `ROOT_CROPS`, `SPECIAL_CROP` | ≥ 0, ≤ 99999999.99, ≤ 2 Nachkommastellen; sonst nicht erlaubt |
| `yieldPerHectare` | Dezimal | wie `area` | ≥ 0, ≤ 99999999.99, ≤ 2 Nachkommastellen |
| `yieldUnit` | Aufzählung | nur und genau bei `SPECIAL_CROP` | `QUINTAL`, `KILOGRAM`, `TONNE`, `LITRE`, `PIECE` |
| `quantity` | Dezimal | bei `PURCHASED_FEED` (dt), `SILAGE_MAIZE` (m³) | ≥ 0, ≤ 99999999.99, ≤ 2 Nachkommastellen |
| `price` | Dezimal | bei allen außer `OLD_HARVEST_STOCKS`, `CLEARANCE_WORK` | ≥ 0, ≤ 99999999.99, ≤ 2 Nachkommastellen; bei optierenden Mandaten ohne Umsatzsteuer |

Gespeichert als Zeichenkette ohne nachgestellte Nullen (wie `measure.value`, 011).

Regeln der Position (`Position`):

- `harvest` genau bei `kind = HARVEST`; `HARVEST` genau bei `insuredSum = harvestValue` für neue
  Positionen und beim Wechsel der Summe (R1); `measure`, `vehicle`, `machine` nie bei `HARVEST`.
- `quantity` (Anzahl der Position) = 1.
- `amount`: bei berechneten Fruchtarten vom Server (R2), sonst Eingabe wie `GENERAL`.
- `title`: fehlt er, der Name der Fruchtart (R4); bei `SPECIAL_CROP` Pflicht.

Fehlercodes (Feldpfade relativ zur Position, wie die übrigen Positionsfelder aus 010):
`REQUIRED`, `NOT_ALLOWED`, `FORMAT`, `RANGE`, `TOO_LARGE` (an `amount`), `KIND_NOT_ALLOWED` (an
`kind` bzw. `insuredSum`).

## sum_limits (Sammlung `organisation`, erweitert aus 013)

| Feld | Typ | Vorgabe | Regel |
|------|-----|---------|-------|
| `clearanceMaxPercent` | Zeichenkette | `15` | unverändert (013) |
| `harvestClearanceMinPercent` | Zeichenkette | `7.5` | `^[0-9]{1,3}(\.[0-9])?$`, 0–100 |
| `harvestClearanceMaxPercent` | Zeichenkette | `30` | wie oben; > Untergrenze |
| `version`, `lastChangedAt`, `lastChangedByName` | | | unverändert |

Fehlen die neuen Felder in einem gespeicherten Dokument, gelten die Vorgaben (kein
Datenumbau). Verlauf: Feld `HARVEST_CLEARANCE_RANGE`, Werte als „7.5–30“.

## ReferenceYield (`reference_yields`, Modul `reference`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Zeichenkette | Referenzkultur: `GRAIN`, `POTATOES`, `SUGAR_BEET`, `SILAGE_MAIZE`, `FORAGE` |
| `harvestYear` | Ganzzahl | ≤ laufendes Jahr, ≥ laufendes Jahr − 3 |
| `yieldPerHectare` | Zeichenkette | dt/ha, eine Nachkommastelle, Bereich je Kultur (R6) |
| `table` | Zeichenkette | `41241-0001` |
| `adoptedAt` | Datum | Zeitpunkt der Übernahme |

Je Kultur ein Dokument, ersetzt bei jeder Übernahme (Erträge brauchen keine Historie,
Spezifikation FR-013 bis FR-016).

## ReferencePriceIssue (`reference_price_issues`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Zeichenkette | Ausgabe `YYYY-MM`, eindeutig |
| `issueMonth` | Zeichenkette | `YYYY-MM`, nicht nach dem laufenden Monat |
| `calendarWeek` | Ganzzahl | 1–53, aktuelle Woche der Tabelle |
| `editedOn` | Datum | „Bearbeitungsstand“ |
| `prices` | Objekt | Schlüssel `WHEAT_BREAD`, `MALTING_BARLEY`, `FEED_BARLEY`, `GRAIN_MAIZE`, `RAPESEED`, `SOYBEANS`; Wert €/dt mit ≤ 2 Nachkommastellen |
| `sourceUrl` | Zeichenkette | Adresse des PDFs auf `https://www.lfl.bayern.de` |
| `sha256` | Zeichenkette | Prüfsumme des PDFs (Nachvollziehbarkeit, das PDF selbst wird nicht gespeichert) |
| `adoptedAt` | Datum | Zeitpunkt der Übernahme |

Historie (FR-019): alle Dokumente, neueste zuerst; aktuell gilt die neueste Ausgabe.

## ReferenceStatus (`reference_status`, ein Dokument je Quelle)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Zeichenkette | `YIELDS` oder `PRICES` |
| `lastAttemptAt` | Datum | letzter Versuch |
| `lastOutcome` | Aufzählung | `ADOPTED`, `UNCHANGED`, `REJECTED`, `UNREACHABLE`, `NOT_CONFIGURED` |
| `lastRejection` | Objekt oder null | `at`, `reason` (`PAGE_CHANGED`, `ROW_MISSING`, `IMPLAUSIBLE`, `TOO_LARGE`, `NOT_PDF`, `OLDER_THAN_CURRENT`), `detail` (≤ 200 Zeichen, ohne Inhalt der Datei) |
| `lastAdoptedAt` | Datum oder null | letzte Übernahme |

Eine Ablehnung bleibt sichtbar, bis eine spätere Übernahme gelingt (FR-018, Seite
„Prüfgrenzen“).

## Änderungsprotokoll

Feldpfade `positions.<id>.harvest.cropType`, `.area`, `.yieldPerHectare`, `.yieldUnit`,
`.quantity`, `.price`.

## Aufbewahrung (004)

| Klasse | Felder |
|--------|--------|
| MANDATORY (bis X+10) | `positions.*.harvest.*` |

## Export (005)

Gruppe `erntewert` (`fruchtart`, `flaeche`, `ertragJeHa`, `ertragseinheit`, `menge`, `preis`),
Ergänzung in [export-format.md](../005-export-finanzbehoerde/contracts/export-format.md).

## Rollen in Atlas

`veraApp` braucht `find`, `insert`, `update` auf `reference_yields`, `reference_price_issues`,
`reference_status` (Zeile in `docs/operations/atlas-rolle-veraapp.md`).

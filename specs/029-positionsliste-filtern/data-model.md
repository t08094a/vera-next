# Data Model: Positionsliste im Mandat filtern (029)

Es wird nichts gespeichert und nichts übertragen. Alle Angaben leben im Zustand der geöffneten Ansicht.

## Positionsfilter

| Feld | Bedeutung | Regel |
|---|---|---|
| `text` | Inhalt des Felds | wie eingegeben |
| `term` | Begriff, der wirkt | `text` ohne äußere Leerzeichen, 300 ms nach der letzten Eingabe (R4) |
| `problem` | Grund, warum nicht gefiltert wird | leer bei leerem Begriff; sonst `queryProblem` der Suche (026 FR-005), dazu ungültig bei Steuerzeichen und ohne vergleichbares Wort (FR-003) |
| `matches` | passende Positionen mit Fundstellen | nur, wenn `term` nicht leer ist und `problem` fehlt; dann ist der Filter **aktiv** |

Übergänge:

| Ereignis | Wirkung |
|---|---|
| Tippen | `text` sofort, `term` nach 300 ms |
| „Filter zurücksetzen“, Sprung zu einer ausgeblendeten Position | `text` und `term` sofort leer |
| Positionen, Gruppen oder Gebäude ändern sich | `matches` neu berechnet, `term` bleibt |
| Ansicht verlassen, Neuladen, Abmelden, Sitzungsende | Filter entfällt |
| Browser stellt die Seite aus seinem Zwischenspeicher wieder her | `text` und `term` sofort leer |

## Vergleich

Durchsuchte Angaben, Kennungen und nur eingrenzende Namen: Tabelle „Durchsuchte Angaben“ in
[026 data-model.md](../026-positionssuche/data-model.md#durchsuchte-angaben), ohne die Zeile zum
Versicherungsnehmer. Ergebnis je passender Position:

| Feld | Bedeutung |
|---|---|
| `places` | höchstens 3 Fundstellen `{field, text}` wie `Hit.matches` in 026; bei `internalNote` ohne `text` |
| `surroundings` | Namen von Gruppe bzw. Raum und Gebäude, die ein Wort beitrugen, das in der Position fehlt (FR-008) |

## Sichtbarkeit auf der Mandatsseite

| Element | bei aktivem Filter sichtbar, wenn |
|---|---|
| Position | sie passt |
| Gruppe, Raum, Standardgruppe | mindestens eine ihrer Positionen passt |
| Gebäude | mindestens eine Position in ihm passt |
| Versicherungssumme | mindestens eine ihrer Positionen passt |
| Zwischensumme 2a bis 2c | mindestens eine Position unter 2a bis 2c passt |

## Prüffälle (`search-cases.json`)

Liste von `{name, position, surroundings, term, expected}`. `position` hat die Felder der API;
`surroundings` sind Namen; `expected` ist `null` (kein Treffer) oder die Liste der Fundstellen
`{field, text}`.

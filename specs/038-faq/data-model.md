# Data Model: Häufige Fragen (FAQ) in VERA

Keine neue Sammlung, keine Migration, keine neuen Rechte der Datenbankrolle.

## Häufige Fragen (`organisation`, `_id: "faq"`)

| Feld | Regel |
|------|-------|
| `entries[]` | 0 bis 50 Einträge in der Reihenfolge der Anzeige, zusammen höchstens 20.000 Zeichen (Thema, Frage und Antwort) |
| `entries[].topic` | 2 bis 60 Zeichen, eine Zeile |
| `entries[].question` | 3 bis 200 Zeichen, eine Zeile, je Thema nur einmal |
| `entries[].answer` | 3 bis 3000 Zeichen, Zeilenumbrüche (`\n`) erlaubt |
| `version`, `lastChangedAt`, `lastChangedBy`, `lastChangedByName` | wie die übrigen Einstellungen |

Verbotene Zeichen (FR-007) sind die Unicode-Klassen `Cc` (außer `\n` in der Antwort), `Cf`, `Zl`, `Zp` und einzelne
Surrogate (`Cs`). Sie werden am unveränderten Text geprüft; erst danach entfallen Leerzeichen und Leerzeilen am Anfang und Ende, und
es zählt die übrige Länge. Ohne Dokument gelten die Einträge aus
`organisation/faq.json` mit Version 0. Die Texte sind nicht verschlüsselt: Sie sind Erklärungen ohne Bezug zu Personen, wie
Name und feste Texte der Organisation.

Fehlercodes: `entries` `REQUIRED`, `TOO_MANY`, `TOTAL_TOO_LONG`; `entries[n]` `REQUIRED`; `entries[n].topic`, `.question`,
`.answer` `REQUIRED`, `TOO_SHORT`, `TOO_LONG`, `INVALID_CHARACTERS`; `entries[n].question` `DUPLICATE`; `version` `REQUIRED`,
`OUT_OF_RANGE`.

## Verlauf (`organisation_history`)

Feld `FAQ`. Je Eintrag eine Zeile „Thema – Frage: Antwort“.

| Änderung | `before` | `after` |
|----------|----------|---------|
| Eintrag hinzugefügt | leer | neuer Eintrag |
| Eintrag geändert | alter Eintrag | neuer Eintrag |
| Eintrag entfernt | alter Eintrag | leer |
| nur Reihenfolge | „Reihenfolge: Frage 1; Frage 2 …“ alt | dasselbe neu |

Sicherheitsereignis `ORGANISATION_CHANGED` mit `kind: FAQ` und der ID des Verlaufseintrags, ohne Text.

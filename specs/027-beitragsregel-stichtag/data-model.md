# Data Model: Beitragsregel mit Stichtag für Reduzierungen (027)

Keine neue Sammlung, kein neuer Index, keine geänderten Datenbankrollen.

## ReductionCutoff (neu, in `contribution_settings.reductionCutoffs`)

| Feld | Typ | Regeln |
|---|---|---|
| `month` | 1 bis 12 | Pflicht |
| `day` | 1 bis 31 oder `null` | `null` = letzter Tag des Monats; sonst ein Tag, den es in jedem Jahr gibt (29.02. nicht) |
| `validFrom` | Datum | Pflicht, 01.01.2000 bis 31.12.2199 |
| `validUntil` | Datum oder `null` | nicht vor `validFrom`; `null` = ohne Ende |
| `note` | Text oder `null` | höchstens 200 Zeichen, Zeichen wie beim Vermerk des Prämiensatzes |

- 1 bis 50 Einträge ohne Überschneidung, sortiert nach `validFrom`; Fehler am Feld wie bei
  `premiumRates`.
- Fehlt das Feld im gespeicherten Dokument: ein Eintrag Februar, letzter Tag, ab 01.01.2000.
- Verlauf: neuer Bereich `REDUCTION_CUTOFFS` in `contribution_history`.
- Für ein Wirtschaftsjahr gilt der Eintrag, dessen Zeitraum den ersten Tag enthält (FR-007).

**`dateIn(Wirtschaftsjahr)`**

| Beginn | Stichtag | Ergebnis |
|---|---|---|
| 01.01.2026 | Februar, letzter Tag | 28.02.2026 |
| 01.01.2028 | Februar, letzter Tag | 29.02.2028 |
| 01.07.2026 | Februar, letzter Tag | 28.02.2027 |
| 01.07.2026 | 30.09. | 30.09.2026 |
| 01.01.2026 | 31.12. | 31.12.2026 |

## RunningMandate (bestehend, `mandate` → `contribution`)

| Feld | Bedeutung |
|---|---|
| `totalInsuredSum` | Stand am Bezugstag (bisher: Erzeugungstag) |
| `sumAtCutoff` (neu, oder `null`) | Stand am Stichtag; `null`, wenn dort keine Version gilt oder der Stichtag nach dem Bezugstag liegt |
| `archived` (neu) | heute wirksam archiviert; nur für die Zählung |

**Auswahl für Bezugstag T** (alle Bedingungen):

| Bedingung | Quelle |
|---|---|
| `status` ist `ACTIVE` oder `ARCHIVED` | Mandat |
| weder eingeschränkt noch reduziert | `retention` |
| `termination.endsOn` fehlt oder ist T oder später | Mandat |
| eine abgeschlossene Version hat „gültig ab“ bis T | `mandate_versions` |
| „gültig ab“ des Mandats ist T oder früher | Schnappschuss |

## ContributionBasis (berechnet, nicht gespeichert)

`beitragsrelevante Summe = max(totalInsuredSum, sumAtCutoff)`, ohne `sumAtCutoff` gleich
`totalInsuredSum`. `raised` ist wahr, wenn sie höher ist als `totalInsuredSum`.

## CollectionResult (bestehend)

- neu: `referenceDate`, `cutoffDate`, `raisedCount`, `archivedCount` und `raised`: Liste aus Mandatsnummer,
  Versicherungsnehmer, `totalInsuredSum`, `contributionBasis`, Beitrag, Zahlungsart (`DIRECT_DEBIT`,
  `CASH`, `INVALID_BANK_ACCOUNT`), sortiert nach Mandatsnummer.
- `ListEntry` neu: `contributionBasis`.
- `toString` nennt wie bisher höchstens die Mandatsnummer.

## Run (bestehend, `contribution_runs`)

| Feld (neu) | Typ | Frühere Einträge |
|---|---|---|
| `referenceDate` | Datum | fehlt → `null` |
| `cutoffDate` | Datum | fehlt → `null` |
| `raisedCount` | Zahl | fehlt → `null` |
| `archivedCount` | Zahl | fehlt → `null` |

Aufbewahrung unverändert (3 Jahre). Keine Personendaten außer dem Benutzernamen wie bisher.

## Sicherheitsereignisse

`CONTRIBUTION_FILE_CREATED` und `CONTRIBUTION_PREVIEWED` bekommen `referenceDate`, `cutoffDate`
(`yyyyMMdd`), `raisedCount` und `archivedCount`. Keine neue Ereignisart.

## ContributionFloor (Antwort an die Vertrauensperson, nicht gespeichert)

| Feld | Bedeutung |
|---|---|
| `fiscalYear` | Bezeichnung, z. B. „2026“ oder „2026/27“ |
| `start`, `end` | erster und letzter Tag des Wirtschaftsjahres |
| `cutoffDate` | Stichtag in diesem Jahr |
| `sumAtCutoff` | Gesamtsumme der bisher abgeschlossenen Version, die dort gilt, oder `null` |

Enthalten sind die Wirtschaftsjahre von heute bis zum spätesten zulässigen „gültig ab“ (020 FR-019,
höchstens 36 Monate). Jahre ohne eingestellten Stichtag fehlen.

**Hinweis erscheint**, wenn für das Jahr des eingegebenen „gültig ab“ gilt: „gültig ab“ > `cutoffDate`,
`sumAtCutoff` vorhanden, Summe der offenen Version < `sumAtCutoff`.

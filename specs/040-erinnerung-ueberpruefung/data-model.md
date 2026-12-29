# Data Model: Erinnerung an die Überprüfung der Versicherungssummen

## `mandates` (geändert)

| Feld | Typ | Regel |
|------|-----|-------|
| `sumsReviewedOn` | Text `yyyy-MM-dd`, fehlt bis zum ersten Zurückstellen | Kalendertag in Europe/Berlin; nur vom Server gesetzt; nicht aufbewahrungspflichtig (004 FR-003); wird beim Reduzieren, Löschen und Widerspruch entfernt |

Bleibt bei jeder anderen Änderung des Mandats erhalten, auch beim Verwerfen einer offenen Version. Nach einem späteren
Abschluss bleibt der Tag stehen, zählt aber nicht mehr.

## `change_log` (neue Vorgangsart)

| Feld | Inhalt |
|------|--------|
| `action` | `SUMS_REVIEWED` |
| `changes[0]` | `sumsReviewedOn`: vorheriger und neuer Tag |
| `changes[1]` | `sumsReviewNote`: vorher leer, nachher der Vermerk, verschlüsselt |

`sumsReviewNote`: 1 bis 500 Zeichen nach Entfernen des Leerraums am Rand, zulässige Zeichen wie bei mehrzeiligen Angaben eines
Mandats. Beide Felder `NOT_MANDATORY`. Export: Vorgang `SUMMEN_UEBERPRUEFT`, Felder `summenUeberprueftAm` und
`summenUeberprueftVermerk`, nur im Vollexport.

## `organisation`, Dokument `_id: "review_rules"` (neu, fehlt bis zur ersten Änderung)

| Feld | Typ | Regel |
|------|-----|-------|
| `periods[]` | Liste, 1 bis 50 | nach `validFrom` geordnet, jeder Tag einmal, der erste ab 01.01.1900 |
| `periods[].validFrom` | Text `yyyy-MM-dd` | gilt bis zum nächsten Eintrag |
| `periods[].years` | Zahl | Jahre nach dem Abschluss der letzten Version, 1 bis 10 |
| `periods[].yearsAfterReview` | Zahl | Jahre nach einer Überprüfung ohne Änderung, 1 bis 10 |
| `periods[].harvestDeviationPercent` | Zahl | 5 bis 100 |
| `version`, `lastChangedAt`, `lastChangedBy`, `lastChangedByName` | wie `handover_rules` | |

Ohne Dokument: ab 01.01.1900 5 Jahre, 1 Jahr nach einer Überprüfung ohne Änderung und 20 %, Version 0. Verlauf in `organisation_history`, Feld `REVIEW_RULES`.

## Veröffentlichte Typen

- `organisation.SumReviewRules.on(LocalDate)` → `SumReviewRule(years, yearsAfterReview, harvestDeviationPercent)`
- `reference.GrainPrices.issues()` → Liste von `GrainPriceIssue(month, adoptedOn, prices)`, neueste zuerst; `prices` je
  `Grain` (`WHEAT_BREAD`, `MALTING_BARLEY`, `FEED_BARLEY`, `GRAIN_MAIZE`) in €/dt

## Berechnete Fälligkeit (nicht gespeichert)

| Wert | Herleitung |
|------|------------|
| letzte Überprüfung | späterer Tag aus `mandate_versions.closedAt` der höchsten Nummer und `sumsReviewedOn` |
| Frist | heute ≥ letzte Überprüfung + `years`, nach einem Zurückstellen + `yearsAfterReview` |
| Erntewert | Betrag der Abweichung ≥ `harvestDeviationPercent` (research R4) |
| fällig | `ACTIVE`, ohne Kündigung, mindestens eine abgeschlossene Version und mindestens ein Grund |

## Zustände

| Zustand des Mandats | in der Liste | „Neue Version anlegen“ | Zurückstellen |
|---------------------|--------------|------------------------|---------------|
| fällig, keine offene Version | ja | ja | ja |
| fällig, offene Version | ja, mit Nummer | nein | nein, `VERSION_OPEN` |
| nicht fällig | nein | wie bisher | nein, `REVIEW_NOT_DUE` |
| nur Version 1 offen | nein | nein | nein, `REVIEW_NOT_DUE` |
| gekündigt | nein | wie bisher | nein, `REVIEW_NOT_DUE` |
| archiviert | nein | nein | nein, `ARCHIVED` |

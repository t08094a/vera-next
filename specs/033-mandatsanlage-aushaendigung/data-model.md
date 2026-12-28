# Data Model: Mandatsanlage mit Entwurf und Aushändigung

Keine neue Sammlung, keine neuen Rechte der Datenbankrolle. Einzige Migration: Beim Start erhalten vor 033
übernommene Mandate mit offener Version 1 das Kennzeichen `openVersion.takenOver` (research.md R3a, wiederholbar).

## Mandat (`mandates`)

| Feld | Änderung |
|------|----------|
| `documentsHandedOverOn` | Format unverändert (ISO-Datum, unverschlüsselt). Gesetzt nur beim Abschluss von Version 1, danach nur mit Begründung berichtigt (039); entfällt wie bisher bei der Reduzierung (004). |
| `openVersion.takenOver` | neu, unverschlüsselt, nur `true` oder fehlend: Version 1 stammt aus einer Übernahme aus dem Altsystem (FR-013). Gesetzt nur beim Übernehmen und Ersetzen (024) und einmalig für den Bestand, entfällt mit dem Abschluss von Version 1. |
| `insuredSums` (im verschlüsselten Inhalt) | Format unverändert. Bei der Anlage ohne Angabe neunmal `0.00`. |

Regel für `documentsHandedOverOn` beim Abschluss am Tag T (Europe/Berlin), N = Höchstzahl der Tage an T:

| Eingabe | Version 1 | ab Version 2 |
|---------|-----------|--------------|
| fehlt oder leer | `REQUIRED` | in Ordnung, gespeichertes Datum bleibt |
| nicht in der Form `JJJJ-MM-TT` (Prüfung vor dem Lesen des Mandats) | `FORMAT` | `FORMAT` |
| Form richtig, kein Kalendertag | `FORMAT` | `NOT_ALLOWED` |
| vor T − N oder nach T | `DATE_RANGE` | `NOT_ALLOWED` |
| T − N bis T | gespeichert | `NOT_ALLOWED` |

Version 1 mit `openVersion.takenOver` wird wie „ab Version 2“ behandelt: ohne Datum in Ordnung, mit Datum
`NOT_ALLOWED` (FR-013).

Änderungsprotokoll: Der Eintrag `VERSION_CLOSED` enthält zusätzlich `documentsHandedOverOn` (vorher leer oder
alter Testwert, nachher Datum).

## Zeitraum der Aushändigung (`organisation`, `_id: "handover_rules"`)

| Feld | Regel |
|------|-------|
| `periods[]` | 1 bis 50 Einträge, nach `validFrom` sortiert |
| `periods[].validFrom` | ISO-Datum 1900-01-01 bis 2199-12-31, je Tag nur ein Eintrag, der früheste ist 1900-01-01 |
| `periods[].days` | ganze Zahl 1 bis 365 |
| `version`, `lastChangedAt`, `lastChangedBy`, `lastChangedByName` | wie die übrigen Einstellungen |

Ohne Dokument gilt `[{validFrom: 1900-01-01, days: 20}]` mit Version 0. Am Tag T gilt der Eintrag mit dem
spätesten `validFrom` ≤ T. Verlauf: Feld `HANDOVER_RULES`, zum Beispiel
„ab 01.01.1900: 20 Tage; ab 01.07.2027: 30 Tage“.

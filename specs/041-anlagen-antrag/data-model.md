# Data Model: Anlagen zum Antrag

## Sammlung `annex_texts` (Modul `annex`)

Ein Dokument je Fassung. Rechte der Anwendung: lesen, einfügen (kein Ändern, kein Löschen).

| Feld | Typ | Bedeutung |
|------|-----|-----------|
| `_id` | Text | `<kind>:<number>`, z. B. `PRIVACY_NOTICE:3`; eindeutig |
| `kind` | Text | Art, siehe unten |
| `number` | Zahl | laufende Nummer je Art, ab 1 |
| `text` | Text | der Text der Fassung |
| `publishedAt` | Zeitpunkt | Veröffentlichung, zugleich Beginn der Gültigkeit |

Keine Person (FR-031). Keine Löschfrist (FR-033). Ein Index über `_id` hinaus ist nicht nötig: Es gibt fünf Arten und wenige
Fassungen.

## Arten

| `AnnexKind` und `OutputDocument` | Bezeichnung | Dateiname |
|----------------------------------|-------------|-----------|
| `PRODUCT_INFORMATION` | Produktinformationsblatt | `Produktinformationsblatt` |
| `CONSULTATION_RECORD` | Beratungsprotokoll | `Beratungsprotokoll` |
| `RECEIPT` | Empfangsbestätigung | `Empfangsbestaetigung` |
| `PRIVACY_NOTICE` | Datenschutzinformation | `Datenschutzinformation` |
| `SEPA_MANDATE` | SEPA-Lastschriftmandat | `SEPA-Lastschriftmandat` |

`OutputDocument` (Modul `trustedperson`) erhält dieselben fünf Konstanten nach `CERTIFICATE` und `CONTENTS`. Gespeicherte Profile
ändern sich nicht.

## Prüfregeln für einen Text (422 mit Feldfehlern)

| Feld | Regel | Code |
|------|-------|------|
| `version` | vorhanden, ab 0; Nummer der gelesenen Fassung, 0 ohne Fassung (nur beim Veröffentlichen) | `REQUIRED`, `OUT_OF_RANGE` |
| `text` | vorhanden, nicht nur Leerraum | `REQUIRED` |
| `text` | höchstens 20.000 Zeichen | `TOO_LONG` |
| `text` | höchstens 1.000 Zeilen | `TOO_MANY_LINES` |
| `text` | nur in Windows-1252 darstellbare Zeichen und `\n`; keine Steuer- und Formatzeichen | `INVALID_CHARACTERS` |

Leerraum und Leerzeilen am Anfang und Ende entfallen. Gezählt wird danach.

Unterschied zur geltenden Fassung keiner: nichts wird gespeichert. 409 `STALE_VERSION`, wenn `version` nicht die neueste ist. 429
ab der 51. Veröffentlichung eines Kontos am Tag (`ANNEX_TEXT_PUBLISH`).

## Auszeichnung

| Zeile | Wirkung |
|-------|---------|
| leer | beendet den Absatz |
| `# Text` | Überschrift |
| `- Text` | Punkt einer Aufzählung |
| nur `_`, mindestens 3 | Schreiblinie über die ganze Breite |
| sonst | Teil des Absatzes; Zeilenumbruch bleibt |

## Gültige Fassung

- Anlagen außer `SEPA_MANDATE`: Zeitpunkt `t` = `closedAt` der Version; höchste Nummer mit `publishedAt ≤ t`, sonst Nummer 1.
- `SEPA_MANDATE`: höchste Nummer.
- Keine Fassung vorhanden: `ANNEX_TEXT_MISSING`.

## Eingesetzte Angaben

| Angabe | Anlagen außer SEPA | SEPA-Lastschriftmandat |
|--------|--------------------|------------------------|
| Name der Organisation | heute | heute |
| Name, Anschrift | Snapshot der Version | heutiger Stand des Mandats |
| Mandatsnummer | ja | ja, zugleich Mandatsreferenz |
| Fassungen der anderen Anlagen | nur Empfangsbestätigung | nein |
| Zahlungsempfänger, Gläubiger-ID | nein | heute, aus `contribution` |
| Kontoinhaber, IBAN, BIC, Bank | nein | heute |

Die Nummer der Version steht nicht auf den Anlagen: Sie gelten für das Mandat; der Dateiname nennt sie.

## Sicherheitsereignis `ANNEX_TEXT_PUBLISHED`

Konto des Administrators, `subjectIds` = `_id` der Fassung, Detail `kind` = Art. Kein Text. Aufbewahrung wie die übrigen
Sicherheitsereignisse.

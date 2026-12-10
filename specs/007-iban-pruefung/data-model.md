# Datenmodell: IBAN prüfen und vervollständigen

**Feature**: 007-iban-pruefung · **Stand**: 2026-12-09

Das Mandat speichert weiterhin nur `bankAccount.accountHolder` und `bankAccount.iban`
(001 data-model). Neu sind die Sammlung `bank_directory_versions`, die ausgelieferte Fassung im
Programm und ein nur lesbares Feld in der Antwort.

## Länderregel (`iban/sepa-countries.json`)

| Feld | Typ | Regel |
|------|-----|-------|
| `country` | Zeichenkette | 2 Großbuchstaben (ISO 3166-1 alpha-2), eindeutig |
| `length` | Zahl | Gesamtlänge der IBAN, 15–34 |
| `bban` | Liste von `{ kind, length }` | `kind` ∈ `n` (Ziffern), `a` (Großbuchstaben), `c` (beides); Summe der Längen + 4 = `length` |

Beispiel: `{ "country": "DE", "length": 22, "bban": [{ "kind": "n", "length": 18 }] }`.
Der Lader prüft die Regeln beim Start; ein Verstoß verhindert den Start.

## IBAN-Prüfung (Regeln für `bankAccount.iban`, ersetzt 001 data-model Zeile `bankAccount.iban`)

Vor der Prüfung: nur das Frontend entfernt Leerräume und schreibt groß (001 R10).

| Schritt | Fehlercode | Bedingung |
|---------|------------|-----------|
| 1 | `INVALID_CHARACTERS` | Zeichen außer `A–Z`, `0–9`, oder Länge über 34 |
| 2 | `COUNTRY_NOT_ALLOWED` | weniger als 2 Zeichen oder Ländercode nicht in der Tabelle |
| 3 | `INVALID_LENGTH` | Länge ≠ `length` des Landes |
| 4 | `INVALID_STRUCTURE` | Stellen 3–4 keine Ziffern oder BBAN passt nicht zu `bban` |
| 5 | `INVALID_CHECKSUM` | ISO 13616 mod 97 ≠ 1 |

Pflicht und Zusammenhang mit der Einzugsermächtigung bleiben wie 001 FR-070.

## Bankeintrag (aus der Textdatei der Bundesbank, `BankDirectoryParser`)

Die Datei hat feste Satzlänge (168 Zeichen, erweiterte Datei 174), ISO-8859-1. Jede Abweichung
verwirft die ganze Datei; Meldungen nennen nur die Zeilennummer.

| Feld | Quelle (Bankleitzahlendatei, Stellen) | Regel |
|------|---------------------------------------|-------|
| `bankCode` | Bankleitzahl, 1–8 | genau 8 Ziffern, eindeutig unter den Hauptsätzen |
| `name` | Kurzbezeichnung, 108–134 | 1–27 Zeichen: lateinische Buchstaben, Ziffern, Leerzeichen, `. , : ! ? - / & ( ) ' + * # % _ @ ° §`; also ohne Steuerzeichen, `<`, `>`, `;`, `=`, `"`, `\` |
| `place` | Ort, 73–107 | 1–35 Zeichen, Regeln wie `name` |
| `bic` | BIC, 140–150 | leer oder ISO 9362: 6 Buchstaben, 2 Zeichen, optional 3 Zeichen |

Übernommen werden nur Sätze mit Merkmal (Stelle 9) = `1`; Sätze mit `2` (Filialen) werden
übersprungen, jedes andere Merkmal verwirft die Datei.

## Ausgelieferte Fassung (`banking/blz.txt`, `banking/blz.properties`)

`blz.txt` ist die Textdatei der Bundesbank, Byte für Byte unverändert (`.gitattributes`: `-text`).

| Schlüssel in `blz.properties` | Regel |
|-------------------------------|-------|
| `validFrom` | ISO-Datum, Beginn der Gültigkeit laut Bundesbank |
| `validUntil` | ISO-Datum, letzter Gültigkeitstag, nicht vor `validFrom` |

Quelle (Adresse) und SHA-256 stehen als Kommentar in `blz.properties`.

## Sammlung `bank_directory_versions` (neu, Modul `banking`)

Ein Dokument je heruntergeladener Fassung (research R4, R9).

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Zeichenkette | SHA-256 der Quelldatei; Einfügen mit fester ID verhindert doppelte Übernahme |
| `validFrom`, `validUntil` | Datum | aus dem Linktext der Bundesbank-Seite; Plausibilität nach R12 |
| `sourceUrl` | Zeichenkette | Adresse der Datei, Präfix `https://www.bundesbank.de/resource/blob/` |
| `downloadedAt` | Zeitpunkt | Zeitpunkt der Übernahme (`Clock`) |
| `banks` | Liste von Bankeinträgen (`bankCode`, `name`, `place`, `bic`) | sortiert, Bankleitzahl eindeutig; beim Lesen erneut nach den Feldregeln geprüft |
| `bankCount` | Zahl | Länge von `banks` |

Aufbewahrung: aktuelle und vorige Fassung; ältere entfernt der Abruf. Keine personenbezogenen
Daten, nicht verschlüsselt (öffentliche Daten der Bundesbank).

Rechte der Rolle `veraApp` (`deploy/mongodb/app-role.js`): `find`, `insert`, `remove`; kein
`update` (Fassungen sind unveränderlich).

**Fassung in Gebrauch**: die mit dem spätesten `validFrom ≤ heute` aus ausgelieferter Fassung und
Sammlung, bei Gleichstand die heruntergeladene.

## Sammlung `bank_directory_notices` (neu, R-20, FR-017)

Ein Dokument je Hinweis an die Administratoren.

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | ObjectId | vom Server vergeben |
| `kind` | Zeichenkette | `CHANGED` (übernommene Fassung ändert bekannte Einträge) oder `REJECTED` |
| `createdAt` | Zeitpunkt | Entstehung; bestimmt, ob ein Administrator den Hinweis schon bestätigt hat |
| `lastOccurredAt` | Zeitpunkt | letzte Wiederholung derselben Ablehnung |
| `occurrences` | Zahl | ≥ 1; Wiederholungen derselben Ablehnung zählen hoch statt eines neuen Hinweises |
| `reason` | Zeichenkette | nur bei `REJECTED`: Wert aus `RejectionReason` außer `UNREACHABLE` |
| `validFrom`, `validUntil` | Datum (ISO) | nur bei `CHANGED`: Gültigkeit der neuen Fassung |
| `changedCount` | Zahl | nur bei `CHANGED`: Zahl der geänderten Felder bekannter Bankleitzahlen, ≥ 1 |
| `changes` | Liste von `{ bankCode, field, before, after }` | nur bei `CHANGED`: höchstens 20, nach Bankleitzahl sortiert; `field` ∈ `NAME`, `PLACE`, `BIC`; `before`/`after` nach den Feldregeln des Bankeintrags, BIC auch leer |
| `expiresAt` | Zeitpunkt | `createdAt` + 100 Tage, TTL-Index |

Index auf `createdAt`. Keine personenbezogenen Daten (öffentliche Angaben der Bundesbank).
Rechte der Rolle `veraApp`: `find`, `insert`, `update`; kein `remove` (Ablauf nur per TTL).

## Sammlung `bank_directory_reviews` (neu, R-20)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Zeichenkette | Konto-ID des Administrators |
| `confirmedUpTo` | Zeitpunkt | `createdAt` des neuesten bestätigten Hinweises; nur per `$max` erhöht |
| `confirmedAt` | Zeitpunkt | Zeitpunkt der letzten Bestätigung |

Offen für einen Administrator sind alle Hinweise mit `createdAt > confirmedUpTo` (ohne Dokument:
alle noch vorhandenen). Rechte wie `organisation_reviews`: `find`, `insert`, `update`.

## Sicherheitsereignisse (Modul `audit`, neu)

| Typ | Angaben | Anlass |
|-----|---------|--------|
| `BANK_DIRECTORY_UPDATED` | `actor` = `SYSTEM`, `count` (Banken), `from`, `to` (Gültigkeit, `YYYYMMDD`), `sha256` | neue Fassung übernommen |
| `BANK_DIRECTORY_REJECTED` | `actor` = `SYSTEM`, `reason` ∈ `UNREACHABLE`, `PAGE_CHANGED`, `TOO_LARGE`, `INVALID_FILE`, `TOO_FEW_BANKS`, `TOO_MANY_REMOVED`, `UNUSUAL_VALIDITY_START`, `UNUSUAL_VALIDITY_LENGTH`, `OLDER_THAN_IN_USE` | Fassung nicht übernommen |

Kein Inhalt aus dem Verzeichnis, keine Adresse mit Parametern. Die Warnung
`BANK_DIRECTORY_EXPIRED` steht nur im Betriebsprotokoll.

## Antwort: `Mandate.bank`

| Feld | Typ | Herkunft |
|------|-----|----------|
| `bank` | `{ name, place, bic }` oder `null` | bei jeder Antwort aus `BankDirectory` ermittelt; `null` ohne Konto, bei ausländischer IBAN oder unbekannter Bankleitzahl |

`bank` steht auf oberster Ebene des Mandats und nicht in `content.bankAccount`, weil `content`
die Form der Eingabe hat und unbekannte Felder im Eingang abgewiesen werden (Umsetzung
2026-12-09).

Nicht gespeichert, nicht im Änderungsprotokoll, nicht in Liste und Export (FR-008).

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

## Bankeintrag (`banking/bank-directory.csv`)

Eine Kopfzeile `bankCode;name;place;bic`, danach ein Satz je Bankleitzahl, sortiert nach
`bankCode`.

| Feld | Quelle (Bankleitzahlendatei) | Regel |
|------|------------------------------|-------|
| `bankCode` | Feld 1 Bankleitzahl | genau 8 Ziffern, eindeutig |
| `name` | Feld 6 Kurzbezeichnung | 1–27 Zeichen, ohne Steuerzeichen, ohne `<`, `>`, `;` |
| `place` | Feld 5 Ort | 1–35 Zeichen, Regeln wie `name` |
| `bic` | Feld 8 BIC | leer oder ISO 9362: 4 Buchstaben, 2 Buchstaben, 2 Zeichen, optional 3 Zeichen |

Übernommen werden nur Sätze mit Feld 2 (Merkmal) = `1`.

## Ausgelieferte Fassung (`banking/bank-directory.properties`)

| Schlüssel | Regel |
|-----------|-------|
| `validFrom` | ISO-Datum, Beginn der Gültigkeit laut Bundesbank |
| `validUntil` | ISO-Datum, letzter Gültigkeitstag |
| `sourceSha256` | SHA-256 der Quelldatei, 64 Hex-Zeichen |

## Sammlung `bank_directory_versions` (neu, Modul `banking`)

Ein Dokument je heruntergeladener Fassung (research R4, R9).

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Zeichenkette | SHA-256 der Quelldatei; Einfügen mit fester ID verhindert doppelte Übernahme |
| `validFrom`, `validUntil` | Datum | aus dem Linktext der Bundesbank-Seite; Plausibilität nach R12 |
| `sourceUrl` | Zeichenkette | Adresse der Datei, Präfix `https://www.bundesbank.de/resource/blob/` |
| `downloadedAt` | Zeitpunkt | Zeitpunkt der Übernahme (`Clock`) |
| `banks` | Liste von Bankeinträgen | wie `bank-directory.csv`, sortiert, Bankleitzahl eindeutig |
| `bankCount` | Zahl | Länge von `banks` |

Aufbewahrung: aktuelle und vorige Fassung; ältere entfernt der Abruf. Keine personenbezogenen
Daten, nicht verschlüsselt (öffentliche Daten der Bundesbank).

Rechte der Rolle `veraApp` (`deploy/mongodb/app-role.js`): `find`, `insert`, `remove`; kein
`update` (Fassungen sind unveränderlich).

**Fassung in Gebrauch**: die mit dem spätesten `validFrom ≤ heute` aus ausgelieferter Fassung und
Sammlung, bei Gleichstand die heruntergeladene.

## Sicherheitsereignisse (Modul `audit`, neu)

| Typ | Angaben | Anlass |
|-----|---------|--------|
| `BANK_DIRECTORY_UPDATED` | `validFrom`, `bankCount`, Prüfsumme | neue Fassung übernommen |
| `BANK_DIRECTORY_REJECTED` | `reason` ∈ `UNREACHABLE`, `PAGE_CHANGED`, `TOO_LARGE`, `INVALID_RECORD`, `IMPLAUSIBLE` | Fassung nicht übernommen |

Kein Inhalt aus dem Verzeichnis, keine Adresse mit Parametern. Die Warnung
`BANK_DIRECTORY_EXPIRED` steht nur im Betriebsprotokoll.

## Antwort: `Mandate.bankAccount.bank`

| Feld | Typ | Herkunft |
|------|-----|----------|
| `bank` | `{ name, place, bic }` oder `null` | bei jeder Antwort aus `BankDirectory` ermittelt; `null` bei ausländischer IBAN oder unbekannter Bankleitzahl |

Nicht gespeichert, nicht im Änderungsprotokoll, nicht in Liste und Export (FR-008).

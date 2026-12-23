# Data Model: Mandate aus dem Altsystem übernehmen (024)

Keine neue Sammlung für importierte Inhalte: Übernommene Mandate sind gewöhnliche Mandate (001,
020). Neu sind eine Einstellung, Aufzählungswerte und nur im Speicher gehaltene Strukturen.

## Einstellung `organisation/legacy_import` (Modul `organisation`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | String | `legacy_import` |
| `enabled` | boolean | Voreinstellung `false` ohne Dokument; `true` nur, wenn ein Schlüssel konfiguriert ist (FR-001) |
| `version` | long | 0 ohne Dokument, steigt je Änderung; `STALE_VERSION` |
| `lastChangedAt`, `lastChangedBy` | Instant, Konto | letzte Änderung |

Verlauf in `organisation_history` mit Feld `LEGACY_IMPORT` (alt/neu `an`/`aus`); Ereignis
`ORGANISATION_CHANGED` mit `kind` `LEGACY_IMPORT`.

## Prüfgrenzen `organisation/sum_limits` (ergänzt, Jochen 2026-12-23)

| Feld | Typ | Regel |
|------|-----|-------|
| `maxPositions` | int | Höchstzahl der Positionen je Mandat, 100 bis 10.000, Voreinstellung 5.000 (FR-017); Verlauf `MAX_POSITIONS` |
| `firstMandateNumber` | int | erste Nummer neuer Mandate, 10.000 bis 99.999, Voreinstellung 30.000 (FR-018); Verlauf `FIRST_MANDATE_NUMBER`; der Zähler `sequences/mandateNumber` steigt beim Vergeben auf mindestens diesen Wert |

Port `organisation.MandateLimits` (`maxPositions()`, `firstMandateNumber()`) für `mandate`.

## Konfiguration

| Eigenschaft | Umgebung | Regel |
|---|---|---|
| `vera.legacy-import.key` | `VERA_LEGACY_IMPORT_KEY` | genau 16 Zeichen; leer = kein Import; nie im Repository, nie geloggt |

## Im Speicher: `LegacyFile` (je `*.vera`)

| Feld | Herkunft | Regel |
|---|---|---|
| `entryId` | SHA-256 der verschlüsselten Datei (hex) | verbindet Vorschau und Übernahme (research R5) |
| `entryName` | Name im Paket bzw. Dateiname | nur für die Anzeige, höchstens 255 Zeichen, nie im Log |
| `client` | Tabelle `client` | genau eine Zeile, sonst `NOT_ONE_MANDATE` |
| `rows` | Tabelle `data` | höchstens 2.000 Zeilen |
| `sums` | Tabelle `sums` | genau eine Zeile |
| `prints` | Tabelle `print` | 0 bis 200 Zeilen; der letzte nach `Datum` |

## Vorschau je Datei (`LegacyPreviewEntry`)

| Feld | Regel |
|---|---|
| `entryId`, `entryName` | wie oben |
| `status` | `IMPORTABLE`, `DUPLICATE_OWN_OPEN` (ersetzen oder überspringen), `DUPLICATE_OWN_CLOSED` (nur überspringen), `NUMBER_TAKEN`, `REJECTED` |
| `needsMandateNumber` | `true`, wenn die Datei keine gültige Nummer hat (leer, „unbekannt“, außerhalb 10000–99999): Eingabe einer zugewiesenen Nummer oder „neue Nummer vergeben“ |
| `needsValidFrom` | `true`, wenn die Datei keinen Ausdruck mit lesbarem „gültig ab“ hat: Eingabe Pflicht |
| `mandateNumber` | Zahl aus der Datei oder `null` (siehe `needsMandateNumber`) |
| `policyholderName` | Name nach FR-006 |
| `totalSumNew` | Summe nach Abbildung |
| `lastPrintTotal` | Gesamtsumme des letzten Ausdrucks oder `null` |
| `validFrom` | aus dem letzten Ausdruck oder `null` |
| `positionCount` | übernommene Positionen |
| `notes` | Hinweise: weggelassene Angaben, gekennzeichnete Positionen, ignorierte Zeilen, Abweichung der Summen, neue Mandatsnummer |
| `errors` | Gründe bei `REJECTED`: `FILE_UNREADABLE`, `NOT_ONE_MANDATE`, `INVALID_FIELDS` (mit Feldnamen), `UNKNOWN_SUM`, `NOTES_TOO_LONG`, `TOO_LARGE` |

## Entscheidung je Datei (`LegacyDecision`)

| Feld | Regel |
|---|---|
| `entryId` | 64 Hexzeichen |
| `action` | `IMPORT`, `SKIP`, `REPLACE` (nur bei `DUPLICATE_OWN_OPEN`) |
| `validFrom` | ISO-Datum, Pflicht bei `needsValidFrom`, sonst verboten |
| `mandateNumber` | 10000–99999, nur bei `needsMandateNumber`; fehlt sie dort, muss `newNumber` gesetzt sein |
| `newNumber` | `true` = VERA vergibt eine neue Nummer; nur bei `needsMandateNumber` und ohne `mandateNumber` |

## Abbildungstabelle `legacy-articles.csv` (Ressource)

`articleIdPrefix;insuredSum;kind;group;machineType;cropType;vehicleType;title;attributes`
(`attributes`: Codes der Attribute 1 bis 8 aus dem Katalog). Längste passende Vorsilbe gewinnt
(Artikel, Gruppe, Summe); Gruppen mit `#n` erhalten je `n` eine eigene Gruppe, ein leeres `#`
(so schreibt das Altsystem „Sonstiges“ des Hausrats) zählt wie ohne Instanz. Keine
Mitgliederdaten.

## Änderungen an bestehenden Typen

- `audit.ChangeAction`: neuer Wert `IMPORTED`.
- `audit.SecurityEventType`: `LEGACY_IMPORT_PERFORMED`, `LEGACY_IMPORT_REJECTED`.
- `shared.UsageKind`: `LEGACY_IMPORT` (30 je Stunde, fest).
- `organisation`: Port `LegacyImportSetting` (`enabled()`), Verlaufsfeld `LEGACY_IMPORT`.
- Mandat: Kennzeichnung „zur Prüfung“ an Positionen aus der Übernahme (`importReview: true`); sie
  verschwindet, sobald die Position über den vorhandenen Endpunkt gespeichert wird (auch ohne
  inhaltliche Änderung), und hindert den Abschluss nicht.

# Data Model: Mandatsliste filtern und sortieren (028)

Es gibt **keine neue Sammlung und keinen neuen Index**. Genutzt werden:

- `mandates` mit dem Index `ownerId, status, mandateNumber`
- `usage_limits`: Zähler `MANDATE_LIST`, wie die übrigen Zähler nach Ablauf gelöscht
- `security_events`: `MANDATE_LIST_READ`, neu mit `scope=FILTERED` bei gesetztem Begriff

Geändert wird nur der verschlüsselte Inhalt eines Mandats und seiner Versionen: `Policyholder`.

## Policyholder (verschlüsselt in `mandates.content` und `mandate_versions`)

| Feld | Regel |
|---|---|
| `company` | optional, höchstens 200 Zeichen |
| `firstName` | optional, höchstens 200 Zeichen; nur mit `lastName` |
| `lastName` | optional, höchstens 200 Zeichen |
| `contact` | unverändert |

Es gelten dieselben Zeichenregeln wie bisher für `name`; leere Angaben werden zu `null`. Ohne `company`
und `lastName` lässt sich kein `Policyholder` erzeugen, auch nicht beim Entschlüsseln (research R8).
Feldfehler:

| Fall | Feld und Code |
|---|---|
| weder Firma noch Nachname, kein Vorname | `policyholder.company` und `policyholder.lastName`: `REQUIRED` |
| Vorname ohne Nachname | `policyholder.lastName`: `REQUIRED` |
| Feld zu lang oder unzulässige Zeichen | wie bisher am jeweiligen Feld |
| Anzeige über 200 Zeichen | `policyholder.company`, ohne Firma `policyholder.lastName`: `TOO_LONG` |

### Anzeige

| company | firstName | lastName | Anzeige |
|---|---|---|---|
| – | Hans | Huber | Hans Huber |
| – | – | Hof Testmann | Hof Testmann |
| Huber GbR | – | – | Huber GbR |
| Huber GbR | Hans | Huber | Huber GbR, Hans Huber |
| Huber GbR | – | Huber | Huber GbR, Huber |

## MandateListRequest (nicht gespeichert)

| Feld | Typ | Regel |
|---|---|---|
| `query` | Text, optional | ohne äußere Leerzeichen 2 bis 100 Zeichen, keine Steuerzeichen, mindestens ein Buchstabe oder eine Ziffer (FR-003); fehlt oder `null`: kein Begriff |
| `status` | `RUNNING`, `TERMINATED`, `ARCHIVED`, `ALL` | Vorgabe `RUNNING` (FR-005) |
| `sort` | siehe Sortierung | Vorgabe `MANDATE_NUMBER` |
| `direction` | `ASC`, `DESC` | Vorgabe `ASC` |
| `page` | ganze Zahl 0 bis 100.000 | Vorgabe 0 |
| `size` | ganze Zahl 1 bis 100 | Vorgabe 50 |

Feldfehler: `query` mit `TOO_SHORT`, `TOO_LONG` oder `INVALID_CHARACTERS`; `page` und `size` mit
`OUT_OF_RANGE`. Unbekannte Felder und Aufzählungswerte: 400 `MALFORMED_REQUEST`. Kein Fehler wiederholt
den Begriff.

### Status

| Wert | Oberfläche | Filter in der Datenbank |
|---|---|---|
| `RUNNING` | Laufende | wirksam `ACTIVE` (001 FR-065) |
| `TERMINATED` | Nur gekündigte | wirksam `ACTIVE` und Kündigung vorhanden |
| `ARCHIVED` | Archivierte | wirksam `ARCHIVED` |
| `ALL` | Alle | `RUNNING` oder `ARCHIVED` |

Zuständigkeit, „nicht gelöscht“ und „nicht eingeschränkt“ stehen immer im Datenbankfilter.

### Sortierung

| Wert | Spalte | Schlüssel |
|---|---|---|
| `MANDATE_NUMBER` | Mandatsnummer | Zahl |
| `POLICYHOLDER` | Versicherungsnehmer | Firma, sonst Nachname; dann Nachname; dann Vorname |
| `CITY` | PLZ und Ort | Ort, dann Postleitzahl |
| `VALID_FROM` | Gültig ab | Datum |
| `TOTAL_SUM` | Gesamtsumme | Betrag |
| `UPDATED_AT` | Letzte Änderung | Zeitpunkt |
| `STATUS` | Status | laufend, gekündigt, ausgeschlossen, archiviert; dann Vertragsende |

`DESC` kehrt diese Schlüssel um. Letzter Schlüssel ist immer die Mandatsnummer aufsteigend. Fehlende Werte
stehen in beiden Richtungen am Ende.

## MandatePage (nicht gespeichert)

| Feld | Bedeutung |
|---|---|
| `items` | Einträge der Seite |
| `page`, `size` | ausgegebene Seite; liegt die verlangte hinter dem Ende, die letzte vorhandene (FR-013) |
| `totalItems` | Anzahl der passenden Mandate |
| `totalInStatus` | Anzahl aller eigenen Mandate des Status, auch nicht lesbarer (FR-006) |
| `unreadableItems` | Anzahl nicht lesbarer Mandate des Status (FR-014) |

## MandateSummary

Bisherige Felder `id`, `mandateNumber`, `policyholderName` (Anzeige), `city`, `validFrom`, `status`,
`terminationEndsOn`, `terminationKind`. Neu:

| Feld | Bedeutung |
|---|---|
| `postalCode` | Postleitzahl |
| `totalSum` | „Gesamte Versicherungssumme neu“ des Standes der Mandatsseite |
| `draft` | `true`, wenn dieser Stand eine offene Version ist (FR-010) |
| `updatedAt` | Zeitpunkt der letzten Änderung |

Nie enthalten: Bankverbindung, Kontaktdaten, Straße, Bemerkungen (FR-009).

## Listenauswahl (nur im Speicher des Browserfensters)

`query`, `status`, `sort`, `direction`, `page`, gebunden an das angemeldete Konto.

| Anlass | Wirkung |
|---|---|
| Begriff, Status oder Sortierung geändert | `page` = 0 |
| „Filter zurücksetzen“ | `query` leer, `status` = `RUNNING`, `page` = 0; Sortierung bleibt |
| Antwort nennt eine andere Seite | `page` = Seite der Antwort |
| Mandat öffnen, Bereich wechseln | keine |
| Abmelden, Kontowechsel, Sitzungsende, Neuladen | Voreinstellung |

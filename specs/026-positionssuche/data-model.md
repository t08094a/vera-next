# Data Model: Suche nach Versicherungspositionen (026)

Es gibt **keine neue Sammlung, kein neues Feld und keinen neuen Index**. Genutzt werden:

- `mandates` mit dem Index `ownerId, status, mandateNumber`
- `mandate_versions` mit dem Index `mandateId, number`
- `usage_limits`: Zähler `POSITION_SEARCH`, wie die übrigen Zähler nach Ablauf gelöscht
- `security_events`: Typ `POSITION_SEARCHED`, ohne Begriff und Mandatsdaten, 731 Tage

Rechte der Datenbankrollen ändern sich nicht: Die Anwendung liest beide Sammlungen schon heute.

## SearchRequest (nicht gespeichert)

| Feld | Typ | Regel |
|---|---|---|
| `query` | Text, Pflicht | ohne äußere Leerzeichen 2 bis 100 Zeichen, keine Steuerzeichen, mindestens ein Buchstabe oder eine Ziffer (FR-005) |
| `mandateId` | RandomId, optional | gesetzt: Suche nur in diesem Mandat; falsch geformt wie unbekannt: 404, kein Feldfehler (wie beim Öffnen eines Mandats) |
| `versionNumber` | ganze Zahl ab 1, optional | nur mit `mandateId`: die geöffnete abgeschlossene Version; fehlt sie: Stand der Mandatsseite |
| `includeArchived` | Wahrheitswert, Vorgabe `false` | nur ohne `mandateId` erlaubt (FR-007) |
| `includeEarlierVersions` | Wahrheitswert, Vorgabe `false` | FR-006 |

Feldfehler: `query` mit `REQUIRED`, `TOO_SHORT`, `TOO_LONG` oder `INVALID_CHARACTERS`;
`versionNumber` und `includeArchived` mit `NOT_ALLOWED`; unbekannte Felder werden abgewiesen.

## SearchResult (nicht gespeichert)

| Feld | Bedeutung |
|---|---|
| `total` | Anzahl aller gefundenen Treffer |
| `hits` | höchstens 200 Treffer (FR-008) |
| `complete` | `false`, wenn nicht alle Mandate durchsucht werden konnten (FR-013) |

## Hit

| Feld | Bedeutung |
|---|---|
| `mandateId`, `mandateNumber`, `policyholderName` | das Mandat; der Name in der gefundenen Fassung (FR-009) |
| `archived` | wirksamer Status „archiviert“ (001 FR-065) |
| `terminationKind`, `terminationEndsOn` | Art und Vertragsende einer Kündigung oder eines Ausschlusses, wie in `MandateSummary`; leer ohne |
| `versionNumber` | Version, die der Treffer öffnet; leer: Mandatsseite |
| `positionId`, `title`, `amount`, `quantity`, `insuredSum` | die Position in der gefundenen Fassung |
| `groupName`, `buildingName` | Gruppe bzw. Raum, falls vorhanden; Gebäude nur bei mehreren Gebäuden, wie auf der Mandatsseite (016 FR-010) |
| `matches` | höchstens drei Fundstellen `{field, text}` aus der Position selbst, ohne den Titel und ohne die nur eingrenzenden Angaben (R9); bei `internalNote` ist `text` immer leer (FR-009) |
| `state`, `stateVersion`, `stateDate` | Kennzeichnung, siehe unten |

**Reihenfolge**: Mandatsnummer; im Mandat Versicherungssumme, Gebäude, Gruppe, Position wie auf der
Mandatsseite (`DisplayOrder`); Treffer aus abgeschlossenen Versionen nach denen des geöffneten
Stands, neuere Versionen zuerst.

## Durchsuchte Angaben

| Herkunft | Angaben | Art |
|---|---|---|
| Position | `title`, `description`, `internalNote`, `publicNote` | Text |
| Kfz | `registrationPlate`, `vin` | Kennung |
| Kfz | `manufacturer`, `model`, `vehicleType` (Bezeichnung) | Text |
| Maschine | `serialNumber` | Kennung |
| Maschine | `manufacturer`, `model`, `yearOfManufacture`, `variant`, `machineType` (Bezeichnung) | Text |
| Erntewert | `cropType` (Bezeichnung) | Text |
| Einzelstück | `registrationPlate`, `serialNumber` | Kennung |
| Einzelstück | `model`, `yearOfManufacture` | Text |
| Umfeld | Name der Gruppe bzw. des Raums, Name des Gebäudes | nur eingrenzend |
| Umfeld, nur bei allen Mandaten | Name des Versicherungsnehmers in der durchsuchten Fassung | nur eingrenzend |

„Kennung“: zusätzlich ohne Trennzeichen verglichen (R3). „Nur eingrenzend“: zählt für „jedes Wort
kommt vor“, reicht allein aber nicht für einen Treffer (FR-003). Beträge, Mengen, IBAN, Anschrift
und Kontaktdaten werden nie durchsucht.

## Kennzeichnung

Bezeichnungen: **E** offener Entwurf, **N** neueste abgeschlossene Version, **H** heute gültige
Version, **F** gefundene Fassung aus dem Stand **S**. „Gleich“ heißt gleich nach
`VersionChanges.fieldsOf`. Die erste zutreffende Zeile gilt.

| # | Bedingung | `state` | Anzeige |
|---|---|---|---|
| 1 | S = E und Position fehlt in N (oder es gibt kein N) | `DRAFT_ADDED` | „Entwurf – noch nicht abgeschlossen“ |
| 2 | S = E und F ungleich N | `DRAFT_CHANGED` | „in der offenen Version geändert“ |
| 3 | S älter als H, Position fehlt in H und in allen neueren Ständen | `NO_LONGER_INSURED` | „nicht mehr versichert, zuletzt in Version `stateVersion`; seit `stateDate`“ |
| 4 | S älter als H, F ungleich H | `EARLIER_VERSION` | „frühere Fassung aus Version `stateVersion`“ |
| 5 | F gilt erst mit einer künftigen Version (fehlt in H, F ungleich H und S neuer als H, oder kein H) | `VALID_FROM` | „gilt ab `stateDate`“ |
| 6 | F gleich H, Position fehlt in einer künftigen Version | `ENDS_ON` | „entfällt ab `stateDate`“ |
| 7 | F gleich H, eine künftige Version hat eine andere Fassung | `CHANGES_ON` | „ändert sich ab `stateDate`“ |
| 8 | F gleich H, Position fehlt in E | `DRAFT_REMOVED` | „in der offenen Version entfernt“ |
| 9 | F gleich H, E hat eine andere Fassung | `DRAFT_CHANGED` | „in der offenen Version geändert“ |
| 10 | sonst | `CURRENT` | keine |

- `stateVersion` ist bei Zeile 3 die letzte Version, in der die Position stand, bei Zeile 4 die Version
  S. `stateDate` ist das „gültig ab“ der Version, mit der die Änderung beginnt.
- Steht eine unveränderte Position auch in E, gilt S = E mit F gleich N; die Zeilen 5 bis 10 werten
  sie wie N.
- Der Status des Mandats steht zusätzlich zu jeder Kennzeichnung, mit denselben Texten wie in der
  Mandatsliste: „gekündigt zum …“, „ausgeschlossen zum …“, „archiviert“. Bei „aktiv“ steht nichts.

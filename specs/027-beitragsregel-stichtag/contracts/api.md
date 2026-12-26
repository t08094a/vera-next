# API: Beitragsregel mit Stichtag für Reduzierungen (027)

Führend wird `specs/001-mandatsverwaltung/contracts/openapi.yaml`, neue Version **1.30.0**. Rollen,
CSRF, erneute Anmeldung und `no-store` bleiben je Endpunkt wie bisher. Der Stichtag eines
Wirtschaftsjahres heißt hier immer `reductionCutoff`, im Datenmodell `cutoffDate`.

## `GET /api/contribution` (Rolle „Lastschrift“)

`ContributionOverview` neu:

- `earliestReferenceDate`: erster Tag des vorigen Wirtschaftsjahres
- `suggestedReferenceDate`: letzter Tag des vorigen Wirtschaftsjahres

Spätester Bezugstag ist `today`. `ContributionYear` neu: `reductionCutoff` (Datum im Jahr oder `null`).

## `POST /api/contribution/preview` und `/file`

`ContributionChoice`: `referenceDate` (Pflicht, `yyyy-MM-dd`) ersetzt `fiscalYear`.

```json
{ "referenceDate": "2026-12-31", "formatVersion": "pain.008.001.08", "dueDate": "2027-01-20", "confirmRepeat": false }
```

`ContributionPreview` neu:

```json
{
  "referenceDate": "2026-12-31",
  "reductionCutoff": "2026-02-28",
  "archivedCount": 3,
  "raised": [
    {
      "mandateNumber": 30012,
      "policyholder": "Muster, Erika",
      "totalInsuredSum": "120000.00",
      "contributionBasis": "150000.00",
      "contribution": "90.00",
      "payment": "DIRECT_DEBIT"
    }
  ]
}
```

- `/file` verlangt zusätzlich `expected` mit `debitCount`, `debitSum`, `listCount` und `listSum` aus der
  Vorschau (FR-021); fehlt es oder ist ein Wert unlesbar: 422, Feld `expected`, `REQUIRED` bzw. `INVALID`.
- `payment`: `DIRECT_DEBIT`, `CASH` (Barzahler, keine Einzugsermächtigung) oder `INVALID_BANK_ACCOUNT`.
- `ContributionListEntry` neu: `contributionBasis`, immer gesetzt.
- `ContributionRun` neu: `referenceDate`, `reductionCutoff`, `raisedCount`, `archivedCount`, je oder
  `null` bei früheren Einträgen.
- Die SEPA-Datei bleibt im Aufbau unverändert.

| Status | Fall |
|---|---|
| 422 `VALIDATION_FAILED` | `referenceDate`: `REQUIRED`, `INVALID`, `OUT_OF_RANGE`; nur bei `/file` `expected`: `REQUIRED`, `INVALID` |
| 409 | neu `NO_REDUCTION_CUTOFF` und, nur bei `/file`, `PREVIEW_OUTDATED`; `FISCAL_YEAR_NOT_ALLOWED` entfällt; übrige Codes wie bisher |

## `POST /api/mandates/{mandateId}/direct-debit/revocation` (neu)

`operationId: revokeDirectDebit`. Rolle Vertrauensperson, nur eigenes archiviertes Mandat (FR-024).
Anfrage `{ "version": 3, "confirmed": true }`, Antwort 200 mit dem Mandat ohne Einzugsermächtigung und
Bankverbindung.

| Status | Fall |
|---|---|
| 400 | `version` fehlt oder `confirmed` ist nicht `true` |
| 401, 403 | nicht angemeldet; ohne Rolle Vertrauensperson |
| 404 | Mandat fremd, unbekannt, gelöscht oder eingeschränkt (immer gleich) |
| 409 | `NOT_ARCHIVED`, `NO_DIRECT_DEBIT`, `STALE_VERSION`; `ARCHIVED` nach Löschung von Angaben (004 FR-003) |

## `GET` und `PUT /api/admin/contribution/settings`

`reductionCutoffs` (Pflicht im `PUT`, 1 bis 50):

```json
[{ "month": 2, "day": null, "validFrom": "2000-01-01", "validUntil": null, "note": null }]
```

Im `PUT` außerdem `confirmCollectedYears` (Standard `false`): Bestätigung nach FR-023, auch
wenn der Stichtag wegfällt oder das Wirtschaftsjahr anders beginnt; geprüft werden das laufende und das
vorige Jahr nach den bisherigen Einstellungen. Fehlt sie und ist sie nötig: 409
`CUTOFF_CHANGE_NOT_CONFIRMED`, nichts wird gespeichert.

| Feld | Codes |
|---|---|
| `reductionCutoffs` | `REQUIRED` (fehlt oder leer), `TOO_MANY` |
| `reductionCutoffs[i]` | `REQUIRED` (leerer Eintrag) |
| `reductionCutoffs[i].month` | `REQUIRED`, `OUT_OF_RANGE` |
| `reductionCutoffs[i].day` | `INVALID` (gibt es nicht in jedem Jahr) |
| `reductionCutoffs[i].validFrom` | `REQUIRED`, `INVALID`, `OUT_OF_RANGE`, `OVERLAP` |
| `reductionCutoffs[i].validUntil` | `INVALID`, `OUT_OF_RANGE`, `BEFORE_START` |
| `reductionCutoffs[i].note` | `TOO_LONG`, `INVALID_CHARACTERS` |

## `GET /api/mandates/{mandateId}/versions/open/contribution-floors` (neu)

`operationId: getContributionFloors`. Rolle Vertrauensperson, nur eigenes Mandat; der Zugriff wird wie
das Lesen des Mandats protokolliert.

```json
{
  "floors": [
    { "fiscalYear": "2026", "start": "2026-01-01", "end": "2026-12-31", "reductionCutoff": "2026-02-28", "sumAtCutoff": "150000.00" },
    { "fiscalYear": "2027", "start": "2027-01-01", "end": "2027-12-31", "reductionCutoff": "2027-02-28", "sumAtCutoff": "150000.00" }
  ]
}
```

| Status | Fall |
|---|---|
| 401, 403 | nicht angemeldet; ohne Rolle Vertrauensperson |
| 404 | Mandat fremd, unbekannt, gelöscht oder eingeschränkt (immer gleich) |
| 409 `VERSION_NOT_OPEN` | keine Version offen |

## Java-Schnittstellen zwischen Modulen

- `mandate.ContributionMandates.forEachRunning(LocalDate referenceDate, @Nullable LocalDate cutoff,
  Consumer<RunningMandate> sink)`
- `mandate.ContributionCutoffs` (neu, implementiert in `contribution`):
  `List<Cutoff> between(LocalDate first, LocalDate last)` mit `Cutoff(String fiscalYear, LocalDate start,
  LocalDate end, LocalDate date)`. Ohne Implementierung (Modultests) ist die Liste leer.

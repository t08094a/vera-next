# API: Suche nach Versicherungspositionen (026)

Führend wird `specs/001-mandatsverwaltung/contracts/openapi.yaml`, neue Version **1.29.0**.

## `POST /api/mandates/position-search`

`operationId: searchPositions`. Rolle Vertrauensperson, CSRF-Token wie bei jedem `POST`. Ändert
nichts. `POST` nur, damit der Begriff nicht in der Adresse steht (research R5).

```json
{
  "query": "nea ab123",
  "mandateId": null,
  "versionNumber": null,
  "includeArchived": false,
  "includeEarlierVersions": true
}
```

Regeln der Felder: [Datenmodell](../data-model.md#searchrequest-nicht-gespeichert).

**200** (`PositionSearchResult`)

```json
{
  "total": 1,
  "complete": true,
  "hits": [
    {
      "mandateId": "AAAAAAAAAAAAAAAAAAAAAA",
      "mandateNumber": 30012,
      "policyholderName": "Muster, Erika",
      "archived": false,
      "terminationKind": null,
      "terminationEndsOn": null,
      "versionNumber": 1,
      "positionId": "PPPPPPPPPPPPPPPPPPPPPP",
      "title": "Vario 724",
      "amount": "85000.00",
      "quantity": "1",
      "insuredSum": "deadStock",
      "groupName": "Maschinenhalle",
      "buildingName": null,
      "matches": [{ "field": "vehicle.registrationPlate", "text": "NEA-AB 123" }],
      "state": "NO_LONGER_INSURED",
      "stateVersion": 1,
      "stateDate": "2026-03-01"
    }
  ]
}
```

`matches[].text` ist bei `internalNote` immer `null`; der Text der internen Bemerkung steht nie in der
Antwort (FR-009).

| Status | Fall |
|---|---|
| 400 | Rumpf fehlt, ist nicht lesbar oder enthält unbekannte Felder (`MALFORMED_REQUEST`); zählt zur Grenze |
| 401, 403 | nicht angemeldet; ohne Rolle Vertrauensperson oder CSRF-Token |
| 404 | `mandateId` fremd, unbekannt, gelöscht, eingeschränkt oder falsch geformt (immer gleich, Ereignis `MANDATE_NOT_ACCESSIBLE`; bei falsch geformter ID ohne ID); `versionNumber` nicht vorhanden |
| 422 | Feldfehler nach dem Datenmodell; die Antwort wiederholt den Begriff nicht |
| 429 | mehr als 60 Suchen in 10 Minuten (`USAGE_LIMIT_EXCEEDED`) |
| 503 | Lesezugriff nicht protokollierbar (`SECURITY_EVENT_NOT_RECORDED`) oder Wiederherstellung (`RESTORE_IN_PROGRESS`) |

Jede Antwort trägt `Cache-Control: no-store` wie alle Antworten der API.

## Reihenfolge im Server

1. Rolle prüfen (`TrustedPersons.current`)
2. Nutzung zählen (`POSITION_SEARCH`)
3. Eingabe prüfen
4. Mandate lesen und suchen
5. `POSITION_SEARCHED` schreiben
6. antworten

## Innerhalb des Moduls `mandate`

- `SearchMandates` (Paket `mandate.internal`) liest und entschlüsselt gruppenweise und gibt je Mandat
  Kopf und Stände heraus. Nur diese Klasse kennt Datenbank und Schlüssel.
- `mandate.internal.search` enthält Suche, Kennzeichnung und Ablauf ohne Datenbankzugriff.
- Kein anderes Modul ist beteiligt; der veröffentlichte Teil von `mandate` bleibt gleich.

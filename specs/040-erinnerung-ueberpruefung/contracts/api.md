# Contract: Schnittstelle (OpenAPI 1.41.0)

Alle Antworten `application/json`, Fehler als `application/problem+json` wie bisher. Verbindlich ist
[openapi.yaml](../../001-mandatsverwaltung/contracts/openapi.yaml).

## Vertrauensperson

### `GET /api/mandates/reviews?page=0` (`listDueReviews`)

`page` ab 0, höchstens 100000; sonst 422 `page` `OUT_OF_RANGE`, keine Zahl 400. 200:

```json
{
  "items": [
    {
      "mandateId": "…", "mandateNumber": 30012, "policyholderName": "Huber Josef",
      "lastReviewedOn": "2021-12-01", "openVersion": null,
      "reasons": {
        "overdueAfterYears": 5,
        "harvestValue": { "deviationPercent": 25, "pricesBefore": "2021-11", "pricesNow": "2026-12" }
      }
    }
  ],
  "page": 0, "size": 50, "totalItems": 1, "unreadableItems": 0
}
```

`overdueAfterYears` und `harvestValue` sind `null`, wenn der Grund nicht zutrifft; mindestens einer trifft zu.
`deviationPercent` ist eine ganze Zahl mit Vorzeichen. Ordnung: `lastReviewedOn`, dann `mandateNumber`. Liegt die Seite hinter dem
Ende, kommt die letzte vorhandene, wie bei `listMandates`. Lesezugriff `MANDATE_LIST_READ`.

### `GET /api/mandates/reviews/count` (`countDueReviews`)

200 `{ "dueItems": 3 }`. Kein Lesezugriff im Protokoll.

### `GET /api/mandates/{mandateId}/review` (`getSumReview`)

200:

```json
{ "due": true, "lastReviewedOn": "2021-12-01", "deferredOn": null, "openVersion": null, "reasons": { … },
  "yearsAfterReview": 1 }
```

Nicht fällig: `due` = `false`, beide Gründe `null`. `lastReviewedOn` ist `null` ohne abgeschlossene Version. `deferredOn` nennt
den Tag des letzten Zurückstellens, solange danach keine Version abgeschlossen wurde. `yearsAfterReview` nennt die Jahre, die der
Hinweis nach einem Zurückstellen heute ruht. 404 wie `getMandate`. Lesezugriff
`MANDATE_READ`.

### `POST /api/mandates/{mandateId}/review` (`confirmSumReview`)

```json
{ "version": 7, "confirmed": true, "note": "Mit dem Mitglied besprochen" }
```

200 mit `Mandate`. Fehler:

| Status | Code | Wann |
|--------|------|------|
| 400 | | `version` fehlt oder negativ, `confirmed` nicht `true` |
| 404 | | fremd, gelöscht, unbekannt |
| 409 | `ARCHIVED` | archiviert (mit Sicherheitsereignis) |
| 409 | `STALE_VERSION` | inzwischen geändert |
| 409 | `VERSION_OPEN` | Version in Bearbeitung |
| 409 | `REVIEW_NOT_DUE` | nicht fällig oder gekündigt |
| 422 | Feld `note`: `REQUIRED`, `LENGTH`, `INVALID_CHARACTERS` | |
| 429 | | mehr als 20 Änderungen am Tag |

Grenzen: Liste und Zahl zusammen mit `listMandates` 300 in 10 Minuten; `getSumReview` zusammen mit `getMandate` 300 in 10
Minuten.

## Administrator

### `GET /api/admin/organisation/review-rules` (`getAdminSumReviewRules`)

```json
{ "periods": [{ "validFrom": "1900-01-01", "years": 5, "yearsAfterReview": 1, "harvestDeviationPercent": 20 }], "version": 0 }
```

Nach einer Änderung zusätzlich `lastChangedAt` und `lastChangedBy`.

### `PUT /api/admin/organisation/review-rules` (`changeSumReviewRules`)

Body `periods` und `version`; erneute Anmeldung nötig. Fehlercodes wie `handover-rules`: `periods` mit `REQUIRED`, `TOO_MANY`;
`validFrom` mit `REQUIRED`, `INVALID_FORMAT`, `INVALID_DATE`, `OVERLAP`, `FIRST_FROM`; `years`, `yearsAfterReview` und `harvestDeviationPercent` mit
`REQUIRED`, `OUT_OF_RANGE`; 409 `STALE_VERSION`.

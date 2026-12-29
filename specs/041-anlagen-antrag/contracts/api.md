# Contract: API (OpenAPI 1.42.0)

Maßgeblich ist `specs/001-mandatsverwaltung/contracts/openapi.yaml`. `AnnexKind`: `PRODUCT_INFORMATION`, `CONSULTATION_RECORD`,
`RECEIPT`, `PRIVACY_NOTICE`, `SEPA_MANDATE`.

## `GET /api/admin/annexes` (`getAnnexTexts`)

Rolle Administrator, beide Faktoren. 200, immer alle fünf Arten in dieser Reihenfolge:

```json
{
  "annexes": [
    {
      "kind": "PRIVACY_NOTICE",
      "current": { "number": 2, "publishedAt": "2026-12-28T10:00:00Z", "text": "# Verantwortlicher\n…" },
      "versions": [
        { "number": 2, "publishedAt": "2026-12-28T10:00:00Z" },
        { "number": 1, "publishedAt": "2026-12-01T09:00:00Z" }
      ]
    },
    { "kind": "SEPA_MANDATE", "current": null, "versions": [] }
  ]
}
```

## `GET /api/admin/annexes/{kind}/versions/{number}` (`getAnnexTextVersion`)

200 `{number, publishedAt, text}`. 400 unbekannte Art oder Nummer außerhalb 1 bis 100000, 404 Fassung unbekannt.

## `POST /api/admin/annexes/{kind}/versions` (`publishAnnexText`)

`{ "version": 2, "text": "…" }`; `version` ist die gelesene Fassung, 0 ohne. 200 mit dem Eintrag der Art wie oben; ohne
Unterschied unverändert.

400, 401, 403 (auch `REAUTHENTICATION_REQUIRED`), 409 `STALE_VERSION`, 422 nach [data-model.md](../data-model.md), 429
`USAGE_LIMIT_EXCEEDED`.

## `POST /api/admin/annexes/{kind}/sample` (`createAnnexSample`)

`{ "text": "…" }`. 200 `application/pdf`, Anhang `Probedokument-<Anlage>.pdf`, `no-store`; erfundene Angaben, nichts wird
gespeichert. 400, 401, 403, 422. Keine erneute Anmeldung nötig.

## `GET /api/mandates/{mandateId}/versions/{number}/output/{document}` (`getVersionOutputDocument`)

Rolle Vertrauensperson. `document`: `CERTIFICATE`, `CONTENTS` oder eine `AnnexKind`. 200 `application/pdf`, `no-store`, Anhang
`<Anlage>-<Mandatsnummer>-V<Nummer>.pdf`, für `CERTIFICATE` und `CONTENTS` `Versicherungsschein-…` wie bisher.

Fehler wie bei `getVersionOutput`, ohne `PROFILE_NOT_AVAILABLE`, dazu die neuen 409.

## Neue 409 bei beiden Ausgaben

| Code | Fall |
|------|------|
| `ANNEX_TEXT_MISSING` | Zu einer verlangten Anlage gibt es keinen Text |
| `CREDITOR_MISSING` | SEPA-Lastschriftmandat verlangt, Gläubigerdaten fehlen |
| `NO_DIRECT_DEBIT` | keine Einzugsermächtigung, und außer dem SEPA-Lastschriftmandat wurde nichts verlangt |

Erst nach der Prüfung des Rechts am Mandat; der Lesezugriff ist dann protokolliert. Fremde und unbekannte Mandate: 404.

## Geändert

`OutputPart.document` nimmt die fünf neuen Werte an.

## Ports

- `annex.Annexes` (für `mandate`): `create(AnnexKind, AnnexSubject, Instant asOf)`, `directDebitMandate(AnnexSubject,
  DebitAccount)`.
- `annex.AnnexCreditor` (umgesetzt von `contribution`): Name und Gläubiger-ID, leer solange der Beitragseinzug nicht eingerichtet
  ist.

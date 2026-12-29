# API-Delta 045 (openapi.yaml 1.46.0)

## Neu

- `GET /api/mandates/{mandateId}/zero-version` (`getZeroVersionOptions`): Rolle Vertrauensperson. 200 `ZeroVersionOptions`; 401; 403; 404;
  409 wie beim Setzen, ohne `STALE_VERSION`; 429.
- `POST /api/mandates/{mandateId}/zero-version` (`setMandateToZero`): Body `ZeroVersionInput`. 200 `Mandate`; 400; 401; 403; 404; 409; 422; 429; 503
  wie beim Abschluss einer Version.

```yaml
ZeroVersionInput: { required: [version, confirmed, validFrom] }   # confirmed muss true sein
ZeroVersionOptions: { required: [earliest, latest, floors] }      # floors wie ContributionFloors
ZeroVersion: { required: [number, validFrom, previousNumber, previousValidFrom] }
```

409, in dieser Reihenfolge geprüft: `ARCHIVED`, `STALE_VERSION`, `NOT_TERMINATED`, `ZEROED` (schon auf 0,00 € gesetzt), `CONTRACT_ENDED`
(Kündigung mit sofortiger Wirkung oder kein möglicher Tag mehr), `VERSION_ALREADY_OPEN`, `NOTHING_INSURED` (Gesamtsumme ist schon 0,00 €), dazu
`SETTINGS_INCOMPLETE`, `TRUSTED_PERSON_INCOMPLETE` und `DOCUMENT_FAILED` wie beim Abschluss.

422: `validFrom` `REQUIRED`, `FORMAT`, `DATE_RANGE`.

## Geändert

- `Mandate`: `zeroVersion` (`ZeroVersion`), solange das Mandat auf 0,00 € gesetzt ist.
- `Mandate.revocationUndo`: `zeroVersion` mit `number`, `validFrom` und `appliesAgain`, wenn die Rücknahme eine 0-€-Version aufgehoben hat.
- `Mandate.lastVersion`: letzte geltende Version, nie eine aufgehobene.
- `VersionListEntry.status`: neu `LIFTED`, dazu `liftedAt` und `liftedReason` (`REVOKED`, `RECORDED_IN_ERROR`).
- `openVersion` (POST `/versions`) und `changePolicyholder` ohne offene Version: 409 `ZEROED`, solange das Mandat auf 0,00 € gesetzt ist.
- `getVersionHistory`: ohne Einträge aufgehobener Versionen.

## Exportdatei (005 contracts/export-format.md)

- Vorgang `AUF_NULL_GESETZT`; Feld `version.aufgehoben` im Verlauf.
- `versionen[]`: `aufgehobenAm` (Zeitpunkt) und `aufhebungsgrund` (`RUECKNAHME`, `IRRTUEMLICH_ERFASST`), sonst leer.

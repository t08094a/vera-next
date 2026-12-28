# API-Delta 039 (openapi.yaml 1.39.0 → 1.40.0)

## Neu

- `GET /api/mandates/{mandateId}/handover/correction` (`getHandoverCorrection`): Rolle Vertrauensperson. 200
  `HandoverCorrectionRange`; 401; 403; 404; 409 `HANDOVER_NOT_CORRECTABLE`.
- `POST /api/mandates/{mandateId}/handover/correction` (`correctHandover`): Rolle Vertrauensperson, CSRF-Schutz. Body
  `HandoverCorrection`. 200 `Mandate`; 400; 401; 403; 404; 409 `HANDOVER_NOT_CORRECTABLE` oder `STALE_VERSION`; 422 mit
  `documentsHandedOverOn`: `REQUIRED`, `FORMAT`, `DATE_RANGE`, `NOT_CHANGED` und `reason`: `REQUIRED`, `LENGTH`,
  `INVALID_CHARACTERS`; 429 `USAGE_LIMIT_EXCEEDED`.

```yaml
HandoverCorrectionRange: { required: [earliest, latest, today, objectionPeriodDays] }
HandoverCorrection: { required: [version, confirmed, documentsHandedOverOn, reason] }
```

`earliest` und `latest` sind eingeschlossen. `today` ist der heutige Tag in Europe/Berlin, `objectionPeriodDays` die Zahl der
Tage nach der Aushändigung, in denen sich ein Widerspruch erfassen lässt (001 FR-068).

## Geändert (nur Text)

- `Mandate.documentsHandedOverOn` und `documentsHandedOverOn` beim Abschluss: nicht mehr „danach unveränderlich“, sondern
  danach nur mit `correctHandover` änderbar.

## Exportdatei (005 contracts/export-format.md)

- Vorgang `AUSHAENDIGUNG_BERICHTIGT` in `verlauf`.
- Feld `unterlagenAusgehaendigtBegruendung` nur im Verlauf des Vollexports.

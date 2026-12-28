# API-Delta 033 (openapi.yaml 1.35.0 → 1.36.0)

## Neu

- `GET /api/admin/organisation/handover-rules`: Rolle ADMINISTRATOR. 200 `AdminHandoverRules`; 401; 403.
- `PUT /api/admin/organisation/handover-rules`: Rolle ADMINISTRATOR, erneute Anmeldung. Body
  `HandoverRulesChange`. 200 `AdminHandoverRules`; 400; 401; 403 `REAUTHENTICATION_REQUIRED`/Rolle; 409
  `STALE_VERSION`; 422 mit `periods`: `REQUIRED`, `TOO_MANY`; `periods[n].validFrom`: `REQUIRED`,
  `INVALID_FORMAT`, `INVALID_DATE`, `FIRST_FROM`, `OVERLAP` (Tag doppelt); `periods[n].days`: `REQUIRED`,
  `OUT_OF_RANGE`; `version`: `REQUIRED`, `OUT_OF_RANGE`. Ohne Unterschied: 200 ohne neue Version.

```yaml
HandoverRulesPeriod: { required: [validFrom, days], days: 1..365 }
AdminHandoverRules: { required: [periods, version], lastChangedAt?, lastChangedBy? }
HandoverRulesChange: { required: [periods, version] }
```

## Geändert

- `MandateInput`: `documentsHandedOverOn` entfällt (mitgeschickt: 400). Neues Schema `NewMandateInput` für die Anlage, in dem `insuredSums`
  fehlen darf.
  `PUT /api/mandates/{id}` ohne `insuredSums`: 422 `insuredSums`/`REQUIRED`.
- `Mandate`: neu `documentsHandedOverOn` (nur lesbar), `documentsHandoverEditable` entfällt.
- `POST /api/mandates/{id}/versions/open/close`: neu `documentsHandedOverOn`; 422
  `documentsHandedOverOn` mit `REQUIRED`, `FORMAT`, `DATE_RANGE` (Version 1) oder `NOT_ALLOWED` (ab Version 2 und bei
  übernommenen Mandaten).
- `OpenVersion`: neu `takenOver` (nur lesbar, nur `true` oder fehlend): Version 1 eines Mandats aus dem Altsystem;
  der Abschluss verlangt kein Datum (FR-013).
- `SumLimits`: neu `documentsHandoverDays`, der heute gültige Wert (nur in der Antwort für
  Vertrauenspersonen, nicht in `AdminSumLimits`).
- Nur Text, gehört zu #132: `POST /api/contribution/file` beschreibt die Wiederholung für ein
  Wirtschaftsjahr, das sich mit dem gewählten überschneidet.

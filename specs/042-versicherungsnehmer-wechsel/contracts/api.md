# API-Delta 042 (openapi.yaml 1.43.0)

## Neu

- `PUT /api/mandates/{mandateId}/policyholder-change` (`changePolicyholder`): Rolle Vertrauensperson. Body `PolicyholderChangeInput`. 200
  `Mandate`; 400; 401; 403; 404; 409 `ARCHIVED`, `STALE_VERSION`, `FIRST_VERSION` (Version 1 nicht abgeschlossen),
  `POLICYHOLDER_EDITED` (in der offenen Version steht schon ein anderer Name), `TERMINATED` (der Erwerber hat gekündigt); 422; 429.
- `POST /api/mandates/{mandateId}/policyholder-change/withdrawal` (`withdrawPolicyholderChange`): Body `version`, `confirmed`. 200
  `Mandate`; 409 zusätzlich `NO_POLICYHOLDER_CHANGE`.
- `GET` und `PUT /api/admin/organisation/acquirer-termination-rules`: wie `handover-rules`, mit `months` statt `days`; die Änderung
  verlangt dieselbe erneute Anmeldung.

```yaml
PolicyholderChangeInput:
  required: [version, reason, effectiveOn, policyholder, address, directDebit]
  # reason: FARM_TRANSFER | INHERITANCE; knownOn, bankAccount optional
PolicyholderChange: { required: [versionNumber, reason, effectiveOn, closed, previousPolicyholder, previousDirectDebit] }
```

422-Felder: `reason` `REQUIRED`; `effectiveOn` `REQUIRED`, `FORMAT`, `DATE_RANGE`; `knownOn` `FORMAT`, `DATE_RANGE`, `NOT_ALLOWED`;
`policyholder.company`, `policyholder.lastName`, `address.*`, `directDebit`, `bankAccount.*` wie beim Mandat.

## Geändert

- `Mandate`: `policyholderChanges` (älteste zuerst) und `acquirerTerminationUntil` (letzter Tag für den Eingang einer Kündigung des
  Erwerbers; fehlt ohne Hofübergabe).
- `TerminationKind`: `DEATH` entfällt, neu `ACQUIRER_IMMEDIATE`, `ACQUIRER_YEAR_END`; 422 `receivedOn` neu `BEFORE_TRANSFER`,
  `PERIOD_EXPIRED`, `kind` neu `NO_FARM_TRANSFER`; `DEATH_ONLY_FROM_OCTOBER` entfällt.
- Abschluss einer Version: `documentsHandedOverOn` auch bei einer Version mit Wechsel Pflicht.
- Verwerfen einer Version: 409 `TERMINATED`, solange die Kündigung des Erwerbers auf ihrem Wechsel beruht.
- `getHandoverCorrection` (Abfrageparameter) und `correctHandover` (Body): optional `versionNumber`, ohne Angabe 1.
- Widerruf der Einzugsermächtigung (027 FR-024): optional `versionNumber`; dann die des bisherigen Versicherungsnehmers dieses
  Wechsels (`previousDirectDebit`), auch bei aktiven Mandaten.
- Ausschluss wegen Nichtzahlung: 409 `ALREADY_TERMINATED`, solange eine Kündigung des Erwerbers gilt.

## Exportdatei (005 contracts/export-format.md)

- `beendigung.art`: `KUENDIGUNG_TOD` entfällt, neu `KUENDIGUNG_ERWERBER_SOFORT`, `KUENDIGUNG_ERWERBER_JAHRESENDE`.
- Vorgänge `VERSICHERUNGSNEHMER_GEWECHSELT`, `WECHSEL_ZURUECKGENOMMEN`.
- Im Verlauf und in den Versionen: `versicherungsnehmerwechsel.grund` (`HOFUEBERGABE`, `ERBFALL`), `.uebergangAm`, `.kenntnisAm`,
  `.lastschriftBisheriger`; nur im
  Vollexport `.unterlagenAusgehaendigtAm`.

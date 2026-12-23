# API: Angaben der Vertrauensperson (OpenAPI 1.26.0)

Alle Endpunkte verlangen eine Anmeldung. Vor jeder Logik prüft der Server die Rolle; ohne die
Rolle `TRUSTED_PERSON` gibt es `403`, und ein `ACCESS_DENIED` wird protokolliert. Kein Endpunkt
nimmt eine Konto-ID an (FR-005).

## `GET /api/trusted-person/details`

Gibt die eigenen Angaben zurück, `200`:

```json
{
  "name": "Max Mustermann", "phone": "09123 4567", "mobile": null, "email": null,
  "address": null,
  "bankAccount": { "accountHolder": "Max Mustermann", "iban": "DE02120300000000202051" },
  "complete": true, "version": 3, "updatedAt": "2026-12-23T10:00:00Z"
}
```

Ohne gespeicherte Angaben sind alle Felder `null`, `complete` ist `false` und `version` ist `0`.
Antwort mit `Cache-Control: no-store`.

## `PUT /api/trusted-person/details`

Der Body ist `TrustedPersonDetailsInput`: dieselben Felder wie oben ohne `complete` und
`updatedAt`, `version` ist Pflicht. Die IBAN darf Leerzeichen enthalten, gespeichert wird sie ohne.

| Antwort | Wann |
|---------|------|
| `200` | gespeichert; Body wie GET |
| `400 VALIDATION_FAILED` | Feldfehler nach data-model.md |
| `403 REAUTHENTICATION_REQUIRED` | Bankverbindung hinzugefügt, Kontoinhaber oder IBAN geändert oder entfernt, ohne erneute Anmeldung in den letzten 5 Minuten (FR-006) |
| `429 USAGE_LIMIT_EXCEEDED` | mehr als 60 Speichervorgänge in der laufenden Stunde (FR-010) |
| `409 STALE_VERSION` | `version` ist nicht mehr aktuell (FR-010) |

Größengrenze: die allgemeinen 64 KB des `RequestSizeLimitFilter`. Nutzungsgrenze:
`TRUSTED_PERSON_DETAILS_SAVE`, höchstens 60 Speichervorgänge je Stunde und Konto, fest (FR-010);
darüber `429 USAGE_LIMIT_EXCEEDED`.

Nicht lesbare Angaben (FR-011): GET und PUT antworten `409 DETAILS_UNREADABLE` ohne Inhalte;
Sicherheitsereignis `TRUSTED_PERSON_DETAILS_UNREADABLE`.

## `GET /api/trusted-person/details/history`

Gibt den vollständigen Verlauf der eigenen Angaben zurück, neueste zuerst, seitenweise: höchstens
100 Einträge je Antwort, die nächste Seite mit `?before=<occurredAt des letzten Eintrags>`.
Die Antwort hat `entries` und `more` (weitere ältere Einträge vorhanden). Kein Eintrag fehlt;
das ist die Auskunft nach Art. 15 (FR-011). `200`:

```json
{ "entries": [{ "occurredAt": "…", "action": "UPDATED",
    "changes": [{ "field": "phone", "old": "09123 1", "new": "09123 4567" },
                { "field": "bankAccount.iban", "old": null, "new": "DE…2051" }] }],
  "more": false }
```

Antwort mit `Cache-Control: no-store`.

## Geänderte Endpunkte

- `GET /api/admin/accounts`: Jede Zeile hat zusätzlich `contactName` und `contactPhone` (beide
  nullable).
- `POST /api/mandates`: Neuer Konflikt `409 TRUSTED_PERSON_INCOMPLETE` (Name oder Telefon der
  Vertrauensperson fehlen, 023 FR-007). `SETTINGS_INCOMPLETE` hat Vorrang.
- Abschluss einer Version (`POST /api/mandates/{mandateId}/versions/open/close`, 020): neuer Konflikt
  `409 TRUSTED_PERSON_INCOMPLETE`, wie bei `POST /api/mandates`.
- Schema `SecurityEventType` und die Codes in den Beschreibungen werden ergänzt.

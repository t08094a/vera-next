# API: Mandatsliste filtern und sortieren (028)

Führend wird `specs/001-mandatsverwaltung/contracts/openapi.yaml`, in zwei Schritten: **1.31.0**
mit den Namensfeldern, **1.32.0** mit der Liste (je ein Pull Request).

## `POST /api/mandates/list` (ersetzt `GET /api/mandates`)

`operationId: listMandates`. Rolle Vertrauensperson, CSRF-Token wie bei jedem `POST`. Ändert nichts;
`POST` nur, damit der Begriff nicht in der Adresse steht (research R5).

```json
{
  "query": "huber ansbach",
  "status": "RUNNING",
  "sort": "POLICYHOLDER",
  "direction": "ASC",
  "page": 0,
  "size": 50
}
```

Regeln und Vorgaben: [Datenmodell](../data-model.md#mandatelistrequest-nicht-gespeichert). Alle Felder sind
optional; `{}` liefert die Voreinstellung.

**200** (`MandatePage`)

```json
{
  "items": [
    {
      "id": "AAAAAAAAAAAAAAAAAAAAAA",
      "mandateNumber": 30012,
      "policyholderName": "Huber GbR, Hans Huber",
      "postalCode": "91522",
      "city": "Ansbach",
      "validFrom": "2026-03-01",
      "totalSum": "185000.00",
      "draft": false,
      "updatedAt": "2026-12-20T09:15:00Z",
      "status": "ACTIVE",
      "terminationEndsOn": null,
      "terminationKind": null
    }
  ],
  "page": 0,
  "size": 50,
  "totalItems": 1,
  "totalInStatus": 340,
  "unreadableItems": 0
}
```

| Status | Fall |
|---|---|
| 400 | Rumpf fehlt, ist nicht lesbar, enthält unbekannte Felder oder Aufzählungswerte; zählt zur Grenze |
| 401, 403 | nicht angemeldet; ohne Rolle Vertrauensperson oder CSRF-Token |
| 422 | Feldfehler nach dem Datenmodell; die Antwort wiederholt den Begriff nicht |
| 429 | mehr als 300 Abrufe der Liste in 10 Minuten (`USAGE_LIMIT_EXCEEDED`) |
| 503 | Lesezugriff nicht protokollierbar (`SECURITY_EVENT_NOT_RECORDED`) oder Wiederherstellung (`RESTORE_IN_PROGRESS`) |

Jede Antwort trägt `Cache-Control: no-store`.

**Reihenfolge im Server**: Rolle prüfen, Nutzung zählen (`MANDATE_LIST`), Eingabe prüfen, Mandate lesen,
filtern und sortieren, `MANDATE_LIST_READ` schreiben, antworten.

## `Policyholder` in Ein- und Ausgaben

`content.policyholder` in `createMandate`, `updateMandate`, `getMandate` und den Versionen:

```json
{ "company": "Huber GbR", "firstName": "Hans", "lastName": "Huber", "contact": null }
```

`name` entfällt; wird es gesendet, ist das ein unbekanntes Feld (400). Regeln:
[Datenmodell](../data-model.md#policyholder-verschlüsselt-in-mandatescontent-und-mandate_versions).
`policyholderName` in Positionssuche, Entwürfen, Übernahme und `policyholder` im Beitragseinzug bleiben
Text und enthalten die Anzeige.

## Export (005)

`versicherungsnehmer.firma`, `versicherungsnehmer.vorname`, `versicherungsnehmer.nachname` ersetzen
`versicherungsnehmer.name`; Formatversion 2. JSON-Schema und Feldbeschreibung folgen aus `ExportFormat`.

## Übernahme aus dem Altsystem (024)

Neuer Hinweis `FIRST_NAME_ONLY` in `notes`: „Der Nachname fehlt; der Vorname wurde als Nachname
übernommen.“

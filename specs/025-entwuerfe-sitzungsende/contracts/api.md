# API: Entwürfe (OpenAPI 1.28.0)

Alle Endpunkte unter `/api/drafts` verlangen eine vollständige Anmeldung und die Rolle
Vertrauensperson (deny-by-default). Sie wirken nur auf Entwürfe des angemeldeten Kontos. Ein
fremder Entwurf ergibt dieselbe Antwort wie ein nicht vorhandener (`404`) und das Ereignis
`DRAFT_NOT_ACCESSIBLE`. Werte aus Entwürfen erscheinen nie in Fehlern, Logs oder Ereignissen.
Antworten tragen `Cache-Control: no-store` wie alle Antworten.

## Schemas

```yaml
DraftForm:
  type: string
  enum: [MANDATE_CREATE, MANDATE_EDIT, BUILDING, POSITION, POSITION_GROUP]

DraftValues:
  description: Flache Formularwerte (research R3); Positivliste je Formular auf dem Server
  type: object
  maxProperties: 80
  propertyNames: { pattern: "^[a-zA-Z][a-zA-Z0-9]{0,40}(\\.[a-zA-Z][a-zA-Z0-9]{0,40})?$" }
  additionalProperties:
    oneOf:
      - { type: string, maxLength: 2000, description: "Höchstlänge je Feld enger nach DraftForm" }
      - { type: boolean }

DraftInput:
  type: object
  additionalProperties: false
  required: [form, values]
  properties:
    form: { $ref: "#/components/schemas/DraftForm" }
    mandateId: { type: [string, "null"], pattern: "^[A-Za-z0-9_-]{22}$", description: "Pflicht außer bei MANDATE_CREATE" }
    objectId: { type: [string, "null"], pattern: "^[A-Za-z0-9_-]{22}$", description: "Gebäude, Position oder Positionsgruppe; null bei neuem Objekt" }
    baseVersion: { type: [integer, "null"], minimum: 0, description: "version des Mandats, auf dem die Eingabe beruht; null bei MANDATE_CREATE" }
    values: { $ref: "#/components/schemas/DraftValues" }

DraftState:
  type: string
  enum: [OPEN, SAVED, MANDATE_ARCHIVED, OBJECT_DELETED]

DraftSummary:
  type: object
  additionalProperties: false
  required: [id, form, state, savedAt]
  properties:
    id: { type: string, pattern: "^[A-Za-z0-9_-]{22}$" }
    form: { $ref: "#/components/schemas/DraftForm" }
    mandateId: { type: [string, "null"], pattern: "^[A-Za-z0-9_-]{22}$" }
    objectId: { type: [string, "null"], pattern: "^[A-Za-z0-9_-]{22}$" }
    mandateNumber: { type: [integer, "null"], description: "null bei MANDATE_CREATE" }
    policyholder: { type: [string, "null"], description: "Name aus dem Mandat; bei MANDATE_CREATE aus dem Entwurf, null wenn leer" }
    subject: { type: [string, "null"], description: "Titel der Position bzw. Name des Gebäudes oder der Gruppe, wenn vorhanden" }
    state: { $ref: "#/components/schemas/DraftState" }
    savedAt: { type: string, format: date-time }
    unchangedDays: { type: [integer, "null"], description: "nur bei MANDATE_CREATE ohne Bindung: volle Tage seit savedAt (FR-006)" }

Draft:
  allOf:
    - $ref: "#/components/schemas/DraftSummary"
    - type: object
      required: [values, mandateChanged]
      properties:
        values: { $ref: "#/components/schemas/DraftValues" }
        baseVersion: { type: [integer, "null"] }
        mandateChanged: { type: boolean, description: "Mandat seit baseVersion gespeichert (FR-008)" }
```

## `PUT /api/drafts`

Legt den Entwurf des Formularziels an oder ersetzt ihn (research R4). Er bekommt den Zustand
`OPEN`. `baseVersion` bleibt bis zum nächsten `saved` bei dem Wert der ersten Sicherung (FR-008). Nutzungsgrenze `DRAFT_SAVE`.

| Antwort | Wann |
|---|---|
| `200 { "id", "savedAt" }` | gesichert |
| `404` | Mandat nicht vorhanden, fremd oder eingeschränkt; Objekt eines anderen Mandats |
| `409 ARCHIVED` | Mandat archiviert |
| `422 VALIDATION_FAILED` | unbekanntes Feld, zu lang, Steuerzeichen, `mandateId` fehlt oder überflüssig, `objectId` bei `MANDATE_*`, mehr als 32 KB (`DRAFT_TOO_LARGE`), mehr als 500 Entwürfe (`TOO_MANY_DRAFTS`); Ereignis `INPUT_REJECTED` höchstens einmal je Konto, Formular und Stunde (FR-010) |
| `429 USAGE_LIMIT_EXCEEDED` | mehr als 1.200 Sicherungen in der Stunde |
| `413` | Anfrage größer als die bestehende Grenze von 64 KB; mit 32 KB je Entwurf bei zulässigen Eingaben nicht erreichbar |

## `GET /api/drafts`

`200 { "drafts": [DraftSummary] }`, die neuesten zuerst (`savedAt`), höchstens 500. Liest dafür
Nummer, Namen und Objekttitel der betroffenen Mandate (`MANDATE_READ` zählt dafür nicht).

## `GET /api/drafts/count`

`200 { "count": n, "newMandates": m, "open": o }` für Hinweis und Abmelden; `newMandates` zählt Entwürfe für
nie gespeicherte neue Mandate (FR-005), `open` Entwürfe im Zustand `OPEN` für das Abmelden (FR-014).

## `GET /api/drafts/{id}`

`200 Draft` mit entschlüsselten Werten. `404` bei fremdem oder nicht vorhandenem Entwurf.

## `POST /api/drafts/{id}/saved`

Nach erfolgreichem Speichern des Formulars: Zustand `SAVED`, `baseVersion` wird auf die aktuelle
`version` des Mandats gesetzt. Bei einem Entwurf für ein neues Objekt enthält der Körper
`{ "mandateId", "objectId"? }` des angelegten Mandats bzw. Objekts; der Server prüft, dass es dem
Konto gehört, und bindet den Entwurf daran (neues `targetKey`, FR-003). `204`; `404` wie oben;
`422` bei fehlender oder überflüssiger Angabe.

## `DELETE /api/drafts/{id}`

Löscht genau diesen Entwurf endgültig (FR-006). `204`; `404` wie oben. Kein Protokolleintrag
(FR-017).

## Geändert: `GET /api/auth/session` (`AuthState`)

Neue Felder, nur in `AUTHENTICATED`:

| Feld | Typ | Bedeutung |
|---|---|---|
| `sessionEndsAt` | date-time | Anmeldung plus 8 Stunden, harte Grenze (research R6) |
| `previousSessionExpired` | boolean | Die vorige Anmeldung endete ohne Abmelden (research R5) |

## Geändert: `POST /api/auth/logout`

Speichert zusätzlich `lastLogoutAt` am Konto. Antwort unverändert.

## Nicht geändert

Speichern von Mandat, Gebäude, Position und Positionsgruppe: unverändert, einschließlich
`STALE_VERSION`. Entwürfe ändern kein Mandat.

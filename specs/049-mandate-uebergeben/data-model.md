# Data Model: Mandate übergeben

## Sammlung `mandate_transfers` (Modul `mandate`)

| Feld | Typ | Inhalt |
|------|-----|--------|
| `_id` | Text, 22 Zeichen Base64url | 128 Bit Zufall |
| `from` | UUID | bisherige Vertrauensperson |
| `to` | UUID | neue Vertrauensperson |
| `offeredBy` | UUID | wer angeboten hat |
| `byStaff` | Wahrheitswert | Angebot durch Geschäftsführer oder Administrator |
| `reason` | Konstante | siehe unten |
| `mandates` | Liste von `{id, number}` | 1 bis 1.000, keine Kennung doppelt |
| `status` | `OPEN`, `ACCEPTED`, `REFUSED`, `WITHDRAWN` | |
| `offeredAt` | Zeitpunkt | |
| `decidedAt`, `decidedBy` | Zeitpunkt, UUID | fehlt, solange offen |
| `keptBack` | Liste von `{number, obstacle}` | nur angenommen: was nicht überging |
| `expiresAt` | Zeitpunkt | `decidedAt` + 731 Tage; fehlt, solange offen |

Indizes: eindeutig `mandates.id` bei `status` = `OPEN`; `from` + `offeredAt`; `to` + `offeredAt`; `byStaff` + `offeredAt`; TTL auf `expiresAt`.

**Gründe**: `MEMBER_REQUEST` „Wunsch des Mitglieds“, `MEMBER_MOVED` „Umzug des Mitglieds“, `SUCCESSION` „Nachfolge“, `ABSENCE` „Ausfall der
Vertrauensperson“, `OTHER` „Anderer Grund“.

**Hinderungsgründe**: `OPEN_VERSION`, `DRAFT` (Entwurf mit `state` = `OPEN`), `OFFERED` (steht in einem offenen Angebot), `NOT_AVAILABLE` (nur nach der Annahme).

### Übergänge

| Von | Nach | Wer | Bedingung |
|-----|------|-----|-----------|
| – | `OPEN` | Vertrauensperson | eigene Mandate, keines mit Hinderungsgrund |
| – | `OPEN` | Geschäftsführer, Administrator | Konto von `from` gesperrt; keines `OFFERED`; `to` nicht die handelnde Person |
| `OPEN` | `ACCEPTED` | `to` | mindestens ein Mandat kann übergehen; bei `byStaff` ist `from` noch gesperrt |
| `OPEN` | `REFUSED` | `to` | – |
| `OPEN` | `WITHDRAWN` | `from` | auch bei `byStaff`, etwa nach dem Entsperren |
| `OPEN` | `WITHDRAWN` | Geschäftsführer, Administrator | `byStaff` oder `from` gesperrt |

Jede andere Änderung antwortet mit 409 `TRANSFER_CLOSED` und ändert nichts.

## Mandat (`mandates`)

`ownerId` ändert sich nur durch die Annahme, zusammen mit `version` + 1 und `updatedAt`. Bedingung: `ownerId` = `from`, `status` `ACTIVE` oder
`ARCHIVED`, nicht eingeschränkt, bei eigenem Angebot ohne `openVersion`.

## Änderungsprotokoll

Aktion `TRANSFERRED`, handelnd die annehmende Person. Felder: `ownerId` alt und neu, `transferReason` neu, `transferredBy` neu (`offeredBy`).

## Ereignis `MandatesTransferred`

`from`, `to`, `reason`, `mandates` (Kennung, Nummer; nur die übergegangenen), `transferredAt`.

## Meldung (`office_notices`)

Neue Art `TRANSFERRED`. `mandateId` und `versionNumber` fehlen; dafür `transfer`: `from`, `to`, `reason`, `mandates` (`{id, number}`). Bearbeitung und
Löschung wie jede Meldung. Rückfrage: 409 `MANDATE_NOT_AVAILABLE`.

## Sicherheitsereignisse

| Typ | Konto | `subjectIds` | Details |
|-----|-------|--------------|---------|
| `MANDATE_TRANSFERS_READ` | Leser | gezeigte Übergaben und Mandate; ohne Mandate kein Ereignis | – |
| `MANDATE_TRANSFER_CHANGED` | Handelnder | Übergabe, Mandate | `action` = `OFFERED`, `ACCEPTED`, `REFUSED` oder `WITHDRAWN`; `count` |

Bei `ACCEPTED` nennt das Ereignis die übergegangenen Mandate. Beim Lesen und Öffnen einer Meldung `TRANSFERRED` stehen deren Mandate unter
`subjectIds` von `OFFICE_NOTICES_READ` und `OFFICE_NOTICE_READ`.

# Contract: API

Verbindlich ist `specs/001-mandatsverwaltung/contracts/openapi.yaml`, Version 1.51.0. Alle Antworten `no-store`, Änderungen mit CSRF-Schutz.

## Vertrauensperson

| Methode und Pfad | Zweck | Antwort |
|------------------|-------|---------|
| `GET /api/mandates/transfers` | eigene Übergaben, ein- und ausgehend, neueste zuerst, höchstens 200 | `MandateTransfers` |
| `GET /api/mandates/transfers/count` | Zahl der wartenden Angebote an mich | `{ incoming }` |
| `GET /api/mandates/transfers/candidates` | eigene Mandate mit Nummer, Name, Status, Hinderungsgründen; mögliche Empfänger | `TransferCandidates` |
| `POST /api/mandates/transfers` | anbieten | 201 `MandateTransfer` |
| `POST /api/mandates/transfers/{transferId}/acceptance` | annehmen | `MandateTransfer` |
| `POST /api/mandates/transfers/{transferId}/refusal` | ablehnen | `MandateTransfer` |
| `POST /api/mandates/transfers/{transferId}/withdrawal` | zurückziehen | `MandateTransfer` |

## Geschäftsführer und Administrator

| Methode und Pfad | Zweck | Antwort |
|------------------|-------|---------|
| `GET /api/absence-transfers` | gesperrte Personen mit Mandaten; ihre offenen und die selbst angebotenen Übergaben | `AbsenceTransfers` |
| `GET /api/absence-transfers/candidates?from=` | Mandate einer gesperrten Person; mögliche Empfänger | `TransferCandidates` |
| `POST /api/absence-transfers` | anbieten, zusätzlich `from` | 201 `AbsenceTransfer` |
| `POST /api/absence-transfers/{transferId}/withdrawal` | zurückziehen | `AbsenceTransfer` |

`policyholderName` ist in `TransferCandidates` leer (`null`), wenn das Konto nicht die Rolle „Geschäftsführer“ hat oder das Mandat nicht lesbar ist.

## Anbieten

`{ "to": UUID, "reason": Konstante, "mandateIds": [1 bis 1.000 Kennungen] }`, für Geschäftsführer und Administrator zusätzlich `"from": UUID`.

| Fall | Antwort |
|------|---------|
| Feld fehlt, leer, zu viele, doppelt, unbekannter Grund | 422 `VALIDATION_FAILED` mit Feld `to`, `from`, `reason` oder `mandateIds` |
| Empfänger nicht wählbar (unbekannt, gesperrt, ohne Rolle, unvollständig, die bisherige oder handelnde Person, Form falsch) | 422, Feld `to`, `NOT_ALLOWED`, ohne weitere Angabe |
| `from` nicht gesperrt, unbekannt oder Form falsch | 409 `PERSON_NOT_LOCKED` |
| erneute Anmeldung fehlt | 403 `REAUTHENTICATION_REQUIRED` |
| fremdes, unbekanntes, eingeschränktes Mandat, Kennung mit falscher Form | 404 |
| Mandat mit offener Version oder offenem Entwurf (nur eigenes Angebot) | 409 `MANDATE_UNSETTLED` |
| Mandat in offenem Angebot | 409 `ALREADY_OFFERED` |
| 51. Änderung des Tages, 301. Abruf in 10 Minuten | 429 `USAGE_LIMIT_EXCEEDED` |

## Entscheiden

| Fall | Antwort |
|------|---------|
| fremde, unbekannte, falsch geformte Übergabe; Person ist nicht die, die so entscheiden darf | 404 |
| nicht mehr offen | 409 `TRANSFER_CLOSED` |
| Annahme, Angebot durch Geschäftsführer oder Administrator, Konto inzwischen entsperrt | 409 `PERSON_NOT_LOCKED` |
| Annahme, kein Mandat kann übergehen | 409 `NOTHING_TRANSFERABLE`, Angebot bleibt offen |

## Meldungen der Geschäftsstelle

`OfficeNotice.kind` um `TRANSFERRED`; neues Feld `transfer` (`from`, `to`, `reason`, `mandateNumbers`), sonst `null`. `mandateState` ist dann
`UNAVAILABLE`, weil die Meldung kein einzelnes Mandat zeigt.

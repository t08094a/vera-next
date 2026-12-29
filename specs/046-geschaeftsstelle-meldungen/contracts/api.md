# Contract: API (OpenAPI 1.48.0)

Maßgeblich ist `specs/001-mandatsverwaltung/contracts/openapi.yaml`. Pfade unter `/api/office`
verlangen die Rolle `OFFICE_MANAGER` oder `OFFICE_CLERK` mit beiden Faktoren, `POST` und `DELETE` dort `OFFICE_MANAGER`; Antworten `no-store`. Fehler überall: 401, 403, 429 `USAGE_LIMIT_EXCEEDED`, 503 ohne Protokoll.

Formen und Feldnamen stehen in den Schemas `OfficeNoticePage`, `OfficeNoticeDetails`, `OfficeNoticeProgress`, `OpenQueries` und
`MandateQueries`. Feldfehler antworten wie überall mit 422, falsch geformte Anfragen mit 400.

| Anfrage | Operation | Antwort und eigene Fehler |
|---------|-----------|---------------------------|
| `GET /api/office/notices?status=OPEN&page=0` | `listOfficeNotices` | Seite zu 50; `OPEN` (neu und gesehen) nach Eingang, `DONE` nach Erledigen, neueste zuerst; hinter dem Ende die letzte Seite; 400 `status`, 422 `page` |
| `GET /api/office/notices/count` | `countOfficeNotices` | `{ "newItems": 4 }`; kein protokollierter Lesezugriff, weil kein Mandat genannt wird |
| `GET /api/office/notices/{id}` | `getOfficeNotice` | Meldung mit `version`, `certificate`, `signedCertificates`, `termination`, `queries`; setzt eine neue auf „gesehen“, wenn ein Geschäftsführer sie öffnet; 404 |
| `POST /api/office/notices/{id}/completion` | `completeOfficeNotice` | Stand; schon erledigt: gespeicherter Stand; 404, 409 `NOTICE_UNREAD` |
| `DELETE /api/office/notices/{id}/completion` | `reopenOfficeNotice` | Stand; nicht erledigt: unverändert; 404 |
| `POST /api/office/notices/{id}/queries` | `askOfficeQuery` | `{ "text": "…" }`, Stand; 422 `text`, 404, 409 `NOTICE_UNREAD`, `NOTICE_DONE`, `QUERY_OPEN`, `TOO_MANY_QUERIES`, `MANDATE_NOT_AVAILABLE` |
| `GET /api/office/notices/{id}/certificate` | `getOfficeCertificate` | PDF mit einer Seite, Anhang `Versicherungsschein-<Mandatsnummer>-V<Nummer>.pdf`; 404 ohne Version, Dokument oder verfügbares Mandat, 409 `DOCUMENT_DAMAGED` |
| `GET /api/office/notices/{id}/signed-certificates/{documentId}` | `getOfficeSignedCertificate` | PDF oder JPEG wie abgelegt, Anhang `Versicherungsschein-<Mandatsnummer>-V<Nummer>-unterschrieben`; 404 auch für andere Dokumente und Versionen des Mandats |
| `GET /api/mandates/queries` | `listOpenQueries` | Rolle `TRUSTED_PERSON`: eigene Mandate mit offener Rückfrage, älteste zuerst, höchstens 100 |
| `GET /api/mandates/{mandateId}/queries` | `listMandateQueries` | Rolle `TRUSTED_PERSON`, eigenes Mandat, neueste zuerst; 404 |
| `POST /api/mandates/{mandateId}/queries/{queryId}/answer` | `answerMandateQuery` | `{ "text": "…" }`, alle Rückfragen; 422 `text`, 404, 409 `QUERY_NOT_OPEN` |

`mandateState` sagt, ob das Mandat lesbar ist: `AVAILABLE`, `UNAVAILABLE` (gelöscht oder eingeschränkt) oder `UNREADABLE` (lässt sich
nicht entschlüsseln; die übrigen Zeilen erscheinen trotzdem). Name, Vertrauensperson und Summe stehen nur bei `AVAILABLE`, die
Mandatsnummer auch bei `MANDATE_REMOVED`.

Nach einer Wiederherstellung (004 FR-016) antworten alle diese Pfade mit 503 `RESTORE_IN_PROGRESS`.

## Geändert

- `AccountRole` und `roles` der Sitzung nehmen `OFFICE_MANAGER` und `OFFICE_CLERK` an.

# Contract: Schnittstelle

Maßgeblich wird `specs/001-mandatsverwaltung/contracts/openapi.yaml` 1.47.0. Alle Pfade: nur Rolle Vertrauensperson mit beiden
Faktoren, nur eigene Mandate; fremd und unbekannt antworten gleich mit `404`. Während einer Wiederherstellung `503`.

## `GET /api/mandates/{mandateId}/documents` (`listSignedDocuments`)

200 `SignedDocumentList`:

- `addable`: ob sich ablegen lässt.
- `versions`: abgeschlossene Versionen, neueste zuerst, je `number`, `validFrom` und `lifted` (aufgehoben nach 045 FR-014).
- `documents`: neueste zuerst, je `id`, `kind`, `versionNumber` (oder null), `label` (oder null), `mediaType`, `bytes`, `storedAt`,
  `removable`, `removableUntil` (oder null; nur am archivierten Mandat).

Zählt und protokolliert einen Lesezugriff. 429 `USAGE_LIMIT_EXCEEDED`. Nicht zwischengespeichert.

## `POST /api/mandates/{mandateId}/documents` (`storeSignedDocument`)

`multipart/form-data`, höchstens 10 MB und 64 KB:

- `file`: PDF, JPEG oder PNG. Angegebener Typ und Dateiname werden nicht ausgewertet.
- `details` (`application/json`): `kind`, `versionNumber`, `label`, `confirmed`. Unbekannte Felder ergeben `400`.

| Status | Code | Wann |
|---|---|---|
| 201 | – | abgelegt; Körper ist das Dokument wie in der Liste |
| 400 | `MALFORMED_REQUEST` | Teil fehlt, kein gültiges JSON, unbekanntes Feld, unbekannte Art |
| 400 | `VALIDATION_FAILED` | Art fehlt; Feld `kind` |
| 404 | `NOT_FOUND` | Mandat nicht vorhanden oder fremd |
| 409 | `ARCHIVED` | archiviert und Frist vorbei; Sicherheitsereignis |
| 409 | `DOCUMENT_LIMIT` | 200 Dokumente oder zusammen 200 MB am Mandat |
| 413 | `PAYLOAD_TOO_LARGE` | Anfrage zu groß, nicht gelesen |
| 415 | – | kein `multipart/form-data` |
| 422 | `VALIDATION_FAILED` | Felder und Codes aus [data-model.md](../data-model.md) „Prüfregeln“ |
| 429 | `USAGE_LIMIT_EXCEEDED` | 100 Vorgänge am Tag |

## `GET /api/mandates/{mandateId}/documents/{documentId}` (`getSignedDocument`)

200 die Datei: `Content-Disposition: attachment` mit Dateiname aus data-model.md, erkannter `Content-Type`, `Cache-Control: no-store`.
Zählt und protokolliert einen Lesezugriff vor der Ausgabe. 404, 429.

## `DELETE /api/mandates/{mandateId}/documents/{documentId}` (`deleteSignedDocument`)

204 entfernt. 404 Mandat oder Dokument nicht vorhanden. 409 `ARCHIVED` mit Sicherheitsereignis. 429.

## Modul `mandate`: `SignedCertificates`

- `List<SignedCertificate> ofVersion(String mandateId, int versionNumber)`: Kennung, Format, Größe und Zeitpunkt, neueste zuerst.
- `Optional<SignedCertificateFile> read(String mandateId, String documentId)`: Format und Bytes, nur für Versicherungsscheine.

Beide prüfen keine Person und schreiben kein Protokoll; das muss der Aufrufer vorher tun. Zu unbekannten, gelöschten, gekürzten und
eingeschränkten Mandaten liefern sie nichts.
